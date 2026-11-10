import 'server-only';
import type {
  AdminDriver,
  AdminPayment,
  BillingPlan,
  BillingSummary,
  PaymentsResponse,
  PlanOption,
  TripFilters,
  TripsResponse,
  VehicleRate,
  VehicleRatePatch,
  VehicleType,
} from './types';

/**
 * Server-side backend client. `server-only` makes importing this from a
 * client component a build error, so the admin API key never ships to the
 * browser.
 */

const BACKEND_URL = (process.env.BACKEND_URL ?? 'http://localhost:3000').replace(/\/+$/, '');

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
    this.name = 'ApiError';
  }
}

interface TokenResponse {
  accessToken: string;
  expiresIn: number;
}

/** Cached JWT, shared by all requests in this server process. */
let cachedToken: { value: string; expiresAt: number } | null = null;

/** Refresh a minute early so a token never expires mid-request. */
const TOKEN_REFRESH_MARGIN_MS = 60_000;

async function getAccessToken(): Promise<string> {
  if (cachedToken && Date.now() < cachedToken.expiresAt - TOKEN_REFRESH_MARGIN_MS) {
    return cachedToken.value;
  }
  const apiKey = process.env.DASHBOARD_API_KEY;
  if (!apiKey) {
    throw new ApiError('DASHBOARD_API_KEY is not set. Add it to web-dashboard/.env.local.', 500);
  }

  const res = await fetch(`${BACKEND_URL}/api/auth/token`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ apiKey }),
    cache: 'no-store',
  });
  if (!res.ok) {
    throw new ApiError(`Could not sign in to the backend (HTTP ${res.status}). Check DASHBOARD_API_KEY.`, res.status);
  }
  const body = (await res.json()) as TokenResponse;
  cachedToken = { value: body.accessToken, expiresAt: Date.now() + body.expiresIn * 1000 };
  return cachedToken.value;
}

async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const send = async () =>
    fetch(`${BACKEND_URL}${path}`, {
      ...init,
      headers: {
        ...(init.body ? { 'Content-Type': 'application/json' } : {}),
        ...init.headers,
        Authorization: `Bearer ${await getAccessToken()}`,
      },
      cache: 'no-store',
    });

  let res = await send();
  if (res.status === 401) {
    // Token expired early or the backend's JWT_SECRET changed: retry once.
    cachedToken = null;
    res = await send();
  }
  if (!res.ok) {
    const body = (await res.json().catch(() => null)) as { error?: { message?: string } } | null;
    throw new ApiError(body?.error?.message ?? `Request failed (HTTP ${res.status})`, res.status);
  }
  return (await res.json()) as T;
}

export async function getRates(): Promise<VehicleRate[]> {
  const body = await apiFetch<{ rates: VehicleRate[] }>('/api/rates');
  return body.rates;
}

export async function updateRate(type: VehicleType, patch: VehicleRatePatch): Promise<VehicleRate> {
  const body = await apiFetch<{ rate: VehicleRate }>(`/api/rates/${type}`, {
    method: 'PUT',
    body: JSON.stringify(patch),
  });
  return body.rate;
}

export async function getTrips(filters: TripFilters = {}): Promise<TripsResponse> {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(filters)) {
    if (value !== undefined && value !== '') params.set(key, String(value));
  }
  const query = params.toString();
  return apiFetch<TripsResponse>(`/api/trips${query ? `?${query}` : ''}`);
}

// ---- Billing ----

export async function getBillingSummary(): Promise<BillingSummary> {
  return apiFetch<BillingSummary>('/api/admin/summary');
}

/** List prices come from the backend config, so they are never hardcoded here. */
export async function getPlanOptions(): Promise<PlanOption[]> {
  const body = await apiFetch<{ plans: PlanOption[] }>('/api/billing');
  return body.plans;
}

export async function searchDrivers(q?: string): Promise<AdminDriver[]> {
  const query = q ? `?q=${encodeURIComponent(q)}` : '';
  const body = await apiFetch<{ drivers: AdminDriver[] }>(`/api/admin/drivers${query}`);
  return body.drivers;
}

/** Creates a driver. The returned apiKey exists only in this response; show it once. */
export async function createDriver(name: string): Promise<{ driver: AdminDriver; apiKey: string }> {
  return apiFetch('/api/admin/drivers', { method: 'POST', body: JSON.stringify({ name }) });
}

export async function setDriverActive(driverId: string, isActive: boolean): Promise<AdminDriver> {
  const body = await apiFetch<{ driver: AdminDriver }>(`/api/admin/drivers/${encodeURIComponent(driverId)}`, {
    method: 'PATCH',
    body: JSON.stringify({ isActive }),
  });
  return body.driver;
}

/** Replaces the driver's API key; the old one stops working at once. */
export async function rotateDriverKey(driverId: string): Promise<{ driver: AdminDriver; apiKey: string }> {
  return apiFetch(`/api/admin/drivers/${encodeURIComponent(driverId)}/rotate-key`, { method: 'POST' });
}

export async function getPayments(filters: { from?: string; to?: string; page?: number } = {}): Promise<PaymentsResponse> {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(filters)) {
    if (value !== undefined && value !== '') params.set(key, String(value));
  }
  const query = params.toString();
  return apiFetch<PaymentsResponse>(`/api/admin/payments${query ? `?${query}` : ''}`);
}

export interface GrantProInput {
  plan: BillingPlan;
  amountLkr?: number;
  note?: string;
  /** Idempotency key: the same value never grants twice. */
  requestId: string;
}

export async function grantPro(driverId: string, input: GrantProInput): Promise<{ payment: AdminPayment; driver: AdminDriver }> {
  return apiFetch(`/api/admin/drivers/${encodeURIComponent(driverId)}/grant-pro`, {
    method: 'POST',
    body: JSON.stringify(input),
  });
}

export async function voidPayment(paymentId: string, reason: string): Promise<{ payment: AdminPayment; driver: AdminDriver }> {
  return apiFetch(`/api/admin/payments/${encodeURIComponent(paymentId)}/void`, {
    method: 'POST',
    body: JSON.stringify({ reason }),
  });
}

/** Human-readable message for an error thrown by this module or by fetch. */
export function describeError(error: unknown): string {
  if (error instanceof ApiError) return error.message;
  // fetch() throws TypeError("fetch failed") when the backend is down.
  if (error instanceof TypeError) return `Cannot reach the backend at ${BACKEND_URL}. Is it running?`;
  return 'Something went wrong while loading data.';
}
