# ADR-0001: Cloud backend

Status: **Accepted** (2026-12-07, owner granted full freedom) · Date: 2026-12-07 · Roles: Backend Architect, Sync Engineer, Security Engineer

## Context
Hard constraint: every service free with **no credit card**. Need auth, server-enforced per-user isolation, sync endpoints, and a secure AI proxy. Owner knows MongoDB Atlas best. Details: `docs/01-research.md` §5.

## Options
A. Supabase (Postgres + Auth + RLS + Edge Functions) + custom sync over Room
B. Supabase + PowerSync
C. Firebase Spark (Auth + Firestore)
D. MongoDB Atlas Free + Ktor API on Render free

## Decision
**A.** Postgres fits relational data (recurrence, reminders, links); RLS isolates users on the server; Auth and Edge Functions remove hand-built security code; no card needed.

Rejected:
- B: PowerSync Room integration is beta (stable-only rule); two services that idle-deactivate.
- C: Cloud Functions need Blaze billing → no secure AI proxy; Firestore offline cache competes with Room as source of truth.
- D: Atlas Device Sync, Data API, HTTPS Endpoints and App Services auth/rules are EOL since 2025-09-30, so auth, isolation, sync and AI proxy are all hand-built on a host that sleeps after 15 min. Highest effort and attack surface. Kept as documented migration target.

## Consequences
- Free project pauses after ~7 days of low activity → app stays fully usable offline; sync resumes after manual "Resume". Sync status screen shows "backend unreachable".
- Owner learns Supabase/Postgres basics (SQL migrations, RLS policies). Mitigation: all schema + policies in versioned SQL files in repo, with tests.
- `SyncBackend` interface in `core:sync` keeps D possible later.
- Open: Supabase ToS check before any keep-alive ping.

## Owner notes (2026-12-07)
- Owner's need: data must live in the cloud so uninstall/reinstall loses nothing. Atlas was mentioned only as the cloud storage he already has, not as a hard requirement.
- Sign-in is **required** (no local-only mode): every write reaches the cloud.
- Owner setup cost: one free Supabase account (GitHub/email login, no card). All schema, RLS policies and Edge Functions are versioned SQL/TS in the repo; setup steps documented in Phase 5.
