import { Router } from 'express';
import { config } from '../config';
import { RELEASE } from '../releaseInfo';

export const appVersionRouter = Router();

/**
 * GET /api/app-version - public update policy for the Android app.
 * The app compares its own versionCode with these numbers; the server never
 * needs to know which version a phone runs.
 *
 * "Latest" is the newest of the released version (src/releaseInfo.ts, written together with the APK by
 * scripts/release.ps1) and the APP_LATEST_VERSION_CODE override. Only APP_MIN_VERSION_CODE has to be
 * set by hand, and only to force everyone to update.
 */
appVersionRouter.get('/', (req, res) => {
  const latest = Math.max(config.APP_LATEST_VERSION_CODE, config.APP_MIN_VERSION_CODE, RELEASE.versionCode);
  const name = config.APP_LATEST_VERSION_NAME || (latest === RELEASE.versionCode ? RELEASE.versionName : '');
  res.json({
    minVersionCode: config.APP_MIN_VERSION_CODE,
    latestVersionCode: latest,
    latestVersionName: name,
    // Without an explicit link, the APK that ships in backend/public/downloads is offered.
    downloadUrl: config.APP_DOWNLOAD_URL || `https://${req.get('host')}/downloads/rideprofit.apk`,
  });
});
