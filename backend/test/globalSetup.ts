import { execSync } from 'node:child_process';
import { PrismaClient } from '@prisma/client';
import { databaseName, maintenanceUrl, resolveTestDatabaseUrl } from './testDatabase';

/**
 * Runs once before all test files: makes sure the (local) test database
 * exists and has the current schema, so `npm test` works on a fresh machine
 * and in CI without extra steps.
 */
export default async function setup() {
  const url = resolveTestDatabaseUrl(); // throws unless it is a local *test* database
  await ensureDatabase(url);
  migrate(url);
}

async function ensureDatabase(url: string) {
  const name = databaseName(url);
  const admin = new PrismaClient({ datasourceUrl: maintenanceUrl(url), log: [] });
  try {
    const found = await admin.$queryRaw<unknown[]>`SELECT 1 FROM pg_database WHERE datname = ${name}`;
    if (found.length === 0) {
      // The name was validated as [A-Za-z0-9_]+ by resolveTestDatabaseUrl, so quoting it is safe.
      await admin.$executeRawUnsafe(`CREATE DATABASE "${name}"`);
    }
  } catch (err) {
    const target = new URL(url);
    throw new Error(
      `Cannot reach Postgres at ${target.hostname}:${target.port || 5432} to prepare the test database "${name}". ` +
        'Start it (docker compose up -d) or set TEST_DATABASE_URL in backend/.env to a local database you can use. ' +
        `Cause: ${(err as Error).message.split('\n').filter(Boolean).pop()}`,
    );
  } finally {
    await admin.$disconnect();
  }
}

function migrate(url: string) {
  try {
    execSync('npx prisma migrate deploy', {
      env: { ...process.env, DATABASE_URL: url, DIRECT_URL: url },
      stdio: 'pipe',
    });
  } catch (err) {
    const output = (err as { stdout?: Buffer; stderr?: Buffer });
    throw new Error(`prisma migrate deploy failed on the test database:\n${output.stdout ?? ''}${output.stderr ?? ''}`);
  }
}
