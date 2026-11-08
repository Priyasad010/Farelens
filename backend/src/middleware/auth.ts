import type { Request, RequestHandler } from 'express';
import jwt from 'jsonwebtoken';
import { Role } from '@prisma/client';
import { z } from 'zod';
import { config } from '../config';
import { HttpError } from '../lib/httpError';

export interface AuthContext {
  driverId: string;
  role: Role;
}

declare global {
  // eslint-disable-next-line @typescript-eslint/no-namespace
  namespace Express {
    interface Request {
      /** Set by requireAuth. */
      auth?: AuthContext;
    }
  }
}

const ClaimsSchema = z.object({
  sub: z.string().min(1),
  role: z.nativeEnum(Role),
});

/**
 * Issues an access token. Tokens are stateless: deactivating a driver stops
 * new tokens, but an issued token stays valid until it expires
 * (JWT_TTL_SECONDS).
 */
export function signAccessToken(context: AuthContext): string {
  return jwt.sign({ role: context.role }, config.JWT_SECRET, {
    algorithm: 'HS256',
    subject: context.driverId,
    expiresIn: config.JWT_TTL_SECONDS,
  });
}

/** Requires `Authorization: Bearer <jwt>` and sets req.auth. */
export const requireAuth: RequestHandler = (req, _res, next) => {
  const header = req.get('authorization');
  const token = header?.startsWith('Bearer ') ? header.slice('Bearer '.length).trim() : undefined;
  if (!token) {
    next(new HttpError(401, 'Missing bearer token', 'unauthorized'));
    return;
  }
  try {
    // Pin the algorithm so a token signed with "none" or RS256 is rejected.
    const decoded = jwt.verify(token, config.JWT_SECRET, { algorithms: ['HS256'] });
    const claims = ClaimsSchema.parse(decoded);
    req.auth = { driverId: claims.sub, role: claims.role };
    next();
  } catch {
    next(new HttpError(401, 'Invalid or expired token', 'unauthorized'));
  }
};

/** Use after requireAuth. Rejects callers whose role isn't listed. */
export function requireRole(...roles: Role[]): RequestHandler {
  return (req, _res, next) => {
    if (!req.auth) {
      next(new HttpError(401, 'Not authenticated', 'unauthorized'));
    } else if (!roles.includes(req.auth.role)) {
      next(new HttpError(403, 'You do not have access to this resource', 'forbidden'));
    } else {
      next();
    }
  };
}

/** req.auth for handlers behind requireAuth. */
export function getAuth(req: Request): AuthContext {
  if (!req.auth) throw new HttpError(401, 'Not authenticated', 'unauthorized');
  return req.auth;
}
