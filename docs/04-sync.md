# 04 — Sync Protocol

Status: **Draft** · Date: 2026-12-08 · Roles: Sync Engineer (lead), Backend Architect, Security Engineer, QA
Implements ADR-0002 / ADR-0010.

## 1. Guarantees
1. Every local write is durable before the UI confirms (Room transaction includes outbox row).
2. Every op is applied on the server **at most once** (idempotent `op_id`) and **at least once** (retry until ack).
3. Every device converges to the same state for the same set of ops, regardless of order (field-level LWW by HLC; set semantics for child rows).
4. Pull never skips a row (per-user serialized sequence).
5. App kill at any instruction leaves DB + cursor consistent.

## 2. Hybrid Logical Clock (HLC)
- Value = (`wallMillis`, `counter`, `deviceId`) encoded as sortable string `0001733650000000-00003-<deviceId8>`.
- Local event: `hlc = max(now, last.wall)`, counter bumps on tie. Receive (pull): merge with remote max → protects against device clock skew.
- Server clamps: incoming HLC wall time > server now + 5 min → reject op (`clock_skew`), client re-stamps after HLC sync.
- `field_clock` JSON stores the HLC per field on each row.

## 3. Server ordering (why no rows are missed)
Problem: a global sequence can commit out of order (seq 101 visible before 100) → a client pulling "since 100" skips 100.
Solution: all writes go through `sync_push()`, which takes `pg_advisory_xact_lock(hashtextextended(user_id::text, 0))` then increments `user_sync_state.last_seq`. Writes for one user are serialized → `server_seq` commits in order per user → `since cursor` is gap-safe. Single-user scale makes the lock free.

## 4. Push
```mermaid
sequenceDiagram
  participant UI
  participant Repo as Repository
  participant DB as Room
  participant W as SyncWorker
  participant SB as sync_push()
  UI->>Repo: edit title
  Repo->>DB: txn { update task (field_clock.title=hlc), insert outbox op }
  Repo->>W: enqueueUnique(expedited, debounce 2 s)
  W->>DB: read ≤ 200 oldest ops
  W->>SB: ops[] (op_id, entity, id, fields+hlc, deleted?)
  SB->>SB: lock user, skip applied op_ids, per-field LWW merge, bump seq, record op_id
  SB-->>W: results[] (op_id, status, server_seq)
  W->>DB: txn { delete acked ops, mark rows synced }
```
- Batch ≤ 200 ops; server function processes in one transaction (all or nothing per batch).
- Outbox coalescing: pending (not in-flight) upserts for the same entity merge into one op (field union, max HLC).
- Retry: WorkManager exponential backoff (30 s → 5 h), `NetworkType.CONNECTED`. Permanent errors (validation) → op parked with `last_error`, row `sync_state = conflict`, visible in debug sync screen; never silently dropped.

## 5. Pull
```mermaid
sequenceDiagram
  participant W as SyncWorker
  participant SB as sync_pull(since, limit)
  participant DB as Room
  W->>SB: since = cursor, limit 500
  SB-->>W: rows (all tables) where server_seq > since order by server_seq
  W->>DB: txn { merge rows; cursor = max(server_seq) }
  W->>W: repeat while page full
  W->>W: ReminderScheduler.reconcile() if reminder/alarm/task/event rows changed
```
Local merge: for each incoming field, apply only if `incomingHlc > localFieldClock` — so a local pending edit (newer HLC) survives and is pushed after.

## 6. Triggers
| Trigger | Action |
|---|---|
| Local write | expedited one-time push+pull (debounced 2 s) |
| App foreground | pull (+ push if outbox non-empty) |
| Periodic | every 15 min while network (WorkManager minimum) |
| Realtime (foreground only) | subscribe to `user_sync_state` row for this user → on change, pull |
| Sign-in / new device | full pull from cursor 0, paged; then reconcile reminders |

## 7. Conflict rules per entity

| Entity / field | Rule |
|---|---|
| Scalar fields (title, notes, priority, dates, times, location, colour…) | Field-level LWW by HLC |
| `completed_at` | Field LWW; completing on A and editing title on B both survive. Undo = new op with newer HLC |
| `deleted_at` | Delete wins over concurrent edits; edits arriving after a tombstone are stored but row stays deleted unless an explicit **restore** op (newer HLC on `deleted_at = null`) arrives (undo path) |
| Reminders, subtasks, task_tag, note_link | Separate rows → add/remove from two devices merge as sets |
| `sort_order` | LWW on fractional index (worst case: order differs from one device's intent, never data loss) |
| Recurrence edits | "This": `event_override` row keyed `(event_id, original_start)` — two devices editing the same occurrence merge field-wise. "All": LWW on master fields. "This and following": master gets `UNTIL` (LWW) + new series with **deterministic id** `UUIDv5(event_id ‖ original_start)` → two devices splitting at the same point create the *same* row and merge |
| Diary entry | Opaque ciphertext → entry-level `revision`. Push carries `base_revision`; server applies if equal else stores incoming as new row `conflict_of = id`, id = `UUIDv5(id ‖ device ‖ base_revision)`. UI shows "Conflicted copy — keep one or both" |
| settings_synced | Field LWW |
| diary_keyring | Revision-checked like diary; key change on two devices → second fails and must re-unlock with new passphrase |

## 8. Failure & edge handling
| Case | Behaviour |
|---|---|
| Killed mid-push | Ops remain in outbox; server already applied → next push returns `duplicate` for those op_ids → deleted locally |
| Killed mid-pull | Batch txn rolled back; cursor unchanged; re-pull is idempotent (LWW) |
| Backend paused (free tier) / offline | Backoff; status "Last synced 2 days ago · 14 pending"; app fully usable |
| Token expired | supabase-kt refresh; refresh failure → sign-in required banner, outbox kept |
| Clock skew | HLC + server clamp |
| Sign-out | push all → wipe (see `02-flows.md` §3.8) |
| Account deleted elsewhere | pull returns 401/404 user → local wipe after confirmation |

## 9. Observability
`SyncStatus` flow (idle / syncing / error / offline, pending count, last success). Debug-only Sync screen: outbox list, cursor, last errors, "force full resync".

## 10. Tests (core:sync, ≥ 80 % coverage)
| Suite | Cases |
|---|---|
| Unit — HLC | monotonic, tie counter, receive merge, skew clamp |
| Unit — merge | every rule in §7, incl. delete-vs-edit, restore, set merges, split-series determinism |
| Integration — FakeSyncBackend (Kotlin impl of server rules) + 2 in-memory Room DBs | offline create/edit/delete both sides; random op interleavings (property-based, 10k seeds) converge; kill points injected between every step; clock skew ±2 days; tombstone propagation + purge |
| Contract — real Supabase local (CI Docker) | same scenarios against `sync_push/sync_pull`; RLS negative tests |
