import { resolve } from 'node:path';
import { defineConfig } from 'vitest/config';
import { resolveTestDatabaseUrl } from './test/testDatabase';

// Throws here, before anything runs, unless the URL is a local "...test..." database.
const testDatabaseUrl = resolveTestDatabaseUrl();

export default defineConfig({
  test: {
    include: ['test/**/*.test.ts'],
    globalSetup: ['./test/globalSetup.ts'],
    // All files share one database that is emptied before every test, so run them one after another.
    fileParallelism: false,
    testTimeout: 15_000,
    env: {
      NODE_ENV: 'test',
      DATABASE_URL: testDatabaseUrl,
      DIRECT_URL: testDatabaseUrl,
      // src/config.ts calls dotenv, which would otherwise pull in backend/.env (real keys, real prices).
      // Pointing it at a file that does not exist keeps the tests independent of the developer's machine.
      DOTENV_CONFIG_PATH: resolve(__dirname, 'test', '.no-env'),
      JWT_SECRET: 'test-only-secret-test-only-secret-0123456789',
      JWT_TTL_SECONDS: '3600',
      TRUST_PROXY: 'false',
      CORS_ORIGINS: 'http://localhost:3001',
      FUEL_PRICE_SYNC_ENABLED: 'false',
      PRICE_MONTHLY_LKR: '300',
      PRICE_YEARLY_LKR: '2500',
      BANK_NAME: 'Test Bank',
      BANK_BRANCH: 'Colombo',
      BANK_ACCOUNT_NAME: 'Test Account',
      BANK_ACCOUNT_NUMBER: '000111222',
      WHATSAPP_NUMBER: '+94 77 123 4567',
    },
  },
});
