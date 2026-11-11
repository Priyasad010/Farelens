import { Router } from 'express';
import { config } from '../config';

export const appVersionRouter = Router();

/**
 * GET /api/app-version - public update policy for the Android app.
 * The app compares its own versionCode with these numbers; the server never
 * needs to know which version a phone runs.
 */
appVersionRouter.get('/', (req, res) => {
  const latest = Math.max(config.APP_LATEST_VERSION_CODE, config.APP_MIN_VERSION_CODE);
  res.json({
    minVersionCode: config.APP_MIN_VERSION_CODE,
    latestVersionCode: latest,
    latestVersionName: config.APP_LATEST_VERSION_NAME,
    // Without an explicit link, the APK that ships in backend/public/downloads is offered.
    downloadUrl: config.APP_DOWNLOAD_URL || `https://${req.get('host')}/downloads/rideprofit.apk`,
  });
});
