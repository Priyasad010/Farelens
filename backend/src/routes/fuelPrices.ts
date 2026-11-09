import { Router } from 'express';
import { Role } from '@prisma/client';
import { z } from 'zod';
import { config } from '../config';
import { CeypetcoError } from '../fuel/ceypetco';
import {
  getCurrentFuelPrices,
  refreshFromCeypetco,
  refreshIfStale,
  serializeFuelPrices,
  setManualFuelPrices,
} from '../fuel/fuelPriceService';
import { HttpError } from '../lib/httpError';
import { requireAuth, requireRole } from '../middleware/auth';

export const fuelPricesRouter = Router();

/**
 * GET /api/fuel-prices - current Sri Lankan fuel prices (LKR/L).
 * Public: prices are public information, and every driver's app needs them,
 * including drivers without an API key. Cached 5 minutes by clients/proxies.
 */
fuelPricesRouter.get('/', async (_req, res) => {
  // At most every 30 min per server instance: pick up a new CPC revision.
  await refreshIfStale();
  const current = await getCurrentFuelPrices();
  if (!current) throw new HttpError(503, 'Fuel prices not loaded yet, try again shortly', 'not_ready');
  res.set('Cache-Control', 'public, max-age=300');
  res.json({ fuelPrices: serializeFuelPrices(current) });
});

const Price = z.number().min(50).max(5_000);
const ManualPrices = z
  .object({
    effectiveFrom: z.string().date(),
    prices: z.object({ PETROL_92: Price, PETROL_95: Price, AUTO_DIESEL: Price, SUPER_DIESEL: Price }).strict(),
  })
  .strict();

/** PUT /api/fuel-prices - admin sets prices by hand (e.g. Ceypetco feed is down). */
fuelPricesRouter.put('/', requireAuth, requireRole(Role.ADMIN), async (req, res) => {
  const body = ManualPrices.parse(req.body);
  const revision = await setManualFuelPrices({
    petrol92: body.prices.PETROL_92,
    petrol95: body.prices.PETROL_95,
    autoDiesel: body.prices.AUTO_DIESEL,
    superDiesel: body.prices.SUPER_DIESEL,
    // Same convention as Ceypetco's feed: the calendar date at 00:00 UTC.
    effectiveFrom: new Date(`${body.effectiveFrom}T00:00:00.000Z`),
  });
  res.json({ fuelPrices: serializeFuelPrices(revision) });
});

/**
 * GET /api/fuel-prices/cron - daily Ceypetco check run by Vercel Cron
 * (vercel.json: 19:00 UTC = 00:30 in Sri Lanka, just after CPC revisions
 * take effect). Only callers with CRON_SECRET may trigger it.
 */
fuelPricesRouter.get('/cron', async (req, res) => {
  if (!config.CRON_SECRET || req.get('authorization') !== `Bearer ${config.CRON_SECRET}`) {
    throw new HttpError(401, 'Not authorized', 'unauthorized');
  }
  try {
    const result = await refreshFromCeypetco();
    res.json({ status: result.status });
  } catch (err) {
    if (err instanceof CeypetcoError) throw new HttpError(502, err.message, 'ceypetco_unavailable');
    throw err;
  }
});

/** POST /api/fuel-prices/refresh - admin asks for an immediate Ceypetco check. */
fuelPricesRouter.post('/refresh', requireAuth, requireRole(Role.ADMIN), async (_req, res) => {
  try {
    const result = await refreshFromCeypetco();
    if (result.status === 'rejected') {
      res.status(409).json({ error: { code: 'suspicious_change', message: result.reason } });
      return;
    }
    res.json({ status: result.status, fuelPrices: serializeFuelPrices(result.revision) });
  } catch (err) {
    if (err instanceof CeypetcoError) throw new HttpError(502, err.message, 'ceypetco_unavailable');
    throw err;
  }
});
