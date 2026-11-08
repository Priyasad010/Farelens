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
