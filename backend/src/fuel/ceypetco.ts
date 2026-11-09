import { z } from 'zod';
import { config } from '../config';

/** Retail prices (LKR per litre) for the four fuels drivers use. */
export interface FuelPriceSet {
  petrol92: number;
  petrol95: number;
  autoDiesel: number;
  superDiesel: number;
  /** When the newest of these prices took effect. */
  effectiveFrom: Date;
}

/**
 * Shape of Ceypetco's public feed, as loaded by ceypetco.gov.lk (Nov 2026):
 *   { success: true, data: [{ product: "Lanka Petrol 92 Octane", price: 424,
 *     type: "fuel", status: "active", effectiveDate: "2026-11-01T00:00:00.000Z" }, ...] }
 * Unknown fields are ignored so small API changes don't break parsing.
 */
const CeypetcoResponse = z.object({
  success: z.boolean(),
  data: z.array(
    z.object({
      product: z.string(),
      price: z.coerce.number(),
      status: z.string().optional(),
      effectiveDate: z.string().optional(),
    }),
  ),
});

/**
 * Matches Ceypetco product names to our four fuels. Patterns, not exact
 * names, because Ceypetco renames products now and then ("Lanka Petrol 95
 * Octane Euro 4"). Kerosene and fuel oils are ignored.
 */
const PRODUCT_PATTERNS: Record<keyof Omit<FuelPriceSet, 'effectiveFrom'>, RegExp> = {
  petrol92: /petrol\s*92/i,
  petrol95: /petrol\s*95/i,
  autoDiesel: /auto\s*diesel/i,
  superDiesel: /super\s*diesel/i,
};

/** A price outside this range is a parse error, not a real price. */
const PLAUSIBLE_LKR = { min: 50, max: 5_000 } as const;

export class CeypetcoError extends Error {
  override name = 'CeypetcoError';
}

/** Fetches and parses the current prices. Throws [CeypetcoError] on any problem. */
export async function fetchCeypetcoPrices(): Promise<FuelPriceSet> {
  let body: unknown;
  try {
    const res = await fetch(config.CEYPETCO_PRICES_URL, {
      headers: { Accept: 'application/json', 'User-Agent': 'RideProfitAnalyzer/1.0 (fuel price sync)' },
      signal: AbortSignal.timeout(15_000),
    });
    if (!res.ok) throw new CeypetcoError(`Ceypetco responded HTTP ${res.status}`);
    body = await res.json();
  } catch (err) {
    if (err instanceof CeypetcoError) throw err;
    throw new CeypetcoError(`Could not reach Ceypetco: ${(err as Error).message}`);
  }

  const parsed = CeypetcoResponse.safeParse(body);
  if (!parsed.success || !parsed.data.success) {
    throw new CeypetcoError('Ceypetco response had an unexpected shape');
  }
  const active = parsed.data.data.filter((item) => !item.status || item.status === 'active');

  const prices: Partial<FuelPriceSet> = {};
  let effectiveFrom = 0;
  for (const [key, pattern] of Object.entries(PRODUCT_PATTERNS) as [keyof typeof PRODUCT_PATTERNS, RegExp][]) {
    const item = active.find((p) => pattern.test(p.product));
    if (!item) throw new CeypetcoError(`Ceypetco response has no product matching ${pattern}`);
    if (!(item.price >= PLAUSIBLE_LKR.min && item.price <= PLAUSIBLE_LKR.max)) {
      throw new CeypetcoError(`Implausible ${key} price from Ceypetco: ${item.price}`);
    }
    prices[key] = item.price;
    const date = item.effectiveDate ? Date.parse(item.effectiveDate) : NaN;
    if (!Number.isNaN(date)) effectiveFrom = Math.max(effectiveFrom, date);
  }

  return {
    petrol92: prices.petrol92!,
    petrol95: prices.petrol95!,
    autoDiesel: prices.autoDiesel!,
    superDiesel: prices.superDiesel!,
    effectiveFrom: effectiveFrom > 0 ? new Date(effectiveFrom) : new Date(),
  };
}
