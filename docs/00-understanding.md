# 00 — Understanding (Phase 0)

Project: **Meridian** (working codename) · Owner: Rajdeep Biswas · Platform: Android, Kotlin only
Status: **Awaiting owner approval** · Date: 2026-12-07

---

## 1. Vision and pillars (restated)

**One app replaces five.** Tasks, calendar/events, reminders, alarms, notes and a private diary live in one calm, premium Android app. Items know about each other, share one timeline and one capture flow. Visual restraint of Notion + scheduling reliability of Google Calendar, with its own identity (no copied layouts, icons, names).

**Not:** a plain to-do app, a clone, an AI gimmick, or a media scrapbook.

| # | Pillar | Practical test for every decision |
|---|---|---|
| P1 | Unified | Does it connect to the shared timeline / capture / linking? |
| P2 | Calm, premium | Fewer elements, better type, purposeful motion? Both themes first-class? |
| P3 | Reliable | Missed reminder/alarm = critical defect. Any path to data loss = critical defect. |
| P4 | Private | Diary is zero-knowledge to the server. Locked, hidden, unscreenshotable. |
| P5 | Quietly intelligent | Smart defaults first; AI only with a real problem, preview, fallback, off-switch. |
| P6 | Extensible | New module = new `feature:*` + entities, no edits to unrelated features. |

---

## 2. Section 3 requirement checklist

IDs carry into PRD + traceability matrix (Phase 2).

### 3.A Home dashboard
| ID | Requirement |
|---|---|
| A1 | User understands the day without navigating elsewhere |
| A2 | Prominent to-do list, auto-organised by date and time |
| A3 | Overdue, Today, Upcoming clearly visible |
| A4 | Priority indicators on tasks |
| A5 | Compact calendar/date section; tapping a date opens full calendar at that date |
| A6 | Upcoming events visible |
| A7 | Quick task creation |
| A8 | Extra context: day progress, next event, unscheduled tasks needing attention |
| A9 | Clean, compact, informative |

### 3.B Tasks
| ID | Requirement |
|---|---|
| B1 | Create, edit, delete; complete + undo completion |
| B2 | Priorities |
| B3 | Date and time optional (date only, date+time, or none) |
| B4 | Automatic organisation by scheduling info |
| B5 | Overdue / Scheduled / Unscheduled groups |
| B6 | Description + notes per task |
| B7 | Task settings: reminders, repeat, priority, list/tag |
| B8 | Every task opens its own detail screen |

### 3.C Calendar and events
| ID | Requirement |
|---|---|
| C1 | Month, week, day views; date selection |
| C2 | Events with start/end, description, details |
| C3 | Recurring events; edit this / this and following / all |
| C4 | Event-specific reminders |
| C5 | Dated tasks appear on calendar; events appear on Home |
| C6 | Easy reach from Home |

### 3.D Reminders, notifications, alarms
| ID | Requirement |
|---|---|
| D1 | Presets: at time, 5m, 10m, 15m, 30m, 1h, 1d before |
| D2 | Custom reminder times |
| D3 | Multiple reminders per item |
| D4 | Notification vs alarm mode, global default + per item |
| D5 | Correct channels, exact scheduling, runtime permissions, Doze, OEM restrictions, reboot, TZ change, app update |
| D6 | Alarm-grade delivery rings in Doze, full-screen alarm where platform allows |
| D7 | Standalone Alarms: time, repeat days, label, sound, vibration, snooze, dismiss |

### 3.E Diary
| ID | Requirement |
|---|---|
| E1 | Separate, private experience that feels like a real journal |
| E2 | Page-like writing interface |
| E3 | Emoji support |
| E4 | Multiple selectable fonts + font customisation (size, spacing) |
| E5 | Elegant typography and reading layouts |
| E6 | Entry dates/timestamps; chronological history |
| E7 | Edit and delete entries |
| E8 | V1 scope = text, typography, emoji only (no stickers/media) |
| E9 | Strong privacy: on-device E2EE, app lock, FLAG_SECURE, hidden from notifications/widgets/search |

### 3.F Notes
| ID | Requirement |
|---|---|
| F1 | Notes module: structured, Notion-inspired (not cloned), linkable to tasks/events |
| F2 | Task notes and standalone notes share one editor foundation |

### 3.G Navigation
| ID | Requirement |
|---|---|
| G1 | Clear, consistent navigation system |
| G2 | Home and Diary have dedicated nav entries |
| G3 | Calendar and other features logically reachable |

### 3.H AI
| ID | Requirement |
|---|---|
| H1 | AI only where it genuinely improves productivity |
| H2 | Each AI feature: stated problem, measurable benefit, non-AI fallback, on/off |

### 3.I Themes
| ID | Requirement |
|---|---|
| I1 | Premium dark theme |
| I2 | Properly designed light theme (not inverted) |
| I3 | Settings: Light / Dark / Follow system |

### 3.J Controls
| ID | Requirement |
|---|---|
| J1 | No dead/decorative controls; unfinished features hidden, not disabled |

### Hard constraints (cross-cutting, also traced)
| ID | Constraint |
|---|---|
| X1 | Kotlin only; Gradle Kotlin DSL; native Android |
| X2 | Stable libraries only; versions verified against official sources |
| X3 | Every cloud service free tier **without credit card** |
| X4 | Offline-first: local DB is UI source of truth; no data loss |
| X5 | Diary zero-knowledge to server |
| X6 | No API keys/secrets in APK or repo |
| X7 | Git author `Rajdeep Biswas <brajdeep029@gmail.com>`; local commits only, never push unless asked |
| X8 | Phase gates: no feature code before Phases 0–4 approved |

---

## 3. Owner input received at intake

| Item | Note |
|---|---|
| Owner has **MongoDB Atlas M0 (free tier)** | Added to backend ADR as a first-class candidate. Pre-research flags (to verify in Phase 1 against official MongoDB sources): Atlas Device Sync, App Services (Functions/Triggers/Auth) and Data API were announced deprecated in Sept 2024 with end-of-life around Sept 2025. If confirmed, Atlas = database only; auth, sync endpoints, RLS-equivalent isolation and AI proxy must live in a self-hosted backend (e.g. Ktor) on a free, no-card host. That host's sleep/cold-start behaviour then directly affects sync UX (not reminder reliability — reminders are local). |

Implication: Atlas is viable but costs more custom backend code (auth, per-user isolation, token rotation) than Supabase, which ships Auth + RLS + Edge Functions. Phase 1 ADR will compare both on equal terms; no decision taken now.

---

## 4. Assumptions (proceed unless corrected)

| # | Assumption |
|---|---|
| AS1 | Single-user product. No sharing/collaboration in V1. |
| AS2 | Phone-first. Tablets/foldables must not break (adaptive layouts) but get no bespoke layouts in V1. |
| AS3 | English UI in V1; all strings externalised for later localisation. |
| AS4 | Diary passphrase is separate from account password. |
| AS5 | Reminders/alarms are scheduled entirely on-device; backend downtime never affects firing. |
| AS6 | No web/desktop client in V1. Backend serves Android only. |
| AS7 | Device-calendar import, widgets, shortcuts, etc. are backlog items, not V1, until approved at Phase 2. |
| AS8 | Default week start Monday; 12h/24h follows system setting. |
| AS9 | AI provider candidate: Gemini API free tier via backend proxy; on-device (Gemini Nano) where supported. Diary text never sent to cloud by default. |
| AS10 | Open-source licences only (OFL fonts, Apache/MIT libs). |
| AS11 | Docs live in `docs/`; ADRs in `docs/adr/NNNN-title.md`. |

---

## 5. Risks (ranked by impact)

| # | Risk | Type | Impact | Likelihood | Mitigation direction |
|---|---|---|---|---|---|
| R1 | Custom offline-first sync loses or duplicates data (multi-device, kill mid-sync, clock skew) | Tech | Critical | Medium | Outbox + idempotent ops, server-ordered revisions/HLC, per-field conflict ADR, dedicated sync torture suite |
| R2 | Free no-card backend limits: Atlas lacks managed sync/auth (if deprecations confirmed) → self-host on free host that sleeps; Supabase free pauses idle projects; free host terms change | Tech/Policy | High | High | Phase 1 verification; sync tolerant of cold start; keep-alive strategy within ToS; backend abstraction for migration |
| R3 | Alarm/reminder misses: OEM battery killers, exact-alarm permission, `USE_FULL_SCREEN_INTENT` restricted on Android 14+, FGS type rules | Tech/Policy | High | Medium | `setAlarmClock()` for alarm-grade; reconciling `ReminderScheduler`; Reliability Check screen; real-device matrix |
| R4 | Play policy eligibility (`USE_EXACT_ALARM`, full-screen intent) if published | Policy | High | Medium | Depends on Q2; design for permission-denied fallback regardless |
| R5 | Diary key loss = permanent data loss; complex key UX | Product/Sec | High | Medium | Recovery key at setup, clear warnings, passphrase change/rotation flows, tested lifecycle |
| R6 | Recurrence correctness (RRULE, exceptions, this/following/all, DST, multi-device) | Tech | High | High | RRULE library eval, exhaustive unit tests, rolling-window scheduling |
| R7 | Compose rich-text editor immaturity (notes + task notes + diary) | Tech | Medium | High | Phase 1 spike; custom block model fallback |
| R8 | Scope size vs. single-owner review bandwidth | Product | Medium | High | Strict MVP cut at Phase 2; vertical slices with gates |
| R9 | Gemini free tier: quota/terms change; free-tier data may be used by provider (verify) | Policy/Privacy | Medium | Medium | Provider abstraction; AI optional; non-diary data only; on-device first for sensitive |
| R10 | Dev machine (16 GB, AMD iGPU): slow multi-module Gradle builds, weak emulator | Tech | Medium | High | Config/build cache, tuned daemon heaps, physical-device testing, WHPX emulator doc |
| R11 | Free CI minutes (private repo) | Tech | Low | Medium | Lean CI, cache, run screenshot tests selectively |
| R12 | Product name/trademark collision | Product | Low | Medium | Phase 2 name check |

---

## 6. Clarifying questions (prioritised)

**Blocking for Phase 1** marked ★.

| # | Question | Why it matters |
|---|---|---|
| Q1 ★ | Backend: prefer **Atlas M0** (familiar, needs self-hosted Ktor API on a free host for auth/sync/AI proxy) or accept **Supabase** if the ADR shows it is the better fit? Or "best fit wins"? | Sets backend ADR weighting |
| Q2 ★ | Release intent: personal use only, or publish on Google Play? | Exact-alarm + full-screen-intent policy, Data Safety, privacy policy, account deletion |
| Q3 ★ | Physical test device(s): model, OEM, Android version? | minSdk, alarm/OEM matrix, on-device AI eligibility |
| Q4 | Must the app work **without an account** (local-only mode), or is sign-in required? | Onboarding, sync, auth design |
| Q5 | Sign-in methods: email/password, Google sign-in, or both? | Auth ADR |
| Q6 | Will you use it on **more than one device** in V1? | Sync priority and test depth |
| Q7 | minSdk floor: OK with API 29+? Or prefer 31+ (cleaner exact-alarm/notification APIs)? | Device reach vs. complexity |
| Q8 | Diary: accept that losing **both** passphrase and recovery key = diary unrecoverable? | Zero-knowledge design |
| Q9 | Local DB encryption: full-DB (SQLCipher, some perf cost) or diary field-level only + Android file-based encryption? | Security ADR |
| Q10 | Cloud AI for **non-diary** data acceptable (Gemini free tier via backend)? Or on-device only? | AI scope and privacy |
| Q11 | Need read-only **Google Calendar import** in V1, or later? | Scope |
| Q12 | Accent colour direction: muted ink-blue, sage, warm stone, or no preference? | Design system |
| Q13 | Any naming direction or words to avoid? | Phase 2 names |
| Q14 | Git: init repo in `To-Do` now? Note: this connected folder currently blocks file deletion, which breaks git (lock files). Needs one-time delete permission for this folder. | Rule 10 compliance |
| Q15 | Locale defaults: date format (DD/MM/YYYY?), week start Monday? | Calendar/i18n |

---

## 7. Next step

On approval + answers to ★ questions → **Phase 1: Research and Feasibility** (`docs/01-research.md`, spikes, draft ADRs).
