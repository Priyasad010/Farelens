/**
 * API response types. Mirror backend/src/lib/serialize.ts and
 * backend/src/routes/trips.ts; update both sides together.
 */

export const VEHICLE_TYPES = ['BIKE', 'TUK_TUK', 'ZIP', 'CAR', 'SEDAN', 'VAN_XL', 'COURIER'] as const;
export type VehicleType = (typeof VEHICLE_TYPES)[number];

export const PLATFORMS = ['PICKME', 'UBER'] as const;
export type Platform = (typeof PLATFORMS)[number];

export const PROFITABILITY_LEVELS = ['GREEN', 'AMBER', 'RED'] as const;
export type ProfitabilityLevel = (typeof PROFITABILITY_LEVELS)[number];

export interface VehicleRate {
  vehicleType: VehicleType;
  displayName: string;
  /** Fraction: 0.15 = 15%. */
  pickmeCommissionRate: number;
  uberCommissionRate: number;
  runningCostPerKm: number;
  minProfitableRatePerKm: number;
  updatedAt: string;
}

export type VehicleRatePatch = Partial<Omit<VehicleRate, 'vehicleType' | 'updatedAt'>>;

export interface Trip {
  id: string;
  driverId: string;
  clientTripId: string;
  platform: Platform;
  vehicleType: VehicleType;
  fare: number;
  distanceKm: number;
  grossRatePerKm: number;
  netProfitPerKm: number;
  profitabilityLevel: ProfitabilityLevel;
  capturedAt: string;
  createdAt: string;
}

export interface VehicleStats {
  vehicleType: VehicleType;
  tripCount: number;
  avgNetProfitPerKm: number | null;
  avgGrossRatePerKm: number | null;
}

export interface TripAnalytics {
  tripCount: number;
  avgNetProfitPerKm: number | null;
  avgGrossRatePerKm: number | null;
  totalFare: number;
  totalDistanceKm: number;
  bestVehicleType: VehicleType | null;
  worstVehicleType: VehicleType | null;
  byVehicleType: VehicleStats[];
  byPlatform: { platform: Platform; tripCount: number; avgNetProfitPerKm: number | null }[];
  byProfitabilityLevel: Record<ProfitabilityLevel, number>;
}

export interface TripsResponse {
  trips: Trip[];
  pagination: { page: number; pageSize: number; total: number; totalPages: number };
  analytics: TripAnalytics;
}

export interface TripFilters {
  from?: string;
  to?: string;
  vehicleType?: VehicleType;
  platform?: Platform;
  page?: number;
  pageSize?: number;
}
