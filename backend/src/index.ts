import { createApp } from './app';
import { config } from './config';
import { prisma } from './db';
import { startFuelPriceScheduler } from './fuel/scheduler';

const app = createApp();

const server = app.listen(config.PORT, () => {
  console.log(`RideProfitAnalyzer API listening on http://localhost:${config.PORT} (${config.NODE_ENV})`);
  startFuelPriceScheduler();
});

/** Finish in-flight requests and close DB connections before exiting. */
function shutdown(signal: NodeJS.Signals) {
  console.log(`${signal} received, shutting down`);
  server.close(() => {
    prisma
      .$disconnect()
      .catch((err: unknown) => console.error('Error disconnecting Prisma', err))
      .finally(() => process.exit(0));
  });
  // Don't hang forever on keep-alive connections.
  setTimeout(() => process.exit(1), 10_000).unref();
}

process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
