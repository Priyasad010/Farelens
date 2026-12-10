# FareLens

[![CI](https://github.com/Priyasad010/Farelens/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Priyasad010/Farelens/actions/workflows/ci.yml)
[![API status](https://img.shields.io/badge/API%20uptime-status%20page-blue)](https://stats.uptimerobot.com/O792DTRmfI)

> Formerly "RideProfit". The code, the Android package (`com.rideprofitanalyzer`), the Vercel project (`rideprofit-api`) and the APK file name (`rideprofit.apk`) keep the old name on purpose: changing the package name would stop installed apps from updating, and changing the URLs would break links already shared.

Android overlay app for PickMe and Uber drivers in Sri Lanka. While a ride request is on screen, a floating card shows
how profitable it is (profit per km and per hour, colour rated), after commission, running cost and the pickup drive.
There is a free plan and a paid Pro plan (14-day trial, then bank transfer).

| Part | Folder | Stack |
|---|---|---|
| Android app | `android/` | Kotlin, Jetpack Compose, Room, DataStore, AccessibilityService, WorkManager |
| Backend API | `backend/` | Node.js, Express 5, TypeScript, Prisma, PostgreSQL (Neon), deployed on Vercel |
| Admin dashboard | `web-dashboard/` | Next.js (App Router), TypeScript, Tailwind CSS, English / Sinhala / Tamil |

[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) explains how the pieces fit together (diagram, key decisions, data flow, testing).
`CLAUDE.md` is the project log: phases, the Free/Pro feature matrix, data model facts and build notes.

## Branches and releases

- `main` is production. Pushing to `main` deploys the backend to Vercel automatically, so keep it working.
- Do day-to-day work on `dev`, let CI go green, then merge into `main`.
- Tag each release: `git tag -a v0.1.0 -m "..."` and `git push origin v0.1.0`.
- CI (`.github/workflows/ci.yml`) runs the Android unit tests and release build, the backend type check and tests (against a
  Postgres service container), and the dashboard build.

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

## Tests

Backend (Vitest + Supertest, against a real PostgreSQL):

```bash
cd backend
npm test
```

- The API tests need a Postgres server on this machine. `docker compose up -d` provides one that works without any setup
  (user and password `rideprofit`). If you use another local Postgres, put its URL in `backend/.env` as
  `TEST_DATABASE_URL`. The `rideprofit_test` database and its tables are created automatically on the first run.
- The tests empty every table before each case. They therefore **refuse to run** unless the database is on this machine and
  its name contains `test`, so they cannot be pointed at Neon by mistake.
- `npm run typecheck` checks the source and the tests.

Android: `./gradlew :app:testDebugUnitTest` (see "Run it locally" above).

## Releasing an APK

1. Create a keystore once and keep two backups of it: the file and its password. Without them an installed app can
   never be updated. Put the details in `android/keystore.properties` (git-ignored):
   `storeFile`, `storePassword`, `keyAlias`, `keyPassword`.
2. From the repository root run `.\scripts\release.ps1 -VersionName 0.2.0`. It raises `versionCode`, runs the tests,
   builds the signed APK, copies it to `backend/public/downloads/rideprofit.apk` and writes `backend/src/releaseInfo.ts`.
3. Commit on `dev`, wait for CI, merge into `main`. The push deploys the APK and the update notice together: every
   installed app that is older then shows "A new version is available" and opens the download link. Android never
   installs a sideloaded app silently, so the driver taps Install once. Nothing has to be changed in Vercel.
4. Raise `APP_MIN_VERSION_CODE` in Vercel (and redeploy) only to force everyone onto the new version.

## Running the business (admin)

- Dashboard > Drivers: create a driver account, copy the API key once and send it to the driver (WhatsApp button).
  The driver pastes it in the app under Settings. The 14-day trial starts when the account is created.
- Dashboard > Payments: when a driver pays by bank transfer and sends the receipt, check your bank account, then
  "Give Pro". A wrong entry can be voided (newest payment only).
- Prices, bank details and the WhatsApp number are environment variables on the backend (`PRICE_*`, `BANK_*`,
  `WHATSAPP_NUMBER`). Change them in Vercel and redeploy.
- The server decides who is Pro. The app only caches the answer until the server-given end date.

## Monitoring

- `GET /api/health` answers 200 when the server and the database both respond, and 503 when the database is unreachable.
- `GET /api/health/live` answers 200 whenever the server is up and never touches the database.
- Live status page: https://stats.uptimerobot.com/O792DTRmfI (UptimeRobot, checks `/api/health/live` every 5 minutes, email alert on downtime).

  ![UptimeRobot status page: all systems operational](docs/img/status-page.png)

- Point an uptime monitor (UptimeRobot, Better Stack) at `https://rideprofit-api.vercel.app/api/health/live`. Neon's free
  compute suspends when idle and has a monthly hours allowance, and a database check every 5 minutes would keep it awake
  around the clock. Check `/api/health` by hand, or with a second monitor on a slow interval, when you want to test the database.

## Things to know

- Never commit `.env` files, `keystore.properties`, `*.jks` or `local.properties`. They are git-ignored.
- Vercel Hobby is for testing only (non-commercial). Move to Vercel Pro or another host before charging real money.
- The Android screens added after Phase 8 have been unit tested and compiled, but see `CLAUDE.md` for what has not
  yet been run on a real device.
- The privacy policy is served by the backend at `/privacy` (English, Sinhala, Tamil).
