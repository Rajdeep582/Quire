# ADR-0010: Gap-free server ordering for incremental pull

Status: **Accepted** · Date: 2026-12-08 · Roles: Sync Engineer, Backend Architect

## Context
A global Postgres sequence can commit out of order across concurrent transactions; a client pulling `server_seq > cursor` could skip rows permanently.

## Options
1. Global sequence + snapshot `xmin` watermark (complex, subtle).
2. Logical replication / Realtime as source of truth (not durable for offline clients).
3. **Per-user serialization**: all writes through `sync_push()` holding a per-user advisory transaction lock while incrementing `user_sync_state.last_seq`.

## Decision
Option 3. Single-user workload makes lock contention negligible; ordering is provably gap-free per user.

## Consequences
Every server write must go through `sync_push()` or another function taking the same lock (account deletion, admin fixes). Enforced by revoking direct DML from `authenticated`.

## Implementation note (Phase 5)
`sync_push` / `sync_pull` are `security definer`, pin `search_path`, use only `auth.uid()`, and refuse rows owned by another user. Verified by `backend/supabase/tests/sync_test.sql` (21 checks).
