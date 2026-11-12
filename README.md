# RideProfit

Android overlay app for PickMe and Uber drivers in Sri Lanka. While a ride request is on screen, a floating card shows
how profitable it is (profit per km and per hour, colour rated), after commission, running cost and the pickup drive.
There is a free plan and a paid Pro plan (14-day trial, then bank transfer).

| Part | Folder | Stack |
|---|---|---|
| Android app | `android/` | Kotlin, Jetpack Compose, Room, DataStore, AccessibilityService, WorkManager |
| Backend API | `backend/` | Node.js, Express 5, TypeScript, Prisma, PostgreSQL (Neon), deployed on Vercel |
| Admin dashboard | `web-dashboard/` | Next.js (App Router), TypeScript, Tailwind CSS, English / Sinhala / Tamil |

`CLAUDE.md` is the project log: phases, the Free/Pro feature matrix, data model facts and build notes. Read it first.

## Branches and releases

- `main` is production. Pushing to `main` deploys the backend to Vercel automatically, so keep it working.
- Do day-to-day work on `dev`, let CI go green, then merge into `main`.
- Tag each release: `git tag -a v0.1.0 -m "..."` and `git push origin v0.1.0`.
- CI (`.github/workflows/ci.yml`) runs the Android unit tests and release build, the backend type check, and the dashboard build.

## Run it locally

Backend (needs a PostgreSQL database; Neon works):

```bash
cd backend
cp .env.example .env        # fill DATABASE_URL, DIRECT_URL, JWT_SECRET (32+ characters)
npm install
npm run db:deploy
npm run db:seed             # prints a first admin API key
npm run dev                 # http://localhost:3000
```

Dashboard:

```bash
cd web-dashboard
cp .env.example .env.local  # BACKEND_URL, DASHBOARD_API_KEY (an admin key), DASHBOARD_USER, DASHBOARD_PASSWORD
npm install
npm run dev                 # http://127.0.0.1:3001
```

Android: open `android/` in Android Studio, or from a terminal with JDK 21 (Gradle 8.9 needs JDK 17-22):

```bash
cd android
./gradlew :app:testDebugUnitTest        # unit tests
./gradlew :app:assembleDebug            # debug APK
```

To point the app at a backend on your PC, put `apiBaseUrl=http://10.0.2.2:3000/api/` in `android/local.properties`
(emulator). Release builds refuse a non-https URL.

## Releasing an APK

1. Create a keystore once and keep two backups of it: the file and its password. Without them an installed app can
   never be updated. Put the details in `android/keystore.properties` (git-ignored):
   `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
2. Raise `versionCode` and `versionName` in `android/app/build.gradle.kts`.
3. `./gradlew :app:assembleRelease`, then copy `app/build/outputs/apk/release/app-release.apk` to
   `backend/public/downloads/rideprofit.apk`.
4. Commit and push. The APK is then served at `/downloads/rideprofit.apk` on the backend host.
5. In Vercel (backend project) set `APP_LATEST_VERSION_CODE` (and `APP_LATEST_VERSION_NAME`) so drivers are offered the
   update. Raise `APP_MIN_VERSION_CODE` only to force everyone onto the new version. Redeploy after changing env vars.

## Running the business (admin)

- Dashboard > Drivers: create a driver account, copy the API key once and send it to the driver (WhatsApp button).
  The driver pastes it in the app under Settings. The 14-day trial starts when the account is created.
- Dashboard > Payments: when a driver pays by bank transfer and sends the receipt, check your bank account, then
  "Give Pro". A wrong entry can be voided (newest payment only).
- Prices, bank details and the WhatsApp number are environment variables on the backend (`PRICE_*`, `BANK_*`,
  `WHATSAPP_NUMBER`). Change them in Vercel and redeploy.
- The server decides who is Pro. The app only caches the answer until the server-given end date.

## Things to know

- Never commit `.env` files, `keystore.properties`, `*.jks` or `local.properties`. They are git-ignored.
- Vercel Hobby is for testing only (non-commercial). Move to Vercel Pro or another host before charging real money.
- The Android screens added after Phase 8 have been unit tested and compiled, but see `CLAUDE.md` for what has not
  yet been run on a real device.
- The privacy policy is served by the backend at `/privacy` (English, Sinhala, Tamil).
