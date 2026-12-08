# Quire

Premium unified productivity app for Android — tasks, calendar, reminders & alarms, notes and an end-to-end-encrypted diary. Kotlin + Jetpack Compose, offline-first with Supabase sync.

## Status
V1 code-complete — see `docs/PROGRESS.md` and `docs/07-qa-report.md`. Product/tech docs live in `docs/` (PRD, design system, architecture, sync, security, reminders, AI, ADRs, QA, release).

## Try it on the emulator (no build needed)
| APK | What |
|---|---|
| `apk/Quire-1.0.0-qa.apk` | Release code (R8-shrunk), debug-signed — use for the main test pass |
| `apk/Quire-1.0.0-debug.apk` | Debug build with logs |

Drag the APK onto the running emulator (or `adb install -r <apk>`). On first launch the app asks once for your Supabase **Project URL** if the build didn't include it.

## Setup (Windows, Android Studio)
1. `local.properties` (never committed):
   ```
   sdk.dir=C\:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
   SUPABASE_URL=https://<project-ref>.supabase.co
   SUPABASE_ANON_KEY=<publishable key>
   ```
2. Backend: see `backend/README.md` (2 SQL migrations; optional Edge Functions).
3. Open the folder in Android Studio → Gradle sync → run **app** on an emulator (Pixel, API 36, Google Play image).
4. `catalog` = design-system showcase (debug only).

## Commands
| Task | Command |
|---|---|
| Build debug app | `gradlew :app:assembleDebug` |
| Build QA app (release code, debug key) | `gradlew :app:assembleQa` |
| Unit tests (all modules) | `gradlew testDebugUnitTest :core:domain:test :core:common:test` |
| Design-system screenshots (record / verify) | `gradlew :core:designsystem:recordRoborazziDebug` / `verifyRoborazziDebug` |
| Baseline Profile (emulator running) | `gradlew :app:generateReleaseBaselineProfile` |

## Modules
`app` · `core:{model, common, domain, designsystem, ui, navigation, database, datastore, security, network, sync, data, notifications, testing}` · `feature:{auth, home, tasks, calendar, notes, diary, settings, alarms, search, capture}` · `baselineprofile` · `catalog` · `backend/supabase`. Rules in `docs/04-architecture.md` and ADR-0008.
