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

// ---- Billing (Pro plan). Mirror backend/src/routes/admin.ts and src/lib/plan.ts. ----

export const BILLING_PLANS = ['MONTHLY', 'YEARLY'] as const;
export type BillingPlan = (typeof BILLING_PLANS)[number];

export interface PlanStatus {
  plan: 'PRO' | 'FREE';
  source: 'PAID' | 'TRIAL' | 'ADMIN' | 'NONE';
  proUntil: string | null;
  daysLeft: number | null;
  trialEndsAt: string;
  trialExpired: boolean;
}

export interface AdminDriver {
  id: string;
  name: string;
  role: 'DRIVER' | 'ADMIN';
  isActive: boolean;
  /** "RP-XXXXXX": what the driver writes in the bank transfer remarks. */
  reference: string;
  createdAt: string;
  proExpiresAt: string | null;
  status: PlanStatus;
}

export interface AdminPayment {
  id: string;
  driverId: string;
  driverName: string;
  reference: string;
  plan: BillingPlan;
  amountLkr: number;
  daysGranted: number;
  expiresFrom: string | null;
  expiresTo: string;
  note: string | null;
  createdAt: string;
  voidedAt: string | null;
  voidReason: string | null;
}

export interface BillingSummary {
  paidDrivers: number;
  trialDrivers: number;
  expiredDrivers: number;
  totalDrivers: number;
  monthIncomeLkr: number;
}

export interface PlanOption {
  plan: BillingPlan;
  priceLkr: number;
  days: number;
}

export interface PaymentsResponse {
  payments: AdminPayment[];
  pagination: { page: number; pageSize: number; total: number; totalPages: number };
  totalAmountLkr: number;
}