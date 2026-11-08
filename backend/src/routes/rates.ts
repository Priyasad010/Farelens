import { Router } from 'express';
import { Role, VehicleType } from '@prisma/client';
import { z } from 'zod';
import { prisma } from '../db';
import { HttpError } from '../lib/httpError';
import { serializeRate } from '../lib/serialize';
import { requireAuth, requireRole } from '../middleware/auth';

export const ratesRouter = Router();

const Fraction = z.number().min(0).max(1);
/** Upper bound catches typos like an extra zero. */
const LkrPerKm = z.number().min(0).max(10_000);

const RateUpdate = z
  .object({
    displayName: z.string().trim().min(1).max(50),
    pickmeCommissionRate: Fraction,
    uberCommissionRate: Fraction,
    runningCostPerKm: LkrPerKm,
    minProfitableRatePerKm: LkrPerKm,
  })
  .partial()
  .strict()
  .refine((body) => Object.keys(body).length > 0, {
    message: 'Provide at least one field to update',
  });

/** GET /api/rates - default rates for every vehicle type, in app order. */
ratesRouter.get('/', requireAuth, async (_req, res) => {
  const rates = await prisma.vehicleRate.findMany({ orderBy: { vehicleType: 'asc' } });
  res.json({ rates: rates.map(serializeRate) });
});

/**
 * PUT /api/rates/:type - partial update of one vehicle type's defaults.
 * Admin only. Commission rates are fractions (0.15 = 15%).
 */
ratesRouter.put('/:type', requireAuth, requireRole(Role.ADMIN), async (req, res) => {
  const type = z.nativeEnum(VehicleType).safeParse(req.params.type);
  if (!type.success) {
    throw new HttpError(404, `Unknown vehicle type: ${req.params.type}`, 'not_found');
  }
  const data = RateUpdate.parse(req.body);

  // Rows are created by the seed; a missing row surfaces as P2025 -> 404.
  const updated = await prisma.vehicleRate.update({
    where: { vehicleType: type.data },
    data,
  });
  res.json({ rate: serializeRate(updated) });
});
