// Prisma CLI configuration (replaces the deprecated package.json#prisma block).
// With a config file Prisma no longer loads .env by itself, so load it here.
import 'dotenv/config';
import { defineConfig } from 'prisma/config';

export default defineConfig({
  schema: 'prisma/schema.prisma',
  migrations: {
    path: 'prisma/migrations',
    seed: 'tsx prisma/seed.ts',
  },
});
