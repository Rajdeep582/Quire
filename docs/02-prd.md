# 02 — Product Requirements Document (V1)

Status: **Draft — awaiting owner approval** · Date: 2026-12-07
Roles: Product Architect (lead), UI/UX Architect, Android Architect, Security Engineer, AI Specialist, QA.
Requirement IDs come from `00-understanding.md`. Expansion items marked **[BL-n]** come from `02-backlog.md` (recommended for V1, need approval).

---

## 1. Personas and jobs-to-be-done

| Persona | Context | Core jobs |
|---|---|---|
| **Raj (primary)** — working professional | Office job + training + personal projects; Android flagship; uses phone all day | "Show me what matters today in one glance." "Capture a task in 3 seconds." "Never miss a meeting or a wake-up." "Keep a private journal nobody else can read." |
| **The journaler** | Writes most nights; privacy is non-negotiable | "Write in something that feels like a real notebook." "Know the server can't read it." |
| **The planner** | Calendar-heavy weeks, recurring commitments | "See the week, move things, trust reminders." |

## 2. V1 scope by module

| Module | V1 includes |
|---|---|
| **Home** | Today header + progress, compact week strip (tap date → Calendar at date), unified agenda (overdue / today / upcoming tasks + events by time), next event card, "needs a date" unscheduled card, quick add, daily brief card [BL-5] |
| **Tasks** | CRUD, complete/undo, priority P1–P4, date / date+time / none, auto-groups (Overdue, Today, Upcoming, Unscheduled, Completed), detail screen, rich notes, reminders, repeat [BL-3], lists + tags [BL-4], subtasks [BL-2] |
| **Calendar** | Month / week / day, date select, events CRUD, all-day, start/end with time zone, description/location, RRULE recurrence + this/following/all edits, event reminders, dated tasks shown |
| **Reminders & Alarms** | Presets + custom, multiple per item, notification vs alarm mode (global + per item), standalone Alarms, full-screen alarm ring, notification actions [BL-6], Reliability Check screen, rescheduling on all triggers |
| **Notes** | Notes list (pinned, recent), block editor shared with task notes, links/mentions to tasks and events [BL-9] |
| **Diary** | Passphrase setup + recovery key, biometric unlock, auto-lock, journal page editor, 5 fonts + size/line spacing, emoji, mood emoji [BL-13], word count, chronological browse (day/month/year), edit/delete, encrypted sync with conflict copies |
| **Cross-cutting** | Universal quick capture with NL parsing [BL-1], global search [BL-7], app shortcuts [BL-8], share-to-app [BL-10], settings, onboarding, auth, sync status, data export + account deletion [BL-16] |
| **AI (opt-in)** | NL capture fallback for ambiguous input [BL-1], daily brief wording [BL-5] |

## 3. Navigation (summary — full map in `02-flows.md`)

Bottom bar (5): **Home · Tasks · Calendar · Notes · Diary**.
Home top bar: Search · Alarms · Avatar (→ Account & Settings sheet).
Quick capture: FAB on Home/Tasks/Calendar/Notes + app shortcut + share target. Diary has its own "New entry" (never mixed with capture, for privacy).

## 4. Acceptance criteria

Format: each criterion is testable; test IDs in `02-traceability.md`.

### 4.A Home
| ID | Acceptance criteria |
|---|---|
| A1 | Home shows, without scrolling on a 6.1" phone at default font: date, day progress, next event (or "free" state), first ≥5 agenda items. No tap needed to know overdue count. |
| A2 | Agenda lists today's timed tasks and events merged in time order; all-day/untimed items in an "Anytime" group at top. Order updates instantly after any edit. |
| A3 | Three sections visible: Overdue (count + items, collapsible), Today, Upcoming (next 7 days, grouped by day). Empty section hidden, not shown empty. |
| A4 | Every task row shows priority by colour **and** shape/label (P1–P4); P4 (none) shows no badge. TalkBack reads priority. |
| A5 | Week strip shows 7 days with event/task dots; swipe changes week; tapping a date opens Calendar (day view) at that date with shared-element transition; back returns to Home with scroll kept. |
| A6 | Next event card + upcoming events in agenda; tap opens event detail. |
| A7 | Quick add reachable in one tap; typing a title + Enter creates a task for today (unscheduled if toggled); undo snackbar shown. |
| A8 | "Needs a date" card appears only when unscheduled tasks exist; shows count; tap opens Tasks filtered to Unscheduled. Day progress = completed / (completed + remaining today). |
| A9 | Screenshot tests (dark + light) match spec; no more than 3 card types above the fold. |

### 4.B Tasks
| ID | Acceptance criteria |
|---|---|
| B1 | Create, edit, delete (soft delete + undo 5 s), complete with animation + haptic, undo completion from snackbar and from Completed group. |
| B2 | Priority P1–P4 settable at creation and in detail; sortable. |
| B3 | Task can be: no date; date only (all-day); date + time. Clearing date moves it to Unscheduled. |
| B4 | Task appears automatically in the correct group after any change, including when time passes midnight (group refresh at day change without app restart). |
| B5 | Groups: Overdue (date/time < now, not done), Today, Upcoming, Unscheduled, Completed. |
| B6 | Detail has description + notes (block editor); content persists and syncs. |
| B7 | Per-task: reminders (0..n), repeat (RRULE presets + custom), priority, list, tags, delivery mode override. |
| B8 | Tapping any task row anywhere (Home, Tasks, Calendar, Search, notification "Open") opens its detail screen via deep link. |

### 4.C Calendar
| ID | Acceptance criteria |
|---|---|
| C1 | Month, week, day views; switch via segmented control; swipe between periods; "Today" button; selected date persists across view switches. |
| C2 | Event fields: title, start, end, all-day, time zone, description, location (optional), colour from palette, reminders. End ≥ start validated. |
| C3 | Recurrence: daily/weekly(days)/monthly(date or nth weekday)/yearly + interval + until/count. Editing an occurrence offers This / This and following / All; results correct across DST. |
| C4 | Event reminders behave exactly like task reminders (D1–D6). |
| C5 | Dated tasks appear in all calendar views (distinct style from events); events appear on Home agenda. |
| C6 | From Home: Calendar tab, week strip date tap, next event card. |

### 4.D Reminders, notifications, alarms
| ID | Acceptance criteria |
|---|---|
| D1 | Presets: at time, 5m, 10m, 15m, 30m, 1h, 1d before (+ 9:00 on the day for all-day items). |
| D2 | Custom: relative offset (min/h/d) or absolute date-time. |
| D3 | Up to 5 reminders per item; duplicates rejected. |
| D4 | Global default mode in Settings; per-item override; per-reminder override for mode. |
| D5 | Channels: Task reminders, Event reminders, Alarms, Daily brief, Sync & system. Reminders re-registered after reboot, app update, time/time-zone change, exact-alarm permission grant, sign-in/restore, sync pull. Fire within 60 s of target in Doze (notification mode, exact permitted). |
| D6 | Alarm mode: rings via alarm stream at exact time in Doze, full-screen activity on lock screen (where FSI allowed), heads-up + ongoing sound fallback otherwise; snooze/dismiss work. |
| D7 | Alarms screen: create/edit/delete/toggle; time, repeat days, label, sound, vibration, snooze length; next-alarm countdown. |

### 4.E Diary
| ID | Acceptance criteria |
|---|---|
| E1 | Diary tab opens a lock screen when locked; diary uses its own paper surface + serif typography distinct from rest of app. |
| E2 | Editor: page surface, journal date header, generous margins, no toolbar clutter (formatting/font in a bottom sheet). |
| E3 | Emoji input renders correctly (EmojiCompat) in editor, reader, list previews. |
| E4 | 5 fonts (classic serif, modern serif, clean sans, handwriting script, mono typewriter); default per diary; override per entry; font size and line spacing sliders. |
| E5 | Reader mode: editorial layout, no editing chrome. |
| E6 | Entry shows date + created/edited timestamps; list browsable by day/month/year; newest first. |
| E7 | Edit and delete (confirm + undo). |
| E8 | No images/stickers/attachments in V1. |
| E9 | Content encrypted on device before storage/sync (server DB shows ciphertext only — verified in Phase 9); biometric/PIN unlock; auto-lock on background + configurable timeout; FLAG_SECURE; diary never in notifications, widgets, search, AI cloud. |

### 4.F Notes
| ID | Acceptance criteria |
|---|---|
| F1 | Notes list (pinned + all, sorted by edited); block editor (headings, lists, checklists, quote, divider, code, links); mention a task/event (`@`) creates a tappable link; task/event detail shows "Linked notes". |
| F2 | Task notes use the same editor component and block model. |

### 4.G Navigation
| ID | Acceptance criteria |
|---|---|
| G1 | Same top-bar pattern, back behaviour, transitions on all screens; predictive back supported; state restored after process death. |
| G2 | Home and Diary are bottom-bar destinations. |
| G3 | Calendar ≤ 1 tap from anywhere in bottom bar; Settings/Alarms/Search ≤ 2 taps from Home. |

### 4.H AI
| ID | Acceptance criteria |
|---|---|
| H1 | V1 AI features limited to: NL capture fallback, daily brief wording. Both off by default, enabled in Settings › AI with disclosure. |
| H2 | Each AI feature works without AI (deterministic parser; rule-based brief). AI output always shown as preview before saving. Diary data never sent. |

### 4.I Themes
| ID | Acceptance criteria |
|---|---|
| I1–I3 | Light, Dark, Follow system in Settings; persisted; applied without restart; every screen screenshot-tested in both. Dynamic colour off by default (opt-in). |

### 4.J Controls
| ID | Acceptance criteria |
|---|---|
| J1 | Phase 7 audit: every visible interactive element performs its action; unfinished features hidden behind flags, never disabled placeholders. |

### 4.X Cross-cutting
| ID | Acceptance criteria |
|---|---|
| X4a | All data in cloud: reinstall + sign-in restores tasks, events, reminders, alarms, notes, diary (after diary passphrase), settings; reminders rescheduled. |
| X4b | Offline: every create/edit/delete works offline and syncs later without loss or duplication. |
| X5 | Server stores diary ciphertext only. |

## 5. Account and data

- Sign-in required: Google (Credential Manager) or email + password.
- Settings › Account: sync status, sign out (wipes local data + keys after confirming pending changes are synced), export (JSON + Markdown zip), delete account (server + local).

## 6. Non-goals (V1)

Collaboration/sharing, web/desktop client, two-way Google Calendar sync, attachments/images/stickers, habit tracking, focus timer, semantic search, iOS, tablets with bespoke layouts (adaptive only), localisation beyond English.

## 7. Product name proposals

| Name | Rationale | Note |
|---|---|---|
| **Quire** (recommended) | A quire is a gathered set of pages — one book for tasks, days and thoughts. Short, calm, editorial. | Store/trademark check before final |
| Daybook | Old word for both a diary and a daily ledger — exactly the product. | Generic; harder to own |
| Tessera | A mosaic tile: small pieces forming one whole day. | Less obvious meaning |
| Stillhour | Calm + time; fits the restrained design. | Longer |
| Folio | Pages + portfolio; premium tone. | Crowded name space |

Placeholder codename "Meridian" stays until approval.

## 8. Open items for owner at this gate
1. Approve V1 scope (§2) and recommended backlog items (`02-backlog.md`).
2. Pick a name (§7).
