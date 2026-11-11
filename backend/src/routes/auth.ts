import { Router } from 'express';
import rateLimit from 'express-rate-limit';
import { z } from 'zod';
import { config } from '../config';
import { prisma } from '../db';
import { hashApiKey } from '../lib/apiKey';
import { HttpError } from '../lib/httpError';
import { computePlanStatus } from '../lib/plan';
import { signAccessToken } from '../middleware/auth';

export const authRouter = Router();

/**
 * Slows down API-key guessing: 20 FAILED attempts per IP per 15 minutes.
 * Successful logins are not counted, so many drivers sharing one mobile-network
 * IP cannot lock each other out.
 */
const tokenLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 20,
  skipSuccessfulRequests: true,
  standardHeaders: 'draft-7',
  legacyHeaders: false,
  message: { error: { code: 'rate_limited', message: 'Too many attempts, try again later' } },
});

const TokenRequest = z.object({
  apiKey: z.string().min(1).max(200),
});

/**
 * POST /api/auth/token { apiKey } -> { accessToken, tokenType, expiresIn, driver }
 * Exchanges a long-lived API key for a short-lived JWT used on all other routes.
 */
authRouter.post('/token', tokenLimiter, async (req, res) => {
  const { apiKey } = TokenRequest.parse(req.body);

  const driver = await prisma.driver.findUnique({ where: { apiKeyHash: hashApiKey(apiKey) } });
  // Same response for unknown and deactivated keys, so neither is revealed.
  if (!driver || !driver.isActive) {
    throw new HttpError(401, 'Invalid API key', 'invalid_api_key');
  }

  res.json({
    accessToken: signAccessToken({ driverId: driver.id, role: driver.role }),
    tokenType: 'Bearer',
    expiresIn: config.JWT_TTL_SECONDS,
    driver: { id: driver.id, name: driver.name, role: driver.role },
    status: computePlanStatus(driver),
  });
});
