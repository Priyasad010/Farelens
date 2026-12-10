import { BillingPlan, Role, type Driver } from '@prisma/client';
import { config } from '../config';

export const PLAN_DAYS: Record<BillingPlan, number> = {
  MONTHLY: 30,
  YEARLY: 365,
};

export function planPriceLkr(plan: BillingPlan): number {
  return plan === BillingPlan.MONTHLY ? config.PRICE_MONTHLY_LKR : config.PRICE_YEARLY_LKR;
}

/** Short code a driver writes in the bank-transfer remarks, e.g. "RP-K3X9QZ". */
export function driverReference(driverId: string): string {
  return `RP-${driverId.slice(-6).toUpperCase()}`;
}

export type PlanSource = 'PAID' | 'TRIAL' | 'ADMIN' | 'NONE';

export interface PlanStatus {
  /** What the app should unlock right now. */
  plan: 'PRO' | 'FREE';
  /** Why: paid subscription, free trial, admin account, or nothing (free). */
  source: PlanSource;
  /** When Pro access ends; null for admins and for free users. */
  proUntil: string | null;
  /** Whole days left, rounded up (0 on the last partial day is still 1). Null if not Pro. */
  daysLeft: number | null;
  trialEndsAt: string;
  /** True once the free trial has run out and nothing has been paid. */
  trialExpired: boolean;
}

const MS_PER_DAY = 24 * 60 * 60 * 1000;

/** Length of the free Pro trial every new driver gets. */
export const TRIAL_DAYS = 14;

/**
 * When a trial that starts now ends. Set from code on purpose instead of
 * relying on the column's SQL default: that default is evaluated in the
 * database session's time zone, so on a server that is not on UTC (such as a
 * local PostgreSQL in Sri Lanka) the trial came out 5.5 hours too long.
 */
export function newTrialEnd(now: Date = new Date()): Date {
  return new Date(now.getTime() + TRIAL_DAYS * MS_PER_DAY);
}

/**
 * The only place that decides who is Pro. Always computed on the server from
 * stored timestamps; the app never counts days itself, so changing the phone's
 * clock cannot extend access.
 */
export function computePlanStatus(
  driver: Pick<Driver, 'role' | 'trialEndsAt' | 'proExpiresAt'>,
  now: Date = new Date(),
): PlanStatus {
  const trialEndsAt = driver.trialEndsAt.toISOString();

  if (driver.role === Role.ADMIN) {
    return { plan: 'PRO', source: 'ADMIN', proUntil: null, daysLeft: null, trialEndsAt, trialExpired: false };
  }

  const paidActive = driver.proExpiresAt !== null && driver.proExpiresAt > now;
  const trialActive = driver.trialEndsAt > now;

  // The later of the two ends decides the display; paid wins a tie.
  if (paidActive || trialActive) {
    const paidEnd = paidActive ? driver.proExpiresAt!.getTime() : 0;
    const trialEnd = trialActive ? driver.trialEndsAt.getTime() : 0;
    const source: PlanSource = paidEnd >= trialEnd ? 'PAID' : 'TRIAL';
    const end = Math.max(paidEnd, trialEnd);
    return {
      plan: 'PRO',
      source,
      proUntil: new Date(end).toISOString(),
      daysLeft: Math.ceil((end - now.getTime()) / MS_PER_DAY),
      trialEndsAt,
      trialExpired: false,
    };
  }

  return {
    plan: 'FREE',
    source: 'NONE',
    proUntil: null,
    daysLeft: null,
    trialEndsAt,
    trialExpired: true,
  };
}

/**
 * New expiry when granting `days`: extends from the current paid expiry if it
 * is still in the future, otherwise from now. Renewing early never loses days.
 * Trial days are separate and not consumed or extended by paying.
 */
export function extendedExpiry(current: Date | null, days: number, now: Date = new Date()): Date {
  const base = current !== null && current > now ? current : now;
  return new Date(base.getTime() + days * MS_PER_DAY);
}
