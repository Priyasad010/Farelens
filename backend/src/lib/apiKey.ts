import { createHash, randomBytes } from 'node:crypto';

export const API_KEY_PREFIX = 'rpa_';

/** A new random API key: "rpa_" + 256 bits, base64url. Show it once, store only the hash. */
export function generateApiKey(): string {
  return API_KEY_PREFIX + randomBytes(32).toString('base64url');
}

/**
 * SHA-256 rather than bcrypt/argon2: keys are 256-bit random values, so
 * brute force is infeasible without a slow hash, and a deterministic hash
 * allows a direct indexed lookup by key.
 */
export function hashApiKey(apiKey: string): string {
  return createHash('sha256').update(apiKey, 'utf8').digest('hex');
}
