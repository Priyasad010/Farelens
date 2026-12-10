# FareLens (code name: RideProfitAnalyzer)

Product name: **FareLens** (renamed from RideProfit, Nov 2026; only the visible name changed). The Android package
`com.rideprofitanalyzer`, class names, the Vercel project `rideprofit-api` and the APK file name `rideprofit.apk` keep the
old name on purpose: a new package name would stop installed apps from updating and the URLs are already shared.
The launcher icon is the profit gauge (`ic_launcher_*` drawables).

## Project Goal
Android Native (Kotlin) + Web Dashboard.
Floating overlay app for PickMe/Uber drivers in Sri Lanka.
Reads fare + distance via AccessibilityService, shows profit/km in real-time.

## Tech Stack
- Android: Kotlin, Jetpack Compose, Room DB, DataStore, AccessibilityService, WindowManager
- Backend: Node.js + Express 5 + TypeScript + Prisma + PostgreSQL
- Web: Next.js (App Router) + TypeScript + Tailwind CSS

## Current Phase
Phases 1–7 complete (Phase 7 not yet compiled or tested against a running backend).

Backend quick start: `docker compose up -d`, then in backend/: copy .env.example to .env,
`npm install`, `npm run db:deploy`, `npm run db:seed` (prints the admin API key), `npm run dev`.
Dashboard: in web-dashboard/: copy .env.example to .env.local (DASHBOARD_API_KEY = admin key),
`npm install`, `npm run dev` -> http://localhost:3001.

| Phase | Scope | Status |
|---|---|---|
| 1 | Project scaffold, manifest, accessibility config, Constants | Done |
| 2 | RideReaderService (fare/distance parsing) + RideEventBus (SharedFlow) | Done (regexes need calibration on real screens) |
| 3 | VehicleProfile Room DB, FareCalculator, ProfitabilityLevel | Done |
| 4 | OverlayService + RideOverlayView (floating card) | Done |
| 5 | MainActivity, HomeScreen, SettingsScreen, BootReceiver | Done |
| 6 | Backend API (backend/) + Web Dashboard (web-dashboard/) | Scaffold done (not yet run against a real Postgres) |
| 7 | TripLog (Room v2, outbox) + TripSyncRepository (Retrofit) + API key in Settings | Done, needs build + device test |
| 8a | Pro plan backend: 14-day trial + bank-transfer activation (`lib/plan.ts`, `routes/billing.ts`, `routes/admin.ts`) and dashboard `/billing` + `/drivers`, English/Sinhala/Tamil | Done, tested end to end against a Neon dev branch (36 API checks) |
| 8b | Pro plan Android: `ProRepository`, `ProFeature` gating, Home banner, Upgrade screen, Settings plan card | Done: compiles, unit tests pass. Not yet run on a device |
| 9.0 | Parser: trip time + pickup time; profit per hour (`FareCalculator.calculateProfitPerHour`); Room v4 (`profit_lkr`, `pickup_km`, minutes, `accepted`) | Done, unit tested |
| 9.1 A | Tick a request as "taken" (Home list); Requests vs Taken tiles | Done. 9.1 B (auto-detect taken from PickMe's "Today's earnings") NOT started: needs real post-ride screen texts |
| 9.2 | History screen: today (Free), 7 and 30 days (Pro) via `HistoryAnalyzer` | Done, unit tested |
| 9.3 | Best times (Pro) via `BestTimeAnalyzer` (shrinkage, min samples) | Done, unit tested |
| 9.4 | Daily profit goal (Pro): `WorkDay`, `ProfitGoal`, hand entries (Room v5 `profit_adjustments`) | Done, unit tested |
| 9.5 | Commission check on Home + Settings, applies to all vehicles (Free) | Done, unit tested |
| 11a | Release signing (`android/keystore.properties`, git-ignored; keystore in C:\RideProfitKeys, backed up by the owner) and update check: `GET /api/app-version` (env APP_MIN/LATEST_VERSION_CODE, APP_LATEST_VERSION_NAME, APP_DOWNLOAD_URL) + `UpdateDialog` | Done, 7 unit tests; not yet run on a device |
| 11b | Big ride alert (Pro, `BigRide`/`BigRideRule`): limits on trip km, fare, profit per km (any one triggers); special 3-buzz, spoken "big ride", gold banner on the overlay. The app never taps or accepts a ride | Done, unit tested; not yet run on a device |
| 12.1 | Expense tracker (Pro, Room v6 `expenses`): fuel/service/food/fees/other per day, week or month, opened from History. Fuel and service are NOT subtracted from ride profit again (already in the running cost per km); only food, fees and other are | Done, unit tested; not yet run on a device |
| 12.2 | CSV report (Pro): History > Share a report sends the rides and expenses of the period as UTF-8 CSV via the share sheet (FileProvider, cache only, formulas in notes neutralised) | Done, unit tested; the share sheet is not yet tried on a device |
| 12.3 | Weekly summary notification (Pro): Monday 08:00, last Mon-Sun rides taken, profit and best day; `WeeklyReport` (pure) + `WeeklyReportWorker` (one-time work that re-queues itself); switch in Settings; skipped when not Pro, off, no notification permission or no rides. Time-zone and Doze timing not yet checked on a device | Done, unit tested |
| 13 | Backend tests: Vitest + Supertest on a real local Postgres (`backend/test/`, guarded so they cannot touch Neon), 51 tests; CI runs them with a Postgres service container. `GET /api/health/live` (no database) for uptime monitors. `docs/ARCHITECTURE.md` | Done: green locally and in GitHub CI (dev, 10 Dec 2026); not yet merged to main |

Phase 9 has only been compiled and unit-tested (JVM). It has NOT been run on a device: the Room migrations v3->v4->v5,
the overlay per-hour row, and every new screen still need a phone test.

Pro model: server decides (`computePlanStatus`), never the app. Trial = `Driver.trialEndsAt` (DB default 14 days);
paid = `Driver.proExpiresAt`, extended by an admin after confirming the money in the bank account (`Payment` ledger,
void supported). Prices/bank details/WhatsApp number are env config (PRICE_*, BANK_*, WHATSAPP_NUMBER; also set them
in Vercel). The app caches the verdict (`CachedPlan`) and works offline until the server-given `proUntil`.
Deploy the backend BEFORE shipping an APK: an old backend returns no plan, so everyone is Free.
Hosting: Vercel Hobby + Neon are for testing only; Hobby is non-commercial, so move to Vercel Pro or another host before charging.

Free vs Pro (gated on the phone with `isPro`; the server enforces only cloud upload: `POST /api/trips` answers 402 `pro_required` to a Free driver):
- Free: colour rating on the overlay, one short buzz, one active vehicle profile, today on the History screen, last 7 days
  of rides on Home, tick requests as taken, commission check. Trips stay on the phone (upload starts when Pro).
- Pro: exact LKR/km and LKR/hour on the overlay, spoken alerts + 3 vibration rhythms, vehicle auto-detect, History for
  7 and 30 days, Best times, daily profit goal, cloud upload of trips.
Important data fact: the app logs every ride REQUEST it rates, not only accepted rides. "Taken" is what the driver ticked,
so rupee figures (taken profit, goal) come from ticked rides; per-km averages describe the offers.

## Folder Structure
```
android/app/src/main/java/com/rideprofitanalyzer/
  RideProfitApplication.kt  manual DI container (repository, DataStore, app scope)
  accessibility/            RideReaderService: reads PickMe/Uber screens
  overlay/                  OverlayService + RideOverlayView: floating card
  receiver/                 BootReceiver: restores overlay after reboot
  data/RideEventBus.kt      SharedFlow<RideData>: reader -> overlay
  data/db/                  AppDatabase (v6), VehicleProfileDao, TripLogDao, ProfitAdjustmentDao, ExpenseDao
  data/model/               VehicleType, VehicleProfile, TripLog, ProfitAdjustment (Room entities)
  data/prefs/               AppSettingsDataStore (overlay, API key, cached plan, goal, commission flag)
  data/remote/              ApiConfig (Retrofit), TripApiService, TripSyncRepository, ProRepository, dto/
  data/repository/          VehicleRepository, TripHistoryRepository, GoalRepository
  domain/                   Pure Kotlin, unit-tested: FareCalculator, ProStatus/ProFeature, HistoryAnalyzer,
                            BestTimeAnalyzer, WorkDay, ProfitGoal, CommissionRates, RideAlertPolicy
  ui/main/ ui/settings/     Compose screens + ViewModel (Home, Settings)
  ui/history/ ui/besttimes/ ui/pro/   History, Best times, Upgrade + plan banner
  utils/                    Constants, PermissionUtils
backend/                    Express API (src/), Prisma schema + seed (prisma/)
web-dashboard/              Next.js dashboard (src/app/)
docker-compose.yml          Local PostgreSQL
```

## Build Notes
- Android: AGP 8.7.3 + Gradle 8.9 wrapper. Do NOT accept Android Studio's Gradle 9 upgrade
  (Gradle 9 needs AGP 9, a separate migration). Gradle 8.9 needs JDK 17–22; this machine's
  JDKs are 24 and 25 (Studio's bundled JBR), so command-line builds fail; build in Android Studio.
- Command-line build/tests work with Android Studio's downloaded JDK 21:
  `JAVA_HOME=C:\Users\<you>\.jdks\jbr-21.0.11`, then `gradlew :app:testDebugUnitTest --no-daemon` (about 2 min, needs ~2 GB RAM).
- Backend URL: live Vercel by default. To test against a backend on this PC set `apiBaseUrl=http://10.0.2.2:3000/api/`
  (emulator) or `http://localhost:3000/api/` (USB phone + `adb reverse tcp:3000 tcp:3000`) in `android/local.properties`
  (git-ignored) or `-PapiBaseUrl=...`. Release builds refuse a non-https URL.
- Debug applicationId is `com.rideprofitanalyzer.debug`.
- Room schemas are exported to android/app/schemas/; commit them.
- Backend is deployed on Vercel (root dir backend/, auto-deploys on push to main):
  https://rideprofit-api.vercel.app/api/ = Android BuildConfig.API_BASE_URL (debug + release).
  Database: Neon (DATABASE_URL pooled, DIRECT_URL direct). Locally it listens on :3000
  (emulator: http://10.0.2.2:3000/api/). Dashboard runs on :3001.

- Git: `main` = production (a push deploys the backend on Vercel). Work on `dev`, wait for CI, then merge into `main`.
  Tag releases (`v0.1.0`). See README.md for local setup, releasing an APK and the admin runbook.

## Rules
- One phase at a time
- Production-grade Kotlin
- Coroutines, not callbacks
- Comment accessibility node parsing logic
