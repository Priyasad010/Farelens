import type { Prisma, Trip, VehicleRate } from '@prisma/client';

/**
 * Prisma returns NUMERIC columns as Decimal objects, which JSON-serialize as
 * strings. API responses use plain numbers; values are stored with at most
 * 4 decimals, so converting to a JS number loses nothing.
 */
export function toNumber(value: Prisma.Decimal): number;
export function toNumber(value: Prisma.Decimal | null | undefined): number | null;
export function toNumber(value: Prisma.Decimal | null | undefined): number | null {
  return value == null ? null : value.toNumber();
}

export function serializeRate(rate: VehicleRate) {
  return {
    vehicleType: rate.vehicleType,
    displayName: rate.displayName,
    pickmeCommissionRate: toNumber(rate.pickmeCommissionRate),
    uberCommissionRate: toNumber(rate.uberCommissionRate),
    runningCostPerKm: toNumber(rate.runningCostPerKm),
    minProfitableRatePerKm: toNumber(rate.minProfitableRatePerKm),
    updatedAt: rate.updatedAt.toISOString(),
  };
}

export function serializeTrip(trip: Trip) {
  return {
    id: trip.id,
    driverId: trip.driverId,
    clientTripId: trip.clientTripId,
    platform: trip.platform,
    vehicleType: trip.vehicleType,
    fare: toNumber(trip.fare),
    distanceKm: toNumber(trip.distanceKm),
    grossRatePerKm: toNumber(trip.grossRatePerKm),
    netProfitPerKm: toNumber(trip.netProfitPerKm),
    profitabilityLevel: trip.profitabilityLevel,
    capturedAt: trip.capturedAt.toISOString(),
    createdAt: trip.createdAt.toISOString(),
  };
}

/** Rounds to 2 decimals for currency-style values. */
export function round2(value: number): number {
  return Math.round(value * 100) / 100;
}
