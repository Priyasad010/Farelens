/**
 * The newest released app version. Written by scripts/release.ps1, so the APK in
 * backend/public/downloads and this number always change together.
 * GET /api/app-version offers an update to every app whose versionCode is lower.
 */
export const RELEASE = { versionCode: 2, versionName: '0.2.0' } as const;