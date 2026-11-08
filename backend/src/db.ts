import { PrismaClient } from '@prisma/client';
import { config } from './config';

/** Single Prisma client for the process (it manages its own connection pool). */
export const prisma = new PrismaClient({
  log: config.isProduction ? ['error'] : ['warn', 'error'],
});
