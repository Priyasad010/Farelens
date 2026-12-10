import { Router } from 'express';
import { prisma } from '../db';

export const healthRouter = Router();

/**
 * GET /api/health/live - the server is up. Does not touch the database, so a
 * frequent uptime monitor can poll it without waking Neon's free compute
 * (which suspends when idle and has a monthly hours allowance).
 */
healthRouter.get('/live', (_req, res) => {
  res.json({ status: 'ok', uptimeSeconds: Math.round(process.uptime()), timestamp: new Date().toISOString() });
});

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
