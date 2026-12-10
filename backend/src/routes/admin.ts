import { Router } from 'express';
import { BillingPlan, Prisma, Role } from '@prisma/client';
import { z } from 'zod';
import { prisma } from '../db';
import { generateApiKey, hashApiKey } from '../lib/apiKey';
import { HttpError } from '../lib/httpError';
import {
  PLAN_DAYS,
  computePlanStatus,
  driverReference,
  extendedExpiry,
  newTrialEnd,
  planPriceLkr,
} from '../lib/plan';
import { getAuth, requireAuth, requireRole } from '../middleware/auth';

export const adminRouter = Router();

// Everything under /api/admin is admin-only.
adminRouter.use(requireAuth, requireRole(Role.ADMIN));

function serializeDriver(driver: Prisma.DriverGetPayload<object>) {
  return {
    id: driver.id,
    name: driver.name,
    role: driver.role,
    isActive: driver.isActive,
    reference: driverReference(driver.id),
    createdAt: driver.createdAt.toISOString(),
    proExpiresAt: driver.proExpiresAt?.toISOString() ?? null,
    status: computePlanStatus(driver),
  };
}

function serializePayment(payment: Prisma.PaymentGetPayload<{ include: { driver: true } }>) {
  return {
    id: payment.id,
    driverId: payment.driverId,
    driverName: payment.driver.name,
    reference: driverReference(payment.driverId),
    plan: payment.plan,
    amountLkr: payment.amountLkr,
    daysGranted: payment.daysGranted,
    expiresFrom: payment.expiresFrom?.toISOString() ?? null,
    expiresTo: payment.expiresTo.toISOString(),
    note: payment.note,
    createdAt: payment.createdAt.toISOString(),
    voidedAt: payment.voidedAt?.toISOString() ?? null,
    voidReason: payment.voidReason,
  };
}

/** Start of the current month in Sri Lanka time (UTC+5:30, no DST), as a UTC instant. */
function startOfThisMonthSL(now: Date = new Date()): Date {
  const offsetMs = 5.5 * 60 * 60 * 1000;
  const local = new Date(now.getTime() + offsetMs);
  return new Date(Date.UTC(local.getUTCFullYear(), local.getUTCMonth(), 1) - offsetMs);
}

/** GET /api/admin/summary - tiles for the dashboard's billing page. */
adminRouter.get('/summary', async (_req, res) => {
  const now = new Date();
  const drivers = { role: Role.DRIVER, isActive: true };
  const paidActive = { proExpiresAt: { gt: now } };

  const [paid, trial, total, monthIncome] = await Promise.all([
    prisma.driver.count({ where: { ...drivers, ...paidActive } }),
    // In trial and not currently paid (paid takes precedence in the count).
    // Not NOT(...): in SQL NOT(NULL > now) is NULL, which would drop every driver who has never paid.
    prisma.driver.count({
      where: {
        ...drivers,
        trialEndsAt: { gt: now },
        OR: [{ proExpiresAt: null }, { proExpiresAt: { lte: now } }],
      },
    }),
    prisma.driver.count({ where: drivers }),
    prisma.payment.aggregate({
      where: { voidedAt: null, createdAt: { gte: startOfThisMonthSL(now) } },
      _sum: { amountLkr: true },
    }),
  ]);

  res.json({
    paidDrivers: paid,
    trialDrivers: trial,
    expiredDrivers: Math.max(0, total - paid - trial),
    totalDrivers: total,
    monthIncomeLkr: monthIncome._sum.amountLkr ?? 0,
  });
});

const DriverQuery = z.object({
  /** Matches the name, or the "RP-XXXXXX" code from the bank-transfer remarks. */
  q: z.string().trim().max(100).optional(),
});

/** GET /api/admin/drivers?q= - find the driver who just sent a receipt. */
adminRouter.get('/drivers', async (req, res) => {
  const { q } = DriverQuery.parse(req.query);

  const code = q?.toUpperCase().startsWith('RP-') ? q.slice(3).toLowerCase() : q?.toLowerCase();
  const where: Prisma.DriverWhereInput | undefined = q
    ? {
        OR: [
          { name: { contains: q, mode: 'insensitive' } },
          // The reference is the last 6 characters of the id.
          ...(code && code.length >= 4 ? [{ id: { endsWith: code } }] : []),
        ],
      }
    : undefined;

  const drivers = await prisma.driver.findMany({
    where,
    orderBy: { createdAt: 'desc' },
    take: 50,
  });
  res.json({ drivers: drivers.map(serializeDriver) });
});

const DriverCreate = z.object({ name: z.string().trim().min(1).max(80) }).strict();

/**
 * POST /api/admin/drivers { name } - creates a driver (14-day trial starts now).
 * The API key is in this response only; just its hash is stored.
 */
adminRouter.post('/drivers', async (req, res) => {
  const { name } = DriverCreate.parse(req.body);
  const apiKey = generateApiKey();
  const driver = await prisma.driver.create({
    data: { name, apiKeyHash: hashApiKey(apiKey), trialEndsAt: newTrialEnd() },
  });
  res.set('Cache-Control', 'no-store');
  res.status(201).json({ driver: serializeDriver(driver), apiKey });
});

const DriverPatch = z
  .object({ isActive: z.boolean().optional(), name: z.string().trim().min(1).max(80).optional() })
  .strict()
  .refine((body) => Object.keys(body).length > 0, { message: 'Provide at least one field to update' });

/** Admin accounts are managed with the CLI, never from the dashboard. */
async function findDriverOrThrow(id: string) {
  const driver = await prisma.driver.findUnique({ where: { id } });
  if (!driver) throw new HttpError(404, 'Driver not found', 'not_found');
  if (driver.role === Role.ADMIN) throw new HttpError(400, 'Admin accounts cannot be changed here', 'bad_request');
  return driver;
}

/**
 * PATCH /api/admin/drivers/:id { isActive?, name? } - deactivate, reactivate or rename.
 * A deactivated driver gets no new tokens; a token already issued stays valid
 * until it expires (JWT_TTL_SECONDS).
 */
adminRouter.patch('/drivers/:id', async (req, res) => {
  const driver = await findDriverOrThrow(z.string().min(1).parse(req.params.id));
  const data = DriverPatch.parse(req.body);
  const updated = await prisma.driver.update({ where: { id: driver.id }, data });
  res.json({ driver: serializeDriver(updated) });
});

/**
 * POST /api/admin/drivers/:id/rotate-key - issues a new API key and revokes
 * the old one immediately (lost or leaked key). Shown once.
 */
adminRouter.post('/drivers/:id/rotate-key', async (req, res) => {
  const driver = await findDriverOrThrow(z.string().min(1).parse(req.params.id));
  const apiKey = generateApiKey();
  const updated = await prisma.driver.update({
    where: { id: driver.id },
    data: { apiKeyHash: hashApiKey(apiKey) },
  });
  res.set('Cache-Control', 'no-store');
  res.json({ driver: serializeDriver(updated), apiKey });
});

const GrantBody = z
  .object({
    plan: z.nativeEnum(BillingPlan),
    /** Amount actually received. Defaults to the list price; set it for discounts. */
    amountLkr: z.number().int().positive().max(1_000_000).optional(),
    note: z.string().trim().max(300).optional(),
    /** Client-generated id (UUID). Re-sending the same id never grants twice. */
    requestId: z.string().trim().min(8).max(64),
  })
  .strict();

/**
 * POST /api/admin/drivers/:id/grant-pro
 * Call this after the money is visible in YOUR bank account. Extends paid Pro
 * by 30 or 365 days and records the payment. Idempotent per requestId.
 */
adminRouter.post('/drivers/:id/grant-pro', async (req, res) => {
  const admin = getAuth(req);
  const driverId = z.string().min(1).parse(req.params.id);
  const body = GrantBody.parse(req.body);

  const existing = await prisma.payment.findUnique({
    where: { requestId: body.requestId },
    include: { driver: true },
  });
  if (existing) {
    if (existing.driverId !== driverId) {
      throw new HttpError(409, 'requestId was already used for another driver', 'conflict');
    }
    res.status(200).json({ payment: serializePayment(existing), driver: serializeDriver(existing.driver) });
    return;
  }

  try {
    const result = await prisma.$transaction(async (tx) => {
      const driver = await tx.driver.findUnique({ where: { id: driverId } });
      if (!driver) throw new HttpError(404, 'Driver not found', 'not_found');
      if (driver.role === Role.ADMIN) {
        throw new HttpError(400, 'Admin accounts are always Pro', 'bad_request');
      }

      const days = PLAN_DAYS[body.plan];
      const expiresTo = extendedExpiry(driver.proExpiresAt, days);

      const updated = await tx.driver.update({
        where: { id: driverId },
        data: { proExpiresAt: expiresTo },
      });
      const payment = await tx.payment.create({
        data: {
          driverId,
          plan: body.plan,
          amountLkr: body.amountLkr ?? planPriceLkr(body.plan),
          daysGranted: days,
          expiresFrom: driver.proExpiresAt,
          expiresTo,
          note: body.note || null,
          requestId: body.requestId,
          grantedById: admin.driverId,
        },
        include: { driver: true },
      });
      return { payment, driver: updated };
    });

    res.status(201).json({
      payment: serializePayment(result.payment),
      driver: serializeDriver(result.driver),
    });
  } catch (err) {
    // Two simultaneous requests with the same requestId: the loser re-reads the winner's row.
    if (err instanceof Prisma.PrismaClientKnownRequestError && err.code === 'P2002') {
      const winner = await prisma.payment.findUniqueOrThrow({
        where: { requestId: body.requestId },
        include: { driver: true },
      });
      res.status(200).json({ payment: serializePayment(winner), driver: serializeDriver(winner.driver) });
      return;
    }
    throw err;
  }
});

const PaymentQuery = z.object({
  from: z.coerce.date().optional(),
  to: z.coerce.date().optional(),
  page: z.coerce.number().int().min(1).default(1),
  pageSize: z.coerce.number().int().min(1).max(100).default(25),
});

const VoidBody = z.object({ reason: z.string().trim().min(3).max(300) }).strict();

/**
 * POST /api/admin/payments/:id/void - reverse a mistaken activation.
 * Restores the driver's expiry to what it was before this payment. Only the
 * driver's most recent active payment can be voided, so expiries never end up
 * inconsistent; to undo an older one, void the newer ones first.
 */
adminRouter.post('/payments/:id/void', async (req, res) => {
  const admin = getAuth(req);
  const paymentId = z.string().min(1).parse(req.params.id);
  const { reason } = VoidBody.parse(req.body);

  const result = await prisma.$transaction(async (tx) => {
    const payment = await tx.payment.findUnique({ where: { id: paymentId } });
    if (!payment) throw new HttpError(404, 'Payment not found', 'not_found');
    if (payment.voidedAt) throw new HttpError(409, 'This payment is already voided', 'conflict');

    const newer = await tx.payment.findFirst({
      where: { driverId: payment.driverId, voidedAt: null, createdAt: { gt: payment.createdAt } },
    });
    if (newer) {
      throw new HttpError(409, 'A newer payment exists for this driver. Void that one first.', 'conflict');
    }

    const driver = await tx.driver.update({
      where: { id: payment.driverId },
      data: { proExpiresAt: payment.expiresFrom },
    });
    const voided = await tx.payment.update({
      where: { id: paymentId },
      data: { voidedAt: new Date(), voidedById: admin.driverId, voidReason: reason },
      include: { driver: true },
    });
    return { payment: voided, driver };
  });

  res.json({ payment: serializePayment(result.payment), driver: serializeDriver(result.driver) });
});

/** GET /api/admin/payments - income ledger with a total for the filtered range. */
adminRouter.get('/payments', async (req, res) => {
  const query = PaymentQuery.parse(req.query);
  const where: Prisma.PaymentWhereInput = {
    createdAt: query.from || query.to ? { gte: query.from, lte: query.to } : undefined,
  };

  const [payments, count, totals] = await Promise.all([
    prisma.payment.findMany({
      where,
      include: { driver: true },
      orderBy: { createdAt: 'desc' },
      skip: (query.page - 1) * query.pageSize,
      take: query.pageSize,
    }),
    prisma.payment.count({ where }),
    // Voided payments stay in the list (audit trail) but never count as income.
    prisma.payment.aggregate({ where: { ...where, voidedAt: null }, _sum: { amountLkr: true } }),
  ]);

  res.json({
    payments: payments.map(serializePayment),
    pagination: {
      page: query.page,
      pageSize: query.pageSize,
      total: count,
      totalPages: Math.max(1, Math.ceil(count / query.pageSize)),
    },
    totalAmountLkr: totals._sum.amountLkr ?? 0,
  });
});
