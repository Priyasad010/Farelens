import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { parse } from 'dotenv';

/**
 * Which database the tests use, and the guard that keeps them away from real
 * data. The tests TRUNCATE every table before each case, so pointing them at
 * the production (Neon) or even the everyday development database would wipe
 * it. The URL is therefore only accepted when BOTH hold:
 *   - the host is this machine (localhost / 127.0.0.1 / ::1), and
 *   - the database name contains "test".
 */

/** Matches docker-compose.yml (user/password rideprofit); the database is created on first run. */
export const DEFAULT_TEST_DATABASE_URL =
  'postgresql://rideprofit:rideprofit@localhost:5432/rideprofit_test?schema=public';

const LOCAL_HOSTS = new Set(['localhost', '127.0.0.1', '[::1]', '::1']);

/** Database name of a Postgres URL ("" when none). */
export function databaseName(url: string): string {
  return decodeURIComponent(new URL(url).pathname.replace(/^\//, ''));
}

/**
 * Throws unless [url] is a local database whose name contains "test".
 * Error messages never include the password.
 */
export function assertSafeTestDatabaseUrl(url: string | undefined): asserts url is string {
  if (!url) throw new Error('Tests need a database URL: set TEST_DATABASE_URL (see backend/.env.example).');

  let parsed: URL;
  try {
    parsed = new URL(url);
  } catch {
    throw new Error('TEST_DATABASE_URL is not a valid URL.');
  }
  const name = databaseName(url);
  const where = `${parsed.hostname}/${name}`;

  if (!LOCAL_HOSTS.has(parsed.hostname)) {
    throw new Error(`Refusing to run tests against ${where}: the test database must be on this machine (localhost).`);
  }
  if (!/^[A-Za-z0-9_]+$/.test(name) || !/test/i.test(name)) {
    throw new Error(`Refusing to run tests against "${name}": the database name must contain "test" (e.g. rideprofit_test).`);
  }
}

/** TEST_DATABASE_URL from the environment, else from backend/.env, else the docker-compose default. */
export function resolveTestDatabaseUrl(): string {
  const fromEnv = process.env.TEST_DATABASE_URL;
  const envFile = resolve(__dirname, '..', '.env');
  const fromFile = existsSync(envFile) ? parse(readFileSync(envFile)).TEST_DATABASE_URL : undefined;
  const url = fromEnv || fromFile || DEFAULT_TEST_DATABASE_URL;
  assertSafeTestDatabaseUrl(url);
  return url;
}

/** The same server's built-in "postgres" database, used to create the test database. */
export function maintenanceUrl(url: string): string {
  const parsed = new URL(url);
  parsed.pathname = '/postgres';
  return parsed.toString();
}
