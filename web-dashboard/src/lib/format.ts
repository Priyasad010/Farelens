import type { Platform, ProfitabilityLevel, VehicleType } from './types';

/** Sri Lanka has no DST, so a fixed offset is exact. */
export const SRI_LANKA_TIME_ZONE = 'Asia/Colombo';
const SRI_LANKA_UTC_OFFSET = '+05:30';

export const VEHICLE_LABELS: Record<VehicleType, string> = {
  BIKE: 'Bike',
  TUK_TUK: 'Tuk',
  ZIP: 'Zip',
  CAR: 'Car',
  SEDAN: 'Sedan',
  VAN_XL: 'Van / XL',
  COURIER: 'Courier',
};

export const PLATFORM_LABELS: Record<Platform, string> = {
  PICKME: 'PickMe',
  UBER: 'Uber',
};

export const LEVEL_LABELS: Record<ProfitabilityLevel, string> = {
  GREEN: 'Green',
  AMBER: 'Amber',
  RED: 'Red',
};

const integer = new Intl.NumberFormat('en-LK', { maximumFractionDigits: 0 });
const oneDecimal = new Intl.NumberFormat('en-LK', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const compact = new Intl.NumberFormat('en-LK', { notation: 'compact', maximumFractionDigits: 1 });
const dateTime = new Intl.DateTimeFormat('en-GB', {
  timeZone: SRI_LANKA_TIME_ZONE,
  dateStyle: 'medium',
  timeStyle: 'short',
});

export const formatInt = (value: number) => integer.format(value);
export const formatKm = (value: number) => oneDecimal.format(value);
/** Auto-compacts large values for stat tiles: 1,284 / 12.9K / 4.2M. */
export const formatCompact = (value: number) => (Math.abs(value) < 10_000 ? integer.format(value) : compact.format(value));
export const formatRate = (value: number | null) => (value === null ? '–' : integer.format(value));
export const formatDateTime = (iso: string) => dateTime.format(new Date(iso));

/** Fraction -> percent for inputs: 0.15 -> "15", 0.125 -> "12.5". */
export const fractionToPercent = (fraction: number) => String(Math.round(fraction * 10_000) / 100);

/** A <input type="date"> value (YYYY-MM-DD) as the start/end of that day in Sri Lanka. */
export const startOfDaySL = (date: string) => `${date}T00:00:00${SRI_LANKA_UTC_OFFSET}`;
export const endOfDaySL = (date: string) => `${date}T23:59:59.999${SRI_LANKA_UTC_OFFSET}`;

/** Date only, in Sri Lanka time: "10 Dec 2026". */
const dateOnlyByLocale = new Map<string, Intl.DateTimeFormat>();
export function formatDate(iso: string, locale: string = 'en-GB'): string {
  let formatter = dateOnlyByLocale.get(locale);
  if (!formatter) {
    formatter = new Intl.DateTimeFormat(locale, { timeZone: SRI_LANKA_TIME_ZONE, dateStyle: 'medium' });
    dateOnlyByLocale.set(locale, formatter);
  }
  return formatter.format(new Date(iso));
}

const dateTimeByLocale = new Map<string, Intl.DateTimeFormat>();
/** Like formatDateTime, in the given locale (en-GB, si-LK, ta-LK). */
export function formatDateTimeIn(iso: string, locale: string): string {
  let formatter = dateTimeByLocale.get(locale);
  if (!formatter) {
    formatter = new Intl.DateTimeFormat(locale, {
      timeZone: SRI_LANKA_TIME_ZONE,
      dateStyle: 'medium',
      timeStyle: 'short',
    });
    dateTimeByLocale.set(locale, formatter);
  }
  return formatter.format(new Date(iso));
}

/** "YYYY-MM" for the current month in Sri Lanka. */
export function currentMonthSL(now: Date = new Date()): string {
  const local = new Date(now.getTime() + 5.5 * 60 * 60 * 1000);
  return `${local.getUTCFullYear()}-${String(local.getUTCMonth() + 1).padStart(2, '0')}`;
}

/** First and last instant of a "YYYY-MM" month in Sri Lanka, for API filters. */
export function monthRangeSL(month: string): { from: string; to: string } | null {
  const match = /^(\d{4})-(0[1-9]|1[0-2])$/.exec(month);
  if (!match) return null;
  const lastDay = new Date(Date.UTC(Number(match[1]), Number(match[2]), 0)).getUTCDate();
  return { from: startOfDaySL(`${month}-01`), to: endOfDaySL(`${month}-${String(lastDay).padStart(2, '0')}`) };
}