import { Role } from '@prisma/client';
import request from 'supertest';
import { createApp } from '../src/app';
import { prisma } from '../src/db';
import { generateApiKey, hashApiKey } from '../src/lib/apiKey';
import { newTrialEnd } from '../src/lib/plan';
import { assertSafeTestDatabaseUrl } from './testDatabase';

/** The real Express app, mounted in-process (no port is opened). */
export const app = createApp();

export const DAY_MS = 24 * 60 * 60 * 1000;

/** A moment [n] days from now (negative = in the past). */
export function daysFromNow(n: number): Date {
  return new Date(Date.now() + n * DAY_MS);
}

/** Empties every table. Refuses to run unless the connection is a local test database. */
export async function resetDatabase(): Promise<void> {
  assertSafeTestDatabaseUrl(process.env.DATABASE_URL);
  await prisma.$executeRawUnsafe(
    'TRUNCATE TABLE "payments", "trips", "drivers", "vehicle_rates", "fuel_price_revisions" RESTART IDENTITY CASCADE',
  );
}

export interface TestDriver {
  id: string;
  apiKey: string;
}

interface DriverOptions {
  name?: string;
  role?: Role;
  isActive?: boolean;
  /** Omit for a normal new driver: a 14-day trial starting now. */
  trialEndsAt?: Date;
  proExpiresAt?: Date | null;
}

/** Inserts a driver straight into the database and returns its raw API key. */
export async function createDriver(options: DriverOptions = {}): Promise<TestDriver> {
  const apiKey = generateApiKey();
  const driver = await prisma.driver.create({
    data: {
      name: options.name ?? 'Test Driver',
      apiKeyHash: hashApiKey(apiKey),
      role: options.role ?? Role.DRIVER,
      isActive: options.isActive ?? true,
      trialEndsAt: options.trialEndsAt ?? newTrialEnd(),
      proExpiresAt: options.proExpiresAt ?? null,
    },
  });
  return { id: driver.id, apiKey };
}

/** A driver whose free trial is over and who never paid. */
export const createFreeDriver = (name = 'Free Driver') =>
  createDriver({ name, trialEndsAt: daysFromNow(-1) });

export const createAdmin = () => createDriver({ name: 'Admin', role: Role.ADMIN, trialEndsAt: daysFromNow(-1) });

/** Exchanges an API key for an access token through the real endpoint. */
export async function login(apiKey: string): Promise<string> {
  const res = await request(app).post('/api/auth/token').send({ apiKey });
  if (res.status !== 200) throw new Error(`login failed: ${res.status} ${JSON.stringify(res.body)}`);
  return res.body.accessToken as string;
}

/** Authorization header for [token]. */
export const bearer = (token: string) => ({ Authorization: `Bearer ${token}` });

/** A valid POST /api/trips body; override fields per test. */
export function tripBody(overrides: Record<string, unknown> = {}) {
  return {
    clientTripId: 'trip-0001',
    platform: 'PICKME',
    vehicleType: 'BIKE',
    fare: 480,
    distanceKm: 8.4,
    netProfitPerKm: 48.2,
    profitabilityLevel: 'AMBER',
    capturedAt: new Date().toISOString(),
    ...overrides,
  };
}

/** Unique request id for grant-pro (min 8 characters). */
let requestCounter = 0;
export const nextRequestId = () => `test-request-${String(++requestCounter).padStart(4, '0')}`;
