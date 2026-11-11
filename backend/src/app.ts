import cors from 'cors';
import express from 'express';
import helmet from 'helmet';
import { config } from './config';
import { errorHandler, notFoundHandler } from './middleware/error';
import { adminRouter } from './routes/admin';
import { appVersionRouter } from './routes/appVersion';
import { authRouter } from './routes/auth';
import { billingRouter } from './routes/billing';
import { fuelPricesRouter } from './routes/fuelPrices';
import { healthRouter } from './routes/health';
import { privacyRouter } from './routes/privacy';
import { ratesRouter } from './routes/rates';
import { tripsRouter } from './routes/trips';

/** Builds the Express app without listening, so tests can mount it directly. */
export function createApp() {
  const app = express();

  // Behind a proxy, use X-Forwarded-For for the client IP (rate limiting).
  if (config.TRUST_PROXY) app.set('trust proxy', 1);

  app.use(helmet());
  app.use(
    cors({
      // No Origin header = not a browser (Android app, curl, server-to-server):
      // CORS doesn't apply, so allow. Browsers must be on the allow-list.
      origin: (origin, callback) => {
        callback(null, !origin || config.corsOrigins.includes(origin));
      },
      methods: ['GET', 'POST', 'PUT', 'PATCH', 'OPTIONS'],
      allowedHeaders: ['Content-Type', 'Authorization'],
      maxAge: 600,
    }),
  );
  app.use(express.json({ limit: '100kb' }));

  app.use('/privacy', privacyRouter);
  app.use('/api/health', healthRouter);
  app.use('/api/app-version', appVersionRouter);
  app.use('/api/auth', authRouter);
  app.use('/api/billing', billingRouter);
  app.use('/api/admin', adminRouter);
  app.use('/api/rates', ratesRouter);
  app.use('/api/fuel-prices', fuelPricesRouter);
  app.use('/api/trips', tripsRouter);

  app.use(notFoundHandler);
  app.use(errorHandler);

  return app;
}
