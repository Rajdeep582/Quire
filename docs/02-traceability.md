# 02 — Requirements Traceability Matrix

Status: **Draft** · Screens/components named per `02-flows.md`; detailed specs come in Phase 3. Test IDs are created in Phase 6 and must turn green before "done".
Test types: U unit · I integration (DB/sync) · UI Compose UI test · SS screenshot (dark+light) · M manual matrix · B benchmark.

| Req | Screens | Key components | Tests |
|---|---|---|---|
| A1 | Home | TopSummary, NextEventCard, AgendaList | UI-A1-glance, SS-Home |
| A2 | Home | AgendaList, TimelineItem | U-A2-agendaMerge, UI-A2-order |
| A3 | Home | SectionHeader (collapsible) | U-A3-grouping, UI-A3-emptyHidden |
| A4 | Home, Tasks, Calendar, Search | TaskRow, PriorityBadge | SS-PriorityBadge, UI-A4-a11y |
| A5 | Home → Calendar day | WeekStrip, shared-element transition | UI-A5-dateOpensCalendar, UI-A5-backRestores |
| A6 | Home | NextEventCard, EventCard | UI-A6-openEvent |
| A7 | Home, Quick capture sheet | QuickCaptureField | UI-A7-quickAdd, UI-A7-undo |
| A8 | Home | ProgressRing, NeedsDateCard | U-A8-progress, UI-A8-filter |
| A9 | Home | — | SS-Home-dark, SS-Home-light |
| B1 | Tasks, Task detail | TaskRow (swipe), CompletionCheck, UndoSnackbar | U-B1-crud, UI-B1-complete-undo, I-B1-softDelete-sync |
| B2 | Task detail | PriorityPicker | U-B2, UI-B2 |
| B3 | Task detail | DateTimePicker (custom) | U-B3-states |
| B4 | Tasks | — | U-B4-regroup, U-B4-midnightRollover |
| B5 | Tasks | SectionHeader | U-B5-groups |
| B6 | Task detail | BlockEditor | I-B6-persist-sync |
| B7 | Task detail | ReminderList, RepeatPicker, ListPicker, TagChips | U-B7-rrule, UI-B7 |
| B8 | Task detail (deep link) | — | UI-B8-deeplink-all-entrypoints |
| C1 | Calendar month/week/day | MonthGrid, WeekTimeline, DayTimeline, SegmentedControl | UI-C1-switch-swipe, B-C1-jank |
| C2 | Event editor/detail | EventForm, TimeZonePicker | U-C2-validation, I-C2-sync |
| C3 | Event editor, Recurrence sheet, Edit-scope dialog | RecurrencePicker, EditScopeDialog | U-C3-rrule-vectors, U-C3-DST, I-C3-multidevice-converge |
| C4 | Event editor | ReminderList | U-C4 (shares D tests) |
| C5 | Calendar, Home | TimelineItem (task vs event style) | UI-C5 |
| C6 | Home | WeekStrip, NextEventCard | UI-C6 |
| D1–D3 | Reminder sheet | ReminderPresetChips, CustomReminderPicker | U-D1-offsets, U-D3-limit |
| D4 | Settings › Notifications, Reminder sheet | DeliveryModeToggle | U-D4-resolution |
| D5 | Settings › Reliability Check | PermissionStatusRow | I-D5-reconcile, M-D5-matrix (Doze, reboot, TZ, DST, update, force-stop) |
| D6 | Alarm ring (full-screen) | AlarmRingScreen, RingingService | M-D6-lockscreen, I-D6-schedule |
| D7 | Alarms list, Alarm editor | AlarmRow, DayOfWeekChips, SoundPicker | U-D7-nextFire, UI-D7 |
| E1–E2 | Diary lock, Diary home, Entry editor | DiaryLockScreen, PageSurface, JournalDateHeader | UI-E1-lock, SS-Diary |
| E3 | Entry editor/reader | — | UI-E3-emoji |
| E4 | Font sheet | FontPicker, SizeSlider, SpacingSlider | U-E4-settingsPersist, SS-E4-fonts |
| E5–E7 | Reader, Diary browse | EntryReader, YearMonthDayBrowser | UI-E6-chrono, UI-E7-delete-undo |
| E8 | — | — | Review checklist |
| E9 | All diary | DiaryCrypto, KeyManager | U-E9-encrypt-roundtrip, I-E9-serverCiphertextOnly, UI-E9-autolock, M-E9-FLAG_SECURE |
| F1 | Notes list, Note editor | BlockEditor, MentionPopup, LinkedNotesSection | U-F1-blockModel-json, UI-F1-mention |
| F2 | Task detail, Note editor | BlockEditor | UI-F2-shared |
| G1–G3 | All | AppNavHost, BottomBar, TopBar | UI-G1-processDeath, UI-G1-predictiveBack, UI-G3-reach |
| H1–H2 | Quick capture, Home brief, Settings › AI | CapturePreview, AiToggle | U-H2-fallback, I-H2-noDiaryEgress |
| I1–I3 | Settings › Appearance | ThemeSegmented | UI-I3-switch, SS-* (all screens both themes) |
| J1 | All | — | M-J1-deadControlAudit |
| X4a | Sign-in, Restore | RestoreProgress | I-X4a-reinstallRestore |
| X4b | All | SyncEngine, Outbox | I-X4b-offline-suite, I-X4b-killMidSync, I-X4b-clockSkew, I-X4b-tombstones |
| X5 | — | DiaryCrypto | I-X5-serverDbInspection |
