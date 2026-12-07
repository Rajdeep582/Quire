# 03 — Screen Specifications

Status: **Draft — awaiting owner approval** · Date: 2026-12-08
Components refer to `03-design-system.md` §8. "States" = Empty / Loading / Error / Offline. All screens: both themes, 200% font scale, TalkBack order = visual order, predictive back.

## Global patterns
- **Loading:** local DB is the source of truth, so most screens render instantly; skeletons only on first restore after sign-in.
- **Offline:** never blocks. Small cloud-off chip in top bar of Home + Settings › Account shows "Offline — changes saved on this phone".
- **Sync error:** `ErrorState` inline card (Home + Account), never a modal.
- **Destructive:** delete = undo snackbar 5 s; account deletion / sign-out with unsynced data = dialog.

## 1. Home
| Area | Spec |
|---|---|
| Top bar (large) | Overline greeting ("Good evening, Raj"), serif date title. Actions: Search, Alarms, Account (avatar). Offline chip when offline. |
| Week strip | 7 days centred on today, dots for days with items; swipe = ±1 week; tap = Calendar day view at date (shared element). |
| Summary row | Two cards: **Today progress** ("3 of 7 done", ring) · **Next** (event in N min, or "Free until 18:00"). Tap Next → event detail. |
| Daily brief card | Opt-in; 2–3 lines; dismiss for today. |
| Agenda | Sections: Overdue (collapsible, clay tone) → Today (TimelineItem stream: timed tasks + events by time, untimed "Anytime" first) → Upcoming (next 7 days grouped by day, collapsed after 3 items). |
| Needs a date | Footer card when unscheduled > 0 → Tasks?filter=unscheduled. |
| Capture | QuickCaptureButton bottom-right above nav bar. |
| Empty | "A clear day" EmptyState + Add a task. Loading: 3 skeleton rows. |

## 2. Tasks
- Top bar "Tasks" + filter (list/tag) + sort (time, priority, manual).
- Chips row: All · Today · Upcoming · Unscheduled · Completed (scrollable).
- Sections as A3/B5; drag to reorder within manual sort; swipe right = complete, swipe left = reschedule sheet (not delete — delete lives in detail/menu to avoid accidents).
- Empty per filter: "Nothing overdue — nice." etc. Multi-select via long-press: complete, move list, set date, delete.

## 3. Task detail (shared-element from row)
Order: completion check + title (editable, titleLarge) → property rows (Date & time, Reminders, Repeat, Priority, List, Tags) each a SettingRow opening its sheet → Subtasks (inline add, drag reorder) → Notes (block editor) → Linked notes → footer meta (created/edited, sync state). Overflow: Duplicate, Delete. Autosave; no Save button.

## 4. Calendar
- Top bar: month name (serif) + Today button + segmented Month/Week/Day.
- **Month:** MonthGrid full-width; up to 3 event lines per cell then "+N"; tap date → bottom panel listing that day; double-tap/long-press → new event at date.
- **Week:** 7-column time grid (hour rows 56 dp), all-day lane on top, NowIndicator, horizontal swipe by week; tap empty slot → new event at slot.
- **Day:** single column; tasks with time shown as task chips in timeline; untimed tasks in top "Anytime" lane.
- Swipe between periods; selected date kept across views. Empty day: "No plans" inline, not full-screen.

## 5. Event detail / editor
Detail: title (serif), time range + TZ, repeat summary, location, reminders, description, linked notes, colour. Edit opens editor sheet (full-height): Title, All-day switch, Start, End (end auto +1 h), Time zone (collapsed unless different), Repeat, Reminders, Location, Colour (6 muted swatches), Description. Saving a recurring edit → EditScopeDialog (This / This and following / All).

## 6. Reminders sheet (tasks + events)
Preset chips (multi-select): At time · 5 min · 10 min · 15 min · 30 min · 1 hour · 1 day; "Custom…" row (relative or absolute). Each chosen reminder row shows mode toggle (Notification / Alarm). Max 5; duplicate rejected with REJECT haptic + inline text.

## 7. Alarms
List: big time (display serif), label, repeat days chips (M T W T F S S), switch; next-alarm line on top ("Next alarm in 7 h 12 min"). Editor: time input, repeat days, label, sound picker (system alarm sounds), vibration switch, snooze length (5/10/15). Empty: "No alarms" + Add alarm.

## 8. Alarm ring (full-screen)
Background = background token; huge time (display, 72 sp), label, two large buttons: **Snooze N min** (secondary) and **Dismiss** (slide-to-dismiss track, 56 dp, inverse). Shows over lock screen; turns screen on. Fallback heads-up notification has the same two actions.

## 9. Notes list
Top bar "Notes" (serif) + search. Pinned section, then All (sorted by edited). Row: title (titleSmall), first line preview, edited date, link icon if linked. Grid toggle on medium/expanded widths. Empty: "Start a page".

## 10. Note editor
Paper-less (app background), reading typography. Title (headlineLarge serif, placeholder "Untitled"). Blocks: paragraph, H1–H3, bullet, numbered, checklist, quote, divider, code. "/" opens block menu; "@" opens task/event mention search. Formatting toolbar appears above keyboard only while text is selected. Autosave + "Saved" ghost label.

## 11. Diary
- **Lock screen:** paper background, lock icon, "Your diary is locked", biometric prompt auto-opens; "Use passphrase" link. FLAG_SECURE.
- **Diary home:** large serif "Diary", year/month switch; entries as page cards: date header (weekday overline + serif date), mood emoji, 2-line preview, word count. Sticky "Write today" card if no entry today.
- **Entry editor:** PageSurface full screen; JournalDateHeader; body in chosen font; bottom bar: Font (sheet: 5 fonts with live sample, size slider, line-spacing slider, "Set as default"), Mood (emoji row), Done. No other chrome.
- **Reader:** same page without editing affordances; swipe left/right = previous/next entry (fade-through).
- **Setup flow:** 3 calm steps — Why (privacy in plain words) → Passphrase (strength meter) → Recovery key (show once, copy, "I saved it" checkbox).
- Auto-lock on background/timeout; content never in recents (FLAG_SECURE).

## 12. Search
Single field auto-focused; results grouped Tasks / Events / Notes / Diary (Diary group only if unlocked, local only). Recent searches. Empty: "Search tasks, events and notes".

## 13. Settings
Sections: Appearance (theme segmented, accent, dynamic colour opt-in) · Defaults (reminder, delivery mode, week start, date & time format) · Notifications & Reliability Check · Diary (lock timeout, change passphrase, show recovery key) · AI (feature toggles + disclosure) · Account (sync status, export, sign out, delete account) · About (version, licences).
**Reliability Check:** one row per item (Notifications, Exact alarms, Full-screen alarms, Battery optimisation, OEM auto-start guide) with ✓ / ! status and one-tap fix.

## 14. Onboarding & auth
Welcome (3 slides, skippable, serif headings, no illustrations — typographic only) → Sign in (Continue with Google primary, Email secondary) → Defaults → Permission rationale → Home. Email screens: email, password (show/hide), forgot password. Errors inline under field.

## 15. Quick capture sheet
Single multiline field ("Add a task, event, note…"); type chips (Task · Event · Note · Reminder) auto-selected by parser; live parsed chips (date, time, repeat, reminder, list, priority) each removable; Save (inverse) + keyboard Enter. AI badge only when AI parse was used.
