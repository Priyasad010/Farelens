# FareLens architecture

## Overview

FareLens is an Android app for PickMe and Uber drivers in Sri Lanka. While a ride request is on screen it reads the fare
and distance, works out the profit per kilometre after the platform's commission, fuel and the unpaid drive to the pickup,
and shows a colour-rated floating card over the ride app. A small backend decides who is on the free or Pro plan, stores
uploaded trips and serves the current Ceypetco fuel prices, and a web dashboard lets the owner manage drivers and payments.

The app never accepts or taps a ride. It only reads what is on screen and shows a number.

`CLAUDE.md` is the development log (phases, what is done, what has not been run on a device). This file is the design.

## Diagram

```mermaid
flowchart LR
  subgraph Phone["Android app (Kotlin, Compose)"]
    RR["RideReaderService<br/>AccessibilityService + RideScreenParser"]
    Bus["RideEventBus<br/>SharedFlow and StateFlow"]
    Ov["OverlayService<br/>floating card"]
    Calc["FareCalculator<br/>pure Kotlin"]
    Alert["RideAlerter<br/>vibration and voice"]
    Sync["TripSyncRepository<br/>Retrofit"]
    Room[("Room database<br/>trip_logs outbox")]
    Pro["ProRepository<br/>caches the plan"]
    Fuel["FuelPriceRefreshWorker<br/>WorkManager, hourly"]
    RR --> Bus
    Bus --> Ov
    Ov -->|"rate each request"| Calc
    Ov --> Alert
    Ov -->|"log each request"| Sync
    Sync -->|"save first"| Room
    Pro -.->|"isPro gates features"| Ov
    Pro -.->|"upload only when Pro"| Sync
  end

  subgraph Server["Backend (Vercel)"]
    API["Express 5 API<br/>Prisma"]
    DB[("PostgreSQL<br/>Neon")]
    API --> DB
  end

  CPC["Ceypetco fuel price API"]
  Dash["Next.js dashboard<br/>admin only"]

  Sync -->|"POST /api/trips"| API
  Pro -->|"/api/auth/token, /api/billing"| API
  Fuel -->|"GET /api/fuel-prices"| API
  API -->|"on request and daily cron"| CPC
  Dash -->|"admin API key, server side"| API
```

## Key decisions

| Decision | Why | Trade-off |
|---|---|---|
| Read ride screens with an AccessibilityService | PickMe and Uber offer no API to drivers | The parser breaks when an app changes its layout. It is calibrated on PickMe Driver only; Uber is not calibrated yet |
| Pure Kotlin domain layer (`FareCalculator`, `HistoryAnalyzer`, `ProStatus`, `RideAlertPolicy`, ...) | The money logic is unit-testable on the JVM without a phone | Extra mapping between domain types and Room/DTO types |
| `RideEventBus` (SharedFlow plus StateFlow) between the reader and the overlay | The two services share one process, so nothing needs serialising, and the reader never waits for the UI | Process-wide singleton state; the overlay must ignore stale replayed rides |
| Room outbox for trip sync | Every ride is saved on the phone first, so there is no data loss offline and uploads can retry later | Needs a unique key (`clientTripId`, platform plus time) so retries and replays never duplicate a trip |
| The server decides who is Pro (`computePlanStatus`); the app only caches the answer until the server-given end date | Changing the phone's clock cannot extend access, and a payment takes effect without a new login | A phone needs the network to learn about a change. Only cloud upload is enforced by the server (`402 pro_required`); the other Pro screens are hidden by the app, so a modified APK could unlock those on-device features |
| Bank transfer with a per-driver reference (`RP-XXXXXX`) and manual activation by the owner | No payment gateway fees or business registration needed to start | One manual step per payment. Mistakes are reversible (void, newest payment only) and every payment is kept in a ledger |
| Backend on Vercel serverless with Neon Postgres | Free while testing; deploys on every push to `main` | Vercel Hobby is non-commercial, so a paid plan or another host is needed before charging. Cold starts, and the Neon free compute suspends when idle |
| Fuel prices from Ceypetco's public feed, refreshed lazily on request plus a daily cron | Serverless has no background scheduler; running costs follow price changes with no release | A change of more than 35% is rejected as a bad read and needs a manual admin entry |
| The dashboard calls the API from the server with an admin key; HTTP Basic Auth in front | The admin key never reaches the browser | One shared admin identity; there are no per-user roles |

## Data flow

1. **Read.** `RideReaderService` receives accessibility events from the PickMe and Uber driver apps, takes a snapshot of the
   visible text, waits for the screen to settle and drops repeats. `RideScreenParser` extracts fare, trip km, pickup km,
   minutes and the vehicle label. A parsed request is published on `RideEventBus`; when the request leaves the screen
   (accepted, declined, expired) the bus is cleared.
2. **Rate.** `OverlayService` combines the request with the vehicle profile (auto-detected from the request or the active
   one, priced with the current fuel prices) and calls `FareCalculator`:
   `profit = fare x (1 - commission) - running cost per km x (pickup km + trip km)`, then divides by the km driven and maps
   it to GREEN, AMBER or RED. Free drivers see the colour; Pro drivers see the exact LKR per km and per hour.
3. **Alert.** For each new request (the same request seen again within 60 s is ignored) `RideAlerter` vibrates. Free gets one
   short buzz; Pro gets a rhythm per rating, optional spoken rating, and a special pattern for a "big ride".
4. **Log.** A second collector in `OverlayService` calls `TripSyncRepository.record`, which stores the rated request in the Room
   `trip_logs` table. The log holds every request the app rated; "taken" is what the driver ticked.
5. **Upload.** When an API key is saved and the plan is Pro, `syncPending` posts each unsynced trip to `POST /api/trips` with its
   `clientTripId`. The server checks the JWT and the plan, then inserts, or returns the existing row if it was already
   uploaded. A network failure leaves the row for the next sync; a server rejection is recorded and not retried.
6. **Plan.** `ProRepository` exchanges the driver's API key for a short-lived JWT (`POST /api/auth/token`) and reads
   `GET /api/billing`. The server computes the status from `trialEndsAt` and `proExpiresAt`; the phone caches it and keeps
   working offline until the server-given end date.
7. **Pay.** The driver sees the bank details and their reference in the app and pays by transfer. The owner checks the bank
   account, then in the dashboard chooses "Give Pro" (`POST /api/admin/drivers/:id/grant-pro`, idempotent per `requestId`).
   That extends `proExpiresAt` and writes a `Payment` row; a mistaken one can be voided.
8. **Fuel prices.** `GET /api/fuel-prices` refreshes from Ceypetco at most every 30 minutes per server instance, and a Vercel
   cron checks daily. New prices are stored as a revision. The phone's hourly `FuelPriceRefreshWorker` fetches them, falling back to
   Ceypetco directly, and every running-cost figure is recomputed from them.

## Testing

| Layer | What | Where it runs |
|---|---|---|
| Android domain and parser | 181 `@Test` cases on the pure Kotlin code: fare maths, parser against real PickMe screen texts, plan status, history, goals, reports, alert rules | `./gradlew :app:testDebugUnitTest`, and in CI |
| Backend logic | 16 Vitest cases for `computePlanStatus`, `extendedExpiry`, trial length and the payment reference code | `npm test` in `backend/`, and in CI |
| Backend API | 35 Supertest cases against the real Express app and a real PostgreSQL: authentication, trip upload and replay, the Free/Pro gate, admin access control, granting and voiding Pro, health | `npm test`, and in CI with a Postgres service container |
| Build checks | Android release build (R8 and lint), backend and dashboard type check, dashboard production build | CI |

The backend tests empty every table before each case, so they refuse to run unless `TEST_DATABASE_URL` is a database on the
same machine whose name contains `test`. They cannot be pointed at Neon by mistake.

Not covered: no instrumented or UI tests on Android, the dashboard has no tests, and the screen parser has only been calibrated
on PickMe screens. Several newer Android screens have been compiled and unit-tested but not yet run on a phone (see
`CLAUDE.md`).
