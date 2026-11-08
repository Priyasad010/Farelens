import { Router } from 'express';
import { prisma } from '../db';

export const healthRouter = Router();

/**
 * GET /api/health - unauthenticated liveness + database check for load
 * balancers and uptime monitors. 503 when the database is unreachable.
 */
healthRouter.get('/', async (_req, res) => {
  const body = {
    uptimeSeconds: Math.round(process.uptime()),
    timestamp: new Date().toISOString(),
  };
  try {
    await prisma.$queryRaw`SELECT 1`;
    res.json({ status: 'ok', database: 'ok', ...body });
  } catch (err) {
    console.error('Health check: database unreachable', err);
    res.status(503).json({ status: 'degraded', database: 'unreachable', ...body });
  }
});
