# Quire

Premium unified productivity app for Android — tasks, calendar, reminders & alarms, notes and an end-to-end-encrypted diary. Kotlin + Jetpack Compose, offline-first with Supabase sync.

## Status
See `docs/PROGRESS.md`. Product/tech docs live in `docs/` (PRD, design system, architecture, sync, security, reminders, ADRs).

## Setup (Windows, Android Studio)
1. `local.properties` (never committed):
   ```
   sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
   SUPABASE_URL=https://<project-ref>.supabase.co
   SUPABASE_ANON_KEY=<publishable key>
   ```
2. Apply the backend schema: see `backend/README.md`.
3. Open the folder in Android Studio → Gradle sync → run **app** on an emulator (Pixel, API 36, Google Play image).
4. `catalog` = design-system showcase (debug only).

## Commands
| Task | Command |
|---|---|
| Build debug app | `gradlew :app:assembleDebug` |
| Unit tests | `gradlew testDebugUnitTest :core:common:test` |
| Design-system screenshots (record / verify) | `gradlew :core:designsystem:recordRoborazziDebug` / `verifyRoborazziDebug` |
| Baseline Profile (emulator running) | `gradlew :app:generateReleaseBaselineProfile` |

## Modules
`app` · `core:{model, common, designsystem, ui, navigation, database, datastore, security, network, sync, data, notifications, testing}` · `feature:{auth, home, tasks, calendar, notes, diary, settings}` · `baselineprofile` · `catalog` · `backend/supabase`. Rules in `docs/04-architecture.md` and ADR-0008.
