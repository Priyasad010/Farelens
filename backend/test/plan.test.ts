import { Role } from '@prisma/client';
import { describe, expect, it } from 'vitest';
import { TRIAL_DAYS, computePlanStatus, driverReference, extendedExpiry, newTrialEnd } from '../src/lib/plan';

const NOW = new Date('2026-12-10T10:00:00.000Z');
const DAY = 24 * 60 * 60 * 1000;
const at = (offsetMs: number) => new Date(NOW.getTime() + offsetMs);

/** A normal (non-admin) driver. */
const driver = (trialEndsAt: Date, proExpiresAt: Date | null = null) => ({
  role: Role.DRIVER,
  trialEndsAt,
  proExpiresAt,
});

describe('computePlanStatus', () => {
  it('trial still running -> Pro from the trial', () => {
    const status = computePlanStatus(driver(at(5 * DAY)), NOW);
    expect(status).toMatchObject({
      plan: 'PRO',
      source: 'TRIAL',
      daysLeft: 5,
      proUntil: at(5 * DAY).toISOString(),
      trialExpired: false,
    });
  });

  it('trial over and never paid -> Free', () => {
    const status = computePlanStatus(driver(at(-1 * DAY)), NOW);
    expect(status).toMatchObject({ plan: 'FREE', source: 'NONE', proUntil: null, daysLeft: null, trialExpired: true });
  });

  it('paid until a future date (trial over) -> Pro from the payment', () => {
    const status = computePlanStatus(driver(at(-20 * DAY), at(30 * DAY)), NOW);
    expect(status).toMatchObject({ plan: 'PRO', source: 'PAID', daysLeft: 30, proUntil: at(30 * DAY).toISOString() });
  });

  it('paid but expired (trial over) -> Free', () => {
    const status = computePlanStatus(driver(at(-40 * DAY), at(-1 * DAY)), NOW);
    expect(status).toMatchObject({ plan: 'FREE', source: 'NONE', trialExpired: true });
  });

  it('paid but expired while the trial is still running -> Pro from the trial', () => {
    const status = computePlanStatus(driver(at(3 * DAY), at(-1 * DAY)), NOW);
    expect(status).toMatchObject({ plan: 'PRO', source: 'TRIAL', daysLeft: 3 });
  });

  it('trial and payment both active -> whichever ends later is shown', () => {
    expect(computePlanStatus(driver(at(10 * DAY), at(30 * DAY)), NOW)).toMatchObject({ source: 'PAID', daysLeft: 30 });
    expect(computePlanStatus(driver(at(30 * DAY), at(10 * DAY)), NOW)).toMatchObject({ source: 'TRIAL', daysLeft: 30 });
  });

  it('a tie goes to the payment', () => {
    expect(computePlanStatus(driver(at(7 * DAY), at(7 * DAY)), NOW).source).toBe('PAID');
  });

  it('a partial last day still counts as one day left', () => {
    expect(computePlanStatus(driver(at(60 * 60 * 1000)), NOW).daysLeft).toBe(1);
  });

  it('access ends exactly at the expiry instant', () => {
    expect(computePlanStatus(driver(at(-DAY), NOW), NOW).plan).toBe('FREE');
    expect(computePlanStatus(driver(at(-DAY), at(1)), NOW).plan).toBe('PRO');
  });

  it('admin accounts are always Pro with no end date', () => {
    const status = computePlanStatus({ role: Role.ADMIN, trialEndsAt: at(-90 * DAY), proExpiresAt: null }, NOW);
    expect(status).toMatchObject({ plan: 'PRO', source: 'ADMIN', proUntil: null, daysLeft: null, trialExpired: false });
  });

  it('a voided payment takes Pro away again: expiry restored to "never paid"', () => {
    const trialOver = at(-20 * DAY);
    const paid = computePlanStatus(driver(trialOver, extendedExpiry(null, 30, NOW)), NOW);
    expect(paid.plan).toBe('PRO');
    // Voiding restores proExpiresAt to what it was before the payment (null here).
    const afterVoid = computePlanStatus(driver(trialOver, null), NOW);
    expect(afterVoid.plan).toBe('FREE');
  });
});

describe('extendedExpiry', () => {
  it('never paid: counts from now', () => {
    expect(extendedExpiry(null, 30, NOW)).toEqual(at(30 * DAY));
  });

  it('already expired: counts from now, not from the old expiry', () => {
    expect(extendedExpiry(at(-10 * DAY), 30, NOW)).toEqual(at(30 * DAY));
  });

  it('renewing early keeps the days left: counts from the current expiry', () => {
    expect(extendedExpiry(at(10 * DAY), 30, NOW)).toEqual(at(40 * DAY));
  });
});

describe('newTrialEnd', () => {
  it('is exactly 14 days from the given moment, whatever the database time zone', () => {
    expect(TRIAL_DAYS).toBe(14);
    expect(newTrialEnd(NOW)).toEqual(at(14 * DAY));
  });
});

describe('driverReference', () => {
  it('is RP- plus the last 6 characters of the id, upper-cased', () => {
    expect(driverReference('cm9abc123def456xyz')).toBe('RP-456XYZ');
  });
});
