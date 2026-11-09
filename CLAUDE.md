# RideProfitAnalyzer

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

## Folder Structure
```
android/app/src/main/java/com/rideprofitanalyzer/
  RideProfitApplication.kt  manual DI container (repository, DataStore, app scope)
  accessibility/            RideReaderService: reads PickMe/Uber screens
  overlay/                  OverlayService + RideOverlayView: floating card
  receiver/                 BootReceiver: restores overlay after reboot
  data/RideEventBus.kt      SharedFlow<RideData>: reader -> overlay
  data/db/                  AppDatabase (v2), VehicleProfileDao, TripLogDao
  data/model/               VehicleType, VehicleProfile, TripLog (Room entities)
  data/prefs/               AppSettingsDataStore (overlay on/off, driver API key)
  data/remote/              ApiConfig (Retrofit), TripApiService, TripSyncRepository, dto/
  data/repository/          VehicleRepository
  domain/                   FareCalculator (pure Kotlin), domain/model/RideData
  ui/main/ ui/settings/     Compose screens + ViewModel
  utils/                    Constants, PermissionUtils
backend/                    Express API (src/), Prisma schema + seed (prisma/)
web-dashboard/              Next.js dashboard (src/app/)
docker-compose.yml          Local PostgreSQL
```

## Build Notes
- Android: AGP 8.7.3 + Gradle 8.9 wrapper. Do NOT accept Android Studio's Gradle 9 upgrade
  (Gradle 9 needs AGP 9, a separate migration). Gradle 8.9 needs JDK 17–22; this machine's
  JDKs are 24 and 25 (Studio's bundled JBR), so command-line builds fail; build in Android Studio.
- Debug applicationId is `com.rideprofitanalyzer.debug`.
- Room schemas are exported to android/app/schemas/; commit them.
- Backend is deployed on Vercel (root dir backend/, auto-deploys on push to main):
  https://rideprofit-api.vercel.app/api/ = Android BuildConfig.API_BASE_URL (debug + release).
  Database: Neon (DATABASE_URL pooled, DIRECT_URL direct). Locally it listens on :3000
  (emulator: http://10.0.2.2:3000/api/). Dashboard runs on :3001.

## Rules
- One phase at a time
- Production-grade Kotlin
- Coroutines, not callbacks
- Comment accessibility node parsing logic
