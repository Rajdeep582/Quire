# 07 — QA Report

Status: **V1 code-complete; device pass pending on the owner's emulator** · Date: 2026-12-08 · Roles: QA Lead, Android Engineer

## 1. Automated results (all green)
| Suite | Module | Tests | Result |
|---|---|---|---|
| Recurrence (RRULE: interval, BYDAY, monthly 31st skip, last Friday, 2nd Tuesday, leap day, COUNT, UNTIL, DST wall-clock, describe) | core:domain | 12 | ✅ |
| Quick-capture parser (brief examples, ranges, priority/list, weekdays, date forms, plain text, confidence) | core:domain | 7 | ✅ |
| Task grouping (overdue/today/upcoming/later/none/completed, time-aware) | core:domain | 1 | ✅ |
| Event expansion (overrides cancel/move, multi-day all-day, viewer zone) | core:domain | 3 | ✅ |
| Occurrence resolver (offsets, delivery-mode precedence, all-day 09:00, alarms skip-next) | core:domain | 5 | ✅ |
| Diary crypto (Argon2id wrap/unwrap, wrong passphrase, recovery key Base32, AAD binding, KDF params, strength) | core:security | 5 | ✅ |
| Task repository (recurring roll-forward + subtask reset, reminders diff, lists/tags, delete/restore, outbox) | core:data | 6 | ✅ |
| Event repository (series, This, This-and-following, delete This, All shift, multi-day) | core:data | 6 | ✅ |
| Scheduling source (task + event reminders, done drops out, default mode) | core:data | 2 | ✅ |
| Reminder scheduler (idempotent reconcile, reschedule on change, done cancels, snooze kept, cancelAll) | core:notifications | 3 | ✅ |
| Sync convergence (2 devices, offline, 25 random seeds) + HLC | core:sync | 7 | ✅ |
| Ids, relative time | core:common, core:ui | 3 | ✅ |
| Backend SQL (LWW, delete-wins, idempotency, skew, diary conflict copy, isolation, anon denial, pagination, AI quota) | backend | 26 | ✅ |
| Edge Functions type-check (`deno check`) | backend | 2 files | ✅ |
| Build | app | debug + QA (R8, shrinking) | ✅ |

## 2. Manual test plan on the emulator (owner)
Use the **QA build** (release code, R8) for the main pass and the **debug build** if something needs logs.

| # | Flow | Steps | Expected |
|---|---|---|---|
| 1 | First launch | Open app | 3 welcome slides (skip works) → paste Project URL once ("Connect your cloud", app restarts) → sign up / sign in → defaults → notification permission → Home |
| 2 | Quick capture | Home ＋ → "Pay rent every 5th 10am remind 1 day before" | Chips: date (5th), 10:00, Monthly on day 5, 1 day before; Save → task in Tasks with repeat + bell icons |
| 3 | Event capture | ＋ → "Team call Thursday 4-5pm remind 30 min before" | Type switches to Event; appears in Calendar Thursday 16:00–17:00 |
| 4 | Recurring complete | Tick the rent task | Snackbar "Next: …"; due date moves to next month |
| 5 | Swipe | Swipe a task right / left | Right = complete; left = date sheet |
| 6 | Multi-select | Long-press two tasks | Bar: complete / date / list / delete with undo |
| 7 | Task detail | Open a task; set time, reminders (Alarm), repeat, priority, list, tag, subtasks, notes; go back | Everything persists; edits autosave |
| 8 | Notification reminder | Task due in 3 min with "At time" reminder; lock emulator | Heads-up notification with Done / Snooze 15 / Snooze 1 h at the minute |
| 9 | Alarm reminder | Same with delivery Alarm | Full-screen ring over lock screen; Snooze / Dismiss; status-bar alarm icon before it fires |
| 10 | Standalone alarm | Home ⏰ → ＋ → 2 min from now, Mon–Fri, sound pick | Rings; "Skip next" works; next-alarm line updates |
| 11 | Doze | `adb shell dumpsys deviceidle force-idle` then wait for a reminder | Fires on time (both modes) |
| 12 | Reboot | `adb reboot` with a pending alarm | Still rings after boot |
| 13 | Time zone | Change emulator zone | Reminders re-planned; timed events shift, all-day stay |
| 14 | Calendar | Month → tap day; Week (tap empty slot → new event); Day | Grid shows events + timed tasks; overlapping events side by side |
| 15 | Recurring edit | Edit 2nd occurrence of weekly event → "This" / "This and following" / "All" | Matches choice |
| 16 | Notes | New note; type "/" (block menu), Enter (new block), checklist, "@" link a task | Mention opens the task; task shows "Linked notes" |
| 17 | Diary setup | Diary tab → passphrase → recovery key → "I saved it" | Diary home; screenshots blocked (FLAG_SECURE) |
| 18 | Diary unlock | Lock; unlock with passphrase; enable fingerprint/PIN in Diary security (needs emulator screen lock) | Biometric/PIN prompt unlocks |
| 19 | Diary write | Write today, change font/size/spacing, mood; Done | Card shows mood, words; reader swipe left/right between entries |
| 20 | Auto-lock | Set auto-lock 1 min; background app > 1 min | Diary locked on return |
| 21 | Search | Home 🔍 → type a word | Grouped results; diary group only when unlocked |
| 22 | Sync | Sign in on a second emulator | Same data appears; edits merge; diary needs passphrase |
| 23 | Offline | Airplane mode; edit; back online | "Offline" chip; changes sync after reconnect |
| 24 | Export | Settings → Export → JSON / Markdown | File saved via system picker |
| 25 | Reliability | Settings → Reliability check | Each row ✓ or Fix opens the right system screen |
| 26 | Sign out | With pending changes offline | Warning dialog; after sign-out all local data + alarms gone |
| 27 | Delete account | Settings → Delete account | Account + cloud rows deleted; back to sign-in |
| 28 | Share target | Share text from Chrome → Quire | Quick capture opens prefilled |
| 29 | Shortcuts | Long-press launcher icon | New task / New event / Today / Search |
| 30 | Themes | Light / Dark / System, accents | All screens readable |

## 3. Known limitations (accepted for V1)
| Item | Detail |
|---|---|
| Email sign-in only | "Continue with Google" needs a Google Cloud OAuth client; kept in backlog (BL), email works on the free tier with no card |
| Inline text formatting in notes | Blocks (headings, lists, checklist, quote, code, divider, mentions) are supported; bold/italic spans are backlog |
| Task manual drag-reorder | Sort by time or priority; manual order backlog |
| OEM battery killers | Not testable on the emulator; Reliability Check shows OEM guidance |
| Strings | Main screens use resources; newer screens have English literals — extraction to `strings.xml` before adding a second language |
| Calendar import (ICS/Google) | Backlog |

## 4. Defects found and fixed during Phase 6–7
| Defect | Fix |
|---|---|
| Diary conflict copies would not decrypt (AAD used the new row id) | Decrypt falls back to the original id (`conflict_of`) |
| Successive offline diary edits would self-conflict (same base revision twice) | Outbox coalesces pending diary ops into one with the first base revision |
| Ringing could not start foreground on some API levels | `systemExempted` → `mediaPlayback` fallback → heads-up notification |
| AI capture saved without review | AI output is now a preview; a second tap saves |

## 5. Emulator run (2026-12-08, Pixel "Medium Phone", API 37, QA build, live Supabase project)
Driven over adb from the owner's PC (taps, typing, UI dumps, screenshots).

| Flow | Result |
|---|---|
| Welcome → sign up → defaults → notification permission → Home | ✅ |
| Quick capture: "Pay rent every 5th 10am remind 1 day before" → monthly task, 10:00, reminder | ✅ |
| Quick capture: "Team call Thursday 4-5pm remind me 30 min before" → event, auto type Event | ✅ |
| Notification reminder fired on time with Done / Snooze 15 / Snooze 1 h | ✅ |
| Standalone alarm: `setAlarmClock`, full-screen ring over lock screen, alarm stream audio, FGS `systemExempted` | ✅ |
| Snooze → rang again after 10 min; Dismiss stops service | ✅ |
| Notes: title, "/" → checklist, Enter continues list, double Enter exits, "@" mention → task; backlink on task | ✅ |
| Task detail: repeat Daily, priority, subtasks (soft-keyboard Done), linked notes | ✅ |
| Diary: setup (Argon2id ~1 s), recovery key, write with font + mood, reader, lock, wrong passphrase rejected, unlock; screenshots blocked (FLAG_SECURE); auto-lock after 1 min | ✅ |
| Calendar month/week; edit series to weekly; edit "This event" override | ✅ |
| AI capture: low-confidence phrase → Gemini preview chips → saved as event | ✅ |
| Sync: all tables reached Supabase; diary stored only as ciphertext | ✅ |
| Export Markdown via system picker | ✅ |
| Sign out → OS alarms cancelled, local data wiped; sign in → data restored from cloud | ✅ |
| Delete account → auth user + rows removed, back to sign-in | ✅ |

Fixed during the run: settings rows squashed by inline segmented controls; week-view hour labels wrapping; Home date title truncated; priority "P4" shown instead of "None"; status-bar icons invisible on the alarm screen; Enter/Done on fields without an explicit IME action; quick-capture focus race; welcome slides shown again after reopening; AI brief not refreshing when enabled; AI inventing a priority; empty "Location" row on event overrides; mention picker empty until typing; event delete without confirmation.

## 6. Emulator run 2 (2026-12-08 night, owner feedback build)

| Flow | Result |
|---|---|
| Home + → Create (Task): "Pay rent tomorrow 6pm remind 15 min before" → date Tomorrow, 6 PM, 15 min, Both, subtask → saved | ✅ |
| Same task visible in Home "Coming up", Tasks "Next 7 days", Calendar dot + day list | ✅ |
| Calendar + → Create opens on the selected day, Task / Event / Note tabs | ✅ |
| Delivery **Both**: two OS alarms per reminder; at due time full-screen alarm rang and a notification was posted; Dismiss stopped the ringing service | ✅ |
| Sync: task, subtask, reminder reached Supabase with `delivery_mode = both` | ✅ |
| Notes + → Create (Note): body lines as checklist, linked to "Pay rent" → editor opens with checklist + mention | ✅ |
| Diary: 5 characters → Create disabled; "sunny1" (6) accepted → recovery key | ✅ |
| New account on a device that had another account's rows → rows cleared before first sync | ✅ (fixed in this run) |
| Keyboard no longer leaves a blank band above it on Create / editors | ✅ (fixed in this run) |

## 7. Emulator run 3 (2026-12-09, tiles / clock / swipe build)

| Flow | Result |
|---|---|
| Create (Task) shows tiles; quick-date row scrolls, nothing clipped | ✅ |
| Time tile → clock: tap hour, auto-switch to minutes, drag to 30, PM → "1:30 PM" on the tile | ✅ |
| Remind tile → 10 min + Both → "10 min before · Alarm + notification" | ✅ |
| Swipe Home → Tasks; tap Diary from Tasks (far jump); Back on Diary → Home | ✅ |
| Notes tab: screenshot allowed (diary flag only when the diary is visible) | ✅ |
| Tasks detail open, switch tab, Back → Home; Tasks still on the detail; swipe disabled on detail | ✅ |
| Event at 00:03 defaults to 1:00–2:00 AM today | ✅ |
| Note body field 5 lines tall, tiles for Pin / Checklist / Linked to | ✅ |

## 8. Full test pass (2026-12-09) — data durability + quality

Run everything: `bash scripts/test-all.sh` (add `LIVE=1` for the live API suite).

| Suite | What it covers | Result |
|---|---|---|
| Backend SQL (`backend/supabase/tests/*_test.sql`, local Postgres via `run_local.sh`) | sync_push/pull rules, every entity round-trips, paging, tombstones, RLS, write protection, account deletion wipes every table, AI quota | 46 / 46 checks ✅ |
| Live API (`backend/tests/live_api.test.mjs`, deployed Supabase) | sign-up, push all entity types, pull back, idempotent retries, cross-account isolation, signed-out refusal, sign-out → sign-in restore, delete-account | 6 / 6 ✅ |
| Edge Functions type-check (`deno check`) | ai-proxy, delete-account, diary-escrow | ✅ |
| Sync ↔ real SQL (`CloudRestoreIntegrationTest`, Room + adapters + engine against local Postgres) | reinstall restores every data type exactly; edits/deletes after restore flow back; 1 037-row account across pull pages; offline changes upload later; deleted account restores nothing | 5 / 5 ✅ |
| JVM / Robolectric (all modules) | domain rules, repositories, Create screen ViewModel (12), diary open mode (5), sign-out robustness (2), clock picker Compose UI (5), screenshots, crypto, scheduler | 103 / 103 ✅ |
| Android Lint (all modules, errors fail the build) | API-level, Compose, manifest, resources | 0 errors ✅ |
| Emulator E2E (QA build, live backend) | uninstall → reinstall → sign in: tasks, subtasks, reminders (Both), list, note + backlink, diary entry, event, alarm all back; sign-out cancels every alarm; sign-in reschedules them; alarm weekdays; onboarding | ✅ |

**Bugs found by this pass and fixed**

| # | Bug | Fix |
|---|---|---|
| 1 | Sign-out could stop half-way (the screen that started it closes as soon as auth flips): alarms stayed scheduled, and after signing back in reminders were not rescheduled | Sign-out runs to completion on the app scope; local cleanup first, auth last. Regression test `AuthRepositoryTest` |
| 2 | Crash risk on Android 11 (minSdk 30): `canScheduleExactAlarms`, `VibratorManager`, `Duration.toMinutesPart` are API 31+ | Version guards / API-30-safe math |
| 3 | Expedited sync on Android 11 runs as a foreground service whose type was declared only in the app manifest | `core:sync` declares its own `dataSync` service type + permission |
| 4 | Alarm weekday chips shifted when one was selected (check mark widened it) → wrong days tapped | Toggle rows hide the check mark (`showCheck = false`), also in Repeat › Custom |
| 5 | Onboarding offered only Notification / Alarm (no Both) and re-asked for an already granted notification permission; "2 setting(s)" wording | DeliveryPicker; permission step skipped when granted; proper plural |
| 6 | Every + button announced "Quick capture" to TalkBack | Per-screen labels (New task / New event, task or note / New note / New alarm) |
| 7 | Dates read from the system clock in 12 places instead of the injected Clock (untestable, inconsistent near midnight) | `Clock.today()` / `Clock.localNow()` everywhere |
| 8 | Locale read non-observably in composables; non-lambda offsets in animated controls; plural strings; misc lint | `LocalConfiguration` locale, `offset { }`, `<plurals>`, KTX edits |
