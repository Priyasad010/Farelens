/**
 * Vercel serverless entry point. Vercel turns every file in /api into a
 * function; vercel.json rewrites all paths here, and Express routes them as
 * usual (req.url keeps the original path).
 *
 * src/index.ts (app.listen + the 30-minute fuel scheduler) is not used on
 * Vercel: functions only run while handling a request. Fuel prices are kept
 * fresh by GET /api/fuel-prices refreshing when stale, plus a daily Vercel
 * cron (see vercel.json).
 */
import { createApp } from '../src/app';

export default createApp();
