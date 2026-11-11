import 'dotenv/config';
import { z } from 'zod';

/**
 * Environment configuration, validated once at startup. The process exits
 * with a readable message instead of failing later on a missing variable.
 */
const EnvSchema = z.object({
  NODE_ENV: z.enum(['development', 'test', 'production']).default('development'),
  PORT: z.coerce.number().int().positive().default(3000),
  DATABASE_URL: z.string().min(1, 'DATABASE_URL is required'),
  JWT_SECRET: z.string().min(32, 'JWT_SECRET must be at least 32 characters'),
  JWT_TTL_SECONDS: z.coerce.number().int().positive().default(12 * 60 * 60),
  CORS_ORIGINS: z.string().default('http://localhost:3001'),
  // z.coerce.boolean() would treat the string "false" as true.
  TRUST_PROXY: z
    .enum(['true', 'false'])
    .default('false')
    .transform((value) => value === 'true'),
  /** Poll Ceypetco for fuel price revisions. Turn off in tests. */
  FUEL_PRICE_SYNC_ENABLED: z
    .enum(['true', 'false'])
    .default('true')
    .transform((value) => value === 'true'),
  FUEL_PRICE_SYNC_INTERVAL_MINUTES: z.coerce.number().int().min(5).max(24 * 60).default(30),
  /**
   * Shared secret for the daily fuel price cron (GET /api/fuel-prices/cron).
   * Vercel sends it automatically as "Authorization: Bearer <CRON_SECRET>".
   */
  CRON_SECRET: z.string().min(16).optional(),
  /** Pro list prices in LKR. Config, not code, so prices can change without a release. */
  PRICE_MONTHLY_LKR: z.coerce.number().int().positive().default(300),
  PRICE_YEARLY_LKR: z.coerce.number().int().positive().default(2500),
  /** Shown in the app's Upgrade screen. Leave empty until you decide. */
  BANK_NAME: z.string().default(''),
  BANK_BRANCH: z.string().default(''),
  BANK_ACCOUNT_NAME: z.string().default(''),
  BANK_ACCOUNT_NUMBER: z.string().default(''),
  /** Where drivers send the receipt, international format without "+", e.g. 94771234567. */
  WHATSAPP_NUMBER: z.string().default(''),
  /**
   * App update policy, changed in Vercel env without a release. Phones older than
   * the minimum version code must update; older than latest get an optional prompt.
   */
  APP_MIN_VERSION_CODE: z.coerce.number().int().min(1).default(1),
  APP_LATEST_VERSION_CODE: z.coerce.number().int().min(1).default(1),
  APP_LATEST_VERSION_NAME: z.string().default(''),
  /** Where the APK can be downloaded. Empty hides the download button. */
  APP_DOWNLOAD_URL: z.string().default(''),
  /** Ceypetco's public price feed (the one ceypetco.gov.lk itself loads). */
  CEYPETCO_PRICES_URL: z
    .string()
    .url()
    .default('https://api.ceypetco.gov.lk/api/admin/fuel-prices/active?limit=100'),
});

const parsed = EnvSchema.safeParse(process.env);
if (!parsed.success) {
  console.error('Invalid environment configuration:', parsed.error.flatten().fieldErrors);
  process.exit(1);
}

const env = parsed.data;

export const config = {
  ...env,
  isProduction: env.NODE_ENV === 'production',
  corsOrigins: env.CORS_ORIGINS.split(',')
    .map((origin) => origin.trim())
    .filter(Boolean),
} as const;
