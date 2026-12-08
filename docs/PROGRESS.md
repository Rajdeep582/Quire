# PROGRESS

| Field | Value |
|---|---|
| Phase | 9 — Release prep (V1 code-complete) |
| Status | Gate: owner runs the manual pass on the emulator (docs/07-qa-report.md §2) |
| Done | Phases 0–5 approved. Phase 6: 6.1 Tasks (detail, subtasks, lists, tags, reminders, repeat, roll-forward, filters, swipe, multi-select) · 6.2 Home dashboard (week strip, summary, rule-based brief, agenda, needs-a-date) · 6.3 Calendar (month/week/day, event editor, RRULE + overrides, This/Following/All) · 6.4 Reminders & alarms (reconcile scheduler, exact + alarm-clock, ringing FGS, full-screen ring, actions, boot/time/zone, direct boot, Reliability Check, standalone alarms) · 6.5 Notes (block editor, "/" menu, "@" mentions, backlinks) · 6.6 Diary (Argon2id passphrase, recovery key, Keystore biometric/PIN unlock, AES-256-GCM, fonts/size/spacing/mood, reader, FLAG_SECURE, auto-lock, encrypted sync with conflict copies) · 6.7 AI (Edge Function proxy, capture fallback preview, brief wording, quota; off by default) · 6.8 Search, quick capture, share target, launcher shortcuts, Settings (defaults, notifications, diary, AI, export, delete account), onboarding. Phases 7–9: tests, QA report, accessibility, performance, security review, privacy policy, release checklist |
| Tests | 74 JVM/Robolectric ✅ (domain 28, data 14, design-system screenshots 14, sync 7, security 5, notifications 3, common/ui 3). Backend SQL 26/26 ✅. Edge Functions `deno check` ✅. Builds: debug ✅, QA (R8) ✅ |
| Deliverables | `apk/Quire-1.0.0-debug.apk`, `apk/Quire-1.0.0-qa.apk` (release code, debug-signed) |
| Deferred (backlog) | Google sign-in, inline note formatting, manual task drag-order, ICS import, strings extraction for localisation, detekt + Spotless (Android Lint runs in release builds) |
| Next | Owner manual pass → fixes → signed release (docs/09-release-checklist.md) |
| Blockers | Owner: SQL migrations, Project URL in `local.properties`, Edge Function deploy (optional for AI / account deletion) |
