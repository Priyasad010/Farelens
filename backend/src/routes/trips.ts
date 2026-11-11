import { Router } from 'express';
import { Platform, Prisma, ProfitabilityLevel, Role, VehicleType } from '@prisma/client';
import { z } from 'zod';
import { prisma } from '../db';
import { HttpError } from '../lib/httpError';
import { computePlanStatus } from '../lib/plan';
import { round2, serializeTrip, toNumber } from '../lib/serialize';
import { getAuth, requireAuth } from '../middleware/auth';

export const tripsRouter = Router();

/** Allowed clock skew between the phone and the server. */
const MAX_FUTURE_SKEW_MS = 5 * 60 * 1000;

const TripCreate = z
  .object({
    /** Device-generated id (e.g. UUID). Re-posting the same id is a no-op. */
    clientTripId: z.string().trim().min(1).max(64),
    platform: z.nativeEnum(Platform),
    vehicleType: z.nativeEnum(VehicleType),
    fare: z.number().nonnegative().max(1_000_000),
    distanceKm: z.number().positive().max(1_000),
    netProfitPerKm: z.number().min(-100_000).max(100_000),
    profitabilityLevel: z.nativeEnum(ProfitabilityLevel),
    capturedAt: z
      .string()
      .datetime({ offset: true })
      .transform((value) => new Date(value))
      .refine((date) => date.getTime() <= Date.now() + MAX_FUTURE_SKEW_MS, {
        message: 'capturedAt is in the future',
      }),
  })
  .strict();

/**
 * POST /api/trips - log one trip from the Android app.
 * 201 when created, 200 with the existing trip when clientTripId was
 * already uploaded by this driver (safe retries after a network failure).
 */
tripsRouter.post('/', requireAuth, async (req, res) => {
  const { driverId } = getAuth(req);
  const input = TripCreate.parse(req.body);

  // Cloud backup is a Pro feature. The app already skips the upload for Free
  // drivers; this stops an old or modified app from bypassing that.
  const driver = await prisma.driver.findUnique({
    where: { id: driverId },
    select: { role: true, trialEndsAt: true, proExpiresAt: true },
  });
  if (!driver || computePlanStatus(driver).plan !== 'PRO') {
    throw new HttpError(402, 'Cloud backup needs the Pro plan', 'pro_required');
  }

  try {
    const trip = await prisma.trip.create({
      data: {
        ...input,
        driverId,
        grossRatePerKm: round2(input.fare / input.distanceKm),
      },
    });
    res.status(201).json({ trip: serializeTrip(trip) });
  } catch (err) {
    if (err instanceof Prisma.PrismaClientKnownRequestError && err.code === 'P2002') {
      const existing = await prisma.trip.findUniqueOrThrow({
        where: { driverId_clientTripId: { driverId, clientTripId: input.clientTripId } },
      });
      res.status(200).json({ trip: serializeTrip(existing) });
      return;
    }
    throw err;
  }
});

const TripQuery = z.object({
  /** ISO date or datetime, inclusive. */
  from: z.coerce.date().optional(),
  /** ISO date or datetime, inclusive. */
  to: z.coerce.date().optional(),
  vehicleType: z.nativeEnum(VehicleType).optional(),
  platform: z.nativeEnum(Platform).optional(),
  page: z.coerce.number().int().min(1).default(1),
  pageSize: z.coerce.number().int().min(1).max(100).default(25),
});

/**
 * GET /api/trips - paginated history plus analytics over the same filter.
 * Drivers see their own trips; admins see everyone's.
 *
 * Averages are unweighted means of per-trip rates (each trip counts once,
 * regardless of distance).
 */
tripsRouter.get('/', requireAuth, async (req, res) => {
  const auth = getAuth(req);
  const query = TripQuery.parse(req.query);

  const where: Prisma.TripWhereInput = {
    driverId: auth.role === Role.ADMIN ? undefined : auth.driverId,
    vehicleType: query.vehicleType,
    platform: query.platform,
    capturedAt: query.from || query.to ? { gte: query.from, lte: query.to } : undefined,
  };

  const [trips, tripCount, totals, byVehicleType, byPlatform, byLevel] = await Promise.all([
    prisma.trip.findMany({
      where,
      orderBy: { capturedAt: 'desc' },
      skip: (query.page - 1) * query.pageSize,
      take: query.pageSize,
    }),
    prisma.trip.count({ where }),
    prisma.trip.aggregate({
      where,
      _avg: { netProfitPerKm: true, grossRatePerKm: true },
      _sum: { fare: true, distanceKm: true },
    }),
    prisma.trip.groupBy({
      by: ['vehicleType'],
      where,
      _count: { _all: true },
      _avg: { netProfitPerKm: true, grossRatePerKm: true },
      orderBy: { vehicleType: 'asc' },
    }),
    prisma.trip.groupBy({
      by: ['platform'],
      where,
      _count: { _all: true },
      _avg: { netProfitPerKm: true },
      orderBy: { platform: 'asc' },
    }),
    prisma.trip.groupBy({
      by: ['profitabilityLevel'],
      where,
      _count: { _all: true },
      orderBy: { profitabilityLevel: 'asc' },
    }),
  ]);

  const vehicleStats = byVehicleType.map((group) => ({
    vehicleType: group.vehicleType,
    tripCount: group._count._all,
    avgNetProfitPerKm: roundOrNull(toNumber(group._avg.netProfitPerKm)),
    avgGrossRatePerKm: roundOrNull(toNumber(group._avg.grossRatePerKm)),
  }));
  const ranked = vehicleStats
    .filter((v) => v.avgNetProfitPerKm !== null)
    .sort((a, b) => (b.avgNetProfitPerKm ?? 0) - (a.avgNetProfitPerKm ?? 0));

  const levelCounts: Record<ProfitabilityLevel, number> = { GREEN: 0, AMBER: 0, RED: 0 };
  for (const group of byLevel) levelCounts[group.profitabilityLevel] = group._count._all;

  res.json({
    trips: trips.map(serializeTrip),
    pagination: {
      page: query.page,
      pageSize: query.pageSize,
      total: tripCount,
      totalPages: Math.max(1, Math.ceil(tripCount / query.pageSize)),
    },
    analytics: {
      tripCount,
      avgNetProfitPerKm: roundOrNull(toNumber(totals._avg.netProfitPerKm)),
      avgGrossRatePerKm: roundOrNull(toNumber(totals._avg.grossRatePerKm)),
      totalFare: toNumber(totals._sum.fare) ?? 0,
      totalDistanceKm: toNumber(totals._sum.distanceKm) ?? 0,
      bestVehicleType: ranked[0]?.vehicleType ?? null,
      worstVehicleType: ranked.length > 1 ? ranked[ranked.length - 1]!.vehicleType : null,
      byVehicleType: vehicleStats,
      byPlatform: byPlatform.map((group) => ({
        platform: group.platform,
        tripCount: group._count._all,
        avgNetProfitPerKm: roundOrNull(toNumber(group._avg.netProfitPerKm)),
      })),
      byProfitabilityLevel: levelCounts,
    },
  });
});

function roundOrNull(value: number | null): number | null {
  return value === null ? null : round2(value);
}
