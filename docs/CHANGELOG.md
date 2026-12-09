# CHANGELOG

## [Unreleased]
### Navigation (owner feedback, 2026-12-09 evening)
- Fixed: Android Back (button or gesture) did nothing on bottom sheets (time/clock, date, priority, list, reminders, repeat, settings sheets) and dialogs; only dragging the handle closed them. Back now closes the sheet first, then leaves the screen.
- Fixed: "Notification" broke across two lines in the Notification / Alarm / Both control; segmented labels stay on one line and shrink slightly if needed.
- Clock picker: the hand now follows the finger directly while dragging (no spring lag) and settles onto the value with a quicker spring.
- Fixed: the + button sat under the bottom bar on Home, Tasks, Calendar and Notes (tab main screens lost their bar space; root check now uses the entry's real content key).
- Account & Settings button in the same top-bar spot on every tab (Home, Tasks, Calendar, Notes, Diary) via shared `AccountButton` (core:ui).
- Leaving a tab resets it to its main screen, so returning to Home (or any tab) never shows a stale Settings or detail screen.
- Bottom bar shows only on a tab's main screen; Settings, details, editors and Search are full-screen; Back returns to the tab's main screen, Back on another tab's main screen goes Home, Back on Home exits.
- Home links (week-strip day, filters) open the target tab's main view with the bar, replacing its root instead of stacking; repeated taps no longer push duplicate screens.
- New fade-through motion (`Motion.kt`): outgoing fades in 90 ms, incoming fades + settles from 96 % over 210 ms with Material emphasized easing; no overlap blur. Tab change slides in 320 ms; predictive back uses a gentle crossfade.
- Neighbour tabs pre-built for jitter-free swipes; bar inset handled per screen (no layout jump when the bar hides).
- Settings: Diary section hidden while diary security is off (code kept, commented out); reliability subtitle uses proper singular/plural.
### Tests & quality (2026-12-09 afternoon)
- New suites: backend `coverage_test.sql` + `run_local.sh`; live API `backend/tests/live_api.test.mjs`; `CloudRestoreIntegrationTest` (app sync stack against the real SQL on Postgres); `CreateViewModelTest`, `DiaryRepositoryTest`, `AuthRepositoryTest`, `ClockPickerTest`; `scripts/test-all.sh`. Lint errors now fail the build.
- `TestRepos` moved to `core:testing` (shared by data and feature tests).
### Fixed
- Sign-out finishes even if its screen closes (alarms cancelled, data wiped, reminders rescheduled after sign-in).
- Android 11 (API 30) crash risks: exact-alarm check, vibrator, duration math; sync foreground-service type declared by `core:sync`.
- Alarm weekday chips no longer shift; onboarding offers Both and skips an already granted permission; + buttons have proper TalkBack labels; injected Clock used for "today" everywhere.
### Changed (owner decision, 2026-12-09 12:21)
- Diary security switched off: tapping Diary opens the journal directly. No passphrase, lock, fingerprint, recovery, screenshot block or encryption; entries saved as plain JSON (`key_version = 0`). All security code kept, commented out, for later.
### Changed (owner decision A, 2026-12-09)
- Diary "Forgot passphrase?": confirm the Quire account password → diary opens → choose a new passphrase; entries stay. Backed by Edge Function `diary-escrow` + table `diary_escrow` (migration `20261209000003`).
- Fingerprint unlock offered right after diary setup.
- Recovery-key screens hidden (code kept, commented out).
### Changed (owner feedback, 2026-12-09)
- Create screen options are now a gallery of tappable tiles (icon, name, current value) instead of a list; each tile opens its own sheet. Task: Date, Time, Remind me, Repeat · Priority, List, Subtasks, Notes. Event: Starts, Ends, All day, Repeat, Remind me, Location · Colour, Description. Note: body, Pin, Checklist, Linked to.
- New clock time picker everywhere a time is chosen (task, event, alarm, daily brief): large digits, AM / PM, draggable hand with snap + haptic ticks, hour → minute auto-advance, animated hand swing, minute ticks.
- Depth: buttons, chips, segmented thumb, the + button and tiles sit on a soft shadow and sink slightly when pressed.
- Swipe left/right between Home, Tasks, Calendar, Notes and Diary (quick slide; far jumps skip the pages between). The bottom-bar indicator pops in place on the current tab instead of travelling. Swiping is off inside detail screens; Calendar's own month swipe still works in its body.
### Fixed
- Quick date chips and priority chips could squeeze the last chip blank on narrow phones (now a scrolling row / wrapping rows); same for alarm weekdays, accent colours and onboarding reminder chips.
- A late-night event defaulted to "Today 12:00 AM" (past); it now rolls to the next day.
- Off-screen tabs pre-built for swiping could set the diary's screenshot block or catch Back; only the visible tab does now.
### Changed (owner feedback, 2026-12-08 evening)
- One **Create** screen for every + button (Home, Tasks, Calendar, Notes, shortcuts, share): Task / Event / Note tabs, each with its full options.
  - Task: date (Today / Tomorrow / No date / picker), time, repeat, reminder offsets, delivery **Notification / Alarm / Both**, priority, list (pick or create), subtasks, notes.
  - Event: all-day, start/end date + time, repeat, reminders + delivery, location, colour, description.
  - Note: body, pin, start as checklist, link tasks/events (mention + backlink).
  - Typed text ("tomorrow 6pm remind 15 min before") fills the options; where + was tapped (Home = today, a calendar day/slot) is the default.
- New delivery mode **Both**: rings as an alarm and leaves a notification (two scheduled fires per reminder).
- Home lists only overdue, today, tomorrow and the day after ("Coming up"), plus an "All tasks" link to the Tasks tab.
- Tasks tab gets a + button; Calendar + and week-slot taps open Create (any type) on that day/time.
- Diary passphrase: any 6–25 characters, no strength rules.
- Back / predictive-back is a cross-fade (no shrinking card).
### Fixed
- Rows of a previous account could survive on the device and show after signing up with a new account; the local database is now bound to one account and cleared when a different one signs in.
- Screens with text fields left a blank band above the keyboard (bottom bar height counted twice).
### Added
- 2026-12-07: Phase 0 — `docs/00-understanding.md`, `docs/PROGRESS.md`, `docs/CHANGELOG.md`, `docs/adr/`.
- 2026-12-07: Phase 1 — `docs/01-research.md`, draft ADRs 0001 backend, 0002 sync, 0003 encryption, 0004 editor, 0005 navigation, 0006 AI provider.
- 2026-12-07: Phase 1 approved. ADR-0001 (Supabase) and ADR-0005 (Navigation 3) accepted; ADR-0007 SDK levels (min 30 / target 37) added. Sign-in required (cloud copy of all data).
- 2026-12-07: Phase 2 — PRD, expansion backlog, traceability matrix, IA + flows (Mermaid), name proposals.
- 2026-12-08: Phase 2 approved; product name **Quire**; package `com.rajdeepbiswas.quire`.
- 2026-12-08: Phase 3 — design system spec, screen specs, Gradle project scaffold (Kotlin DSL, version catalog, `build-logic` convention plugins), `core:designsystem`, `catalog` app, Roborazzi dark/light screenshots.
  - Versions (`gradle/libs.versions.toml`): AGP 9.5.3, Kotlin 2.4.21, Gradle 9.9.3, Compose BOM 2026.12.00, core-ktx 1.19.1, activity-compose 1.13.0, lifecycle 2.11.1, Robolectric 4.18.1, Roborazzi 1.81.0, JUnit 4.13.2.
  - compileSdk 37 minor 2 (Compose 1.13 requires ≥ 37.1), targetSdk 37, minSdk 30.
  - Bundled OFL fonts: Inter, Newsreader, EB Garamond, Caveat, Courier Prime (subset). Icons: Lucide (ISC), converted by `scripts/lucide2vd.py`.
- 2026-12-08: Phase 3 approved (accent Ink). Phase 4 architecture docs + ADRs 0008–0010; ADRs 0002/0003/0004/0006 accepted.
- 2026-12-08: Phase 4 approved. Device tests on emulator (no physical phone).
- 2026-12-08: Phase 5 foundation — modules, DI, Room 3, DataStore, Nav3 shell, Supabase auth, sync engine + tests, backend schema/RLS/RPCs + SQL tests, channels, CI, Baseline Profile module.
  - Added to `libs.versions.toml`: KSP 2.3.15, Hilt 2.61, androidx.hilt 1.4.0, Room 3.0.3 (`androidx.room3`), sqlite 2.7.1 (bundled + framework for tests), Navigation 3 1.2.2, lifecycle-viewmodel-navigation3 2.11.1, DataStore 1.3.0, WorkManager 2.12.0, profileinstaller 1.4.1, benchmark 1.5.0, biometric 1.4.0, coroutines 1.11.0, serialization 1.13.0, collections-immutable 0.5.2, supabase-kt BOM 3.9.0 (auth, postgrest), Ktor OkHttp 3.6.2, Tink 1.24.0, Turbine 1.2.1, javax.inject 1, androidx.test.ext:junit 1.3.0.
- 2026-12-08: Phase 6 (6.1–6.8) — tasks, home, calendar, reminders & alarms, notes, diary, AI, search/capture/settings/onboarding. Commit `062ea6d` and follow-ups.
  - Added to `libs.versions.toml`: Bouncy Castle `bcprov-jdk18on` 1.87 (Argon2id, HKDF); `functions-kt` from supabase BOM 3.9.0.
  - New modules: `core:domain` (JVM), `feature:alarms`, `feature:search`, `feature:capture`.
  - Backend: `20261208000002_ai_quota.sql`; Edge Functions `ai-proxy` (Gemini, model via `GEMINI_MODEL`, default `gemini-3.5-flash-lite`) and `delete-account`.
  - ADR-0003 amended (JCA AES-GCM, AAD without revision); ADR-0011 alarm delivery.
- 2026-12-08: Phases 7–9 — tests, `07-qa-report.md`, `07-accessibility.md`, `08-performance.md`, `08-security-review.md`, `09-privacy-policy.md`, `09-release-checklist.md`; `qa` build type (release + debug signing) for emulator testing; app version 1.0.0.
