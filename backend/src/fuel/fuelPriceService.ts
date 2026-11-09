import type { FuelPriceRevision } from '@prisma/client';
import { prisma } from '../db';
import { toNumber } from '../lib/serialize';
import { fetchCeypetcoPrices, type FuelPriceSet } from './ceypetco';

/**
 * A new Ceypetco price more than this far from the current one is treated as
 * a bad read and not published (CPC monthly revisions move a few percent).
 * An admin can still set it manually.
 */
const MAX_AUTO_CHANGE = 0.35;

export type RefreshResult =
  | { status: 'updated'; revision: FuelPriceRevision }
  | { status: 'unchanged'; revision: FuelPriceRevision }
  | { status: 'rejected'; reason: string };

/** The newest revision, or null before the first sync. */
export function getCurrentFuelPrices(): Promise<FuelPriceRevision | null> {
  return prisma.fuelPriceRevision.findFirst({ orderBy: [{ effectiveFrom: 'desc' }, { createdAt: 'desc' }] });
}

function samePrices(revision: FuelPriceRevision, prices: FuelPriceSet): boolean {
  return (
    toNumber(revision.petrol92) === prices.petrol92 &&
    toNumber(revision.petrol95) === prices.petrol95 &&
    toNumber(revision.autoDiesel) === prices.autoDiesel &&
    toNumber(revision.superDiesel) === prices.superDiesel &&
    revision.effectiveFrom.getTime() === prices.effectiveFrom.getTime()
  );
}

function suspiciousChange(revision: FuelPriceRevision, prices: FuelPriceSet): string | null {
  const pairs: [string, number, number][] = [
    ['petrol92', toNumber(revision.petrol92), prices.petrol92],
    ['petrol95', toNumber(revision.petrol95), prices.petrol95],
    ['autoDiesel', toNumber(revision.autoDiesel), prices.autoDiesel],
    ['superDiesel', toNumber(revision.superDiesel), prices.superDiesel],
  ];
  for (const [name, before, after] of pairs) {
    if (Math.abs(after - before) / before > MAX_AUTO_CHANGE) {
      return `${name} would change from ${before} to ${after} (over ${MAX_AUTO_CHANGE * 100}%)`;
    }
  }
  return null;
}

/**
 * Pulls Ceypetco's prices and stores a new revision if anything changed.
 * Throws CeypetcoError if Ceypetco can't be read.
 */
export async function refreshFromCeypetco(): Promise<RefreshResult> {
  const prices = await fetchCeypetcoPrices();
  const current = await getCurrentFuelPrices();

  if (current && samePrices(current, prices)) return { status: 'unchanged', revision: current };
  if (current && current.source !== 'seed') {
    const reason = suspiciousChange(current, prices);
    if (reason) return { status: 'rejected', reason };
  }

  const revision = await prisma.fuelPriceRevision.create({ data: { ...prices, source: 'ceypetco' } });
  return { status: 'updated', revision };
}

/** How long a Ceypetco check counts as fresh for on-request refreshes. */
const LAZY_REFRESH_INTERVAL_MS = 30 * 60_000;

/** Longest a request waits for Ceypetco before answering with stored prices. */
const LAZY_REFRESH_TIMEOUT_MS = 5_000;

/** Last on-request check in this server instance (epoch ms). */
let lastLazyCheckAt = 0;

/**
 * Checks Ceypetco if this instance hasn't in the last 30 minutes. Lets hosts
 * without a background scheduler (Vercel) stay current: any app asking for
 * prices triggers the check. Never throws and never waits more than 5 s;
 * on failure the stored prices are served as before.
 */
export async function refreshIfStale(): Promise<void> {
  if (Date.now() - lastLazyCheckAt < LAZY_REFRESH_INTERVAL_MS) return;
  lastLazyCheckAt = Date.now();
  const timeout = new Promise<'timeout'>((resolve) => setTimeout(() => resolve('timeout'), LAZY_REFRESH_TIMEOUT_MS).unref());
  try {
    const result = await Promise.race([refreshFromCeypetco(), timeout]);
    if (result !== 'timeout' && result.status === 'updated') {
      console.log(`[fuel] Updated from Ceypetco on request (from ${result.revision.effectiveFrom.toISOString().slice(0, 10)})`);
    }
  } catch (err) {
    console.warn(`[fuel] On-request Ceypetco check failed: ${(err as Error).message}`);
  }
}

/** Admin override, e.g. if Ceypetco's feed is down on revision day. */
export function setManualFuelPrices(prices: FuelPriceSet): Promise<FuelPriceRevision> {
  return prisma.fuelPriceRevision.create({ data: { ...prices, source: 'manual' } });
}

/** API shape. Keys match the Android app's FuelType enum. */
export function serializeFuelPrices(revision: FuelPriceRevision) {
  return {
    effectiveFrom: revision.effectiveFrom.toISOString().slice(0, 10),
    prices: {
      PETROL_92: toNumber(revision.petrol92),
      PETROL_95: toNumber(revision.petrol95),
      AUTO_DIESEL: toNumber(revision.autoDiesel),
      SUPER_DIESEL: toNumber(revision.superDiesel),
    },
    source: revision.source,
    updatedAt: revision.createdAt.toISOString(),
  };
}
