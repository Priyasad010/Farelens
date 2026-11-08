# RideProfitAnalyzer

## Project Goal
Android Native (Kotlin) + Web Dashboard.
Floating overlay app for PickMe/Uber drivers in Sri Lanka.
Reads fare + distance via AccessibilityService, shows profit/km in real-time.

## Tech Stack
- Android: Kotlin, Jetpack Compose, Room DB, AccessibilityService, WindowManager
- Backend: Node.js + Express + PostgreSQL
- Web: Next.js / React

## Current Phase
Phase 1 Complete. Starting Phase 2 (RideReaderService.kt).

## Folder Structure
android/app/src/main/java/com/rideprofitanalyzer/
- accessibility/   ← Phase 2 (current)
- overlay/         ← Phase 4
- data/db/
- domain/
- ui/
- utils/

## Rules
- One phase at a time
- Production-grade Kotlin
- Coroutines, not callbacks
- Comment accessibility node parsing logic
