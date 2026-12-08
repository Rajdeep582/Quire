# 04 — Data Model (local + cloud)

Status: **Draft** · Date: 2026-12-08 · Roles: Database & Backend Architect (lead), Sync Engineer, Security Engineer

## 1. Conventions

| Item | Rule |
|---|---|
| IDs | UUIDv7 (time-ordered) generated on device; stored as TEXT (Room) / `uuid` (Postgres) |
| Sync columns (every synced table) | `id`, `user_id` (server only), `created_at`, `updated_at`, `deleted_at` (tombstone), `version` (int, local increments), `device_id`, `field_clock` (JSON map field→HLC), `server_seq` (bigint, server-assigned), local-only `sync_state` (`synced` / `pending` / `conflict`) |
| Instants | UTC epoch millis (`Long`) + IANA zone ID where wall-clock meaning matters |
| Floating dates | `LocalDate` as epoch-day `Int`; times of day as minutes `Int` (0–1439) with nullable zone = floating |
| Text | UTF-8; emoji stored as-is |
| Deletes | Soft (tombstone) everywhere; purge tombstones older than 90 days after all devices synced past them |

## 2. Entities

### task
| Column | Type | Notes |
|---|---|---|
| title | TEXT | required |
| notes | TEXT (JSON blocks) | shared block model with notes |
| priority | INT | 1–3, 4 = none |
| due_date | INT? | epoch-day; null = unscheduled |
| due_time | INT? | minutes; null = all-day/date-only |
| due_zone | TEXT? | null = floating (follows device zone) |
| completed_at | LONG? | null = open |
| recurrence | TEXT? | RRULE (RFC 5545) |
| recurrence_anchor | INT? | epoch-day of DTSTART |
| list_id | TEXT? | → task_list |
| sort_order | TEXT | fractional index (LexoRank-style) for manual order |
| delivery_mode | TEXT? | `notification`/`alarm`/null = global default |

**subtask**: `task_id`, `title`, `done`, `sort_order`.
**task_list**: `name`, `color`, `sort_order`. **tag**: `name`, `color`. **task_tag**: `task_id`, `tag_id` (synced row, own id).

### event
| Column | Type | Notes |
|---|---|---|
| title, description, location | TEXT | description = plain text V1 |
| all_day | BOOL | |
| start_utc, end_utc | LONG? | timed events |
| start_date, end_date | INT? | all-day (floating), end exclusive |
| zone | TEXT | IANA, timed events |
| recurrence | TEXT? | RRULE; DTSTART = start |
| color | TEXT | palette key |
| delivery_mode | TEXT? | |

**event_override** (exceptions): `event_id`, `original_start` (LONG utc or epoch-day), `cancelled` BOOL, overridden fields (nullable copies of event fields). Unique (`event_id`, `original_start`).

### reminder (tasks + events, set semantics: one row per reminder)
| Column | Type | Notes |
|---|---|---|
| owner_type | TEXT | `task` / `event` |
| owner_id | TEXT | |
| offset_min | INT? | minutes before (0 = at time); for all-day: offset from 09:00 default |
| absolute_utc | LONG? | custom absolute |
| mode | TEXT? | overrides owner/global |

### alarm
`time_min` (INT), `days_mask` (INT bit 0=Mon), `label`, `sound_uri`, `vibrate`, `snooze_min`, `enabled`, `skip_next_date` (INT?).

### note
`title`, `body` (JSON blocks, versioned schema `v`), `pinned`, `sort_order`. **note_link**: `note_id`, `target_type` (`task`/`event`/`note`), `target_id`.

### diary_entry (encrypted)
| Column | Type | Notes |
|---|---|---|
| entry_date | INT | epoch-day (plaintext metadata for ordering) |
| created_at / updated_at | LONG | plaintext metadata |
| ciphertext | BLOB | AEAD of JSON `{body, title?, font, size, spacing, mood, words}` |
| key_version | INT | which DEK |
| revision | INT | entry-level, server-checked |
| conflict_of | TEXT? | set on conflicted copies |

**diary_keyring** (1 row/user): `wrapped_dek_pass`, `pass_salt`, `kdf_params` (JSON), `wrapped_dek_recovery`, `key_version`, `created_at`. Wrapped blobs only.

### settings_synced (1 row/user, field-LWW)
default reminder offsets, default delivery mode, week start, date/time format, AI toggles, daily-brief time.
Device-local (DataStore, never synced): theme mode, accent, dynamic colour, diary lock timeout, last pull cursor, onboarding done.

### Local-only tables
| Table | Purpose |
|---|---|
| `outbox` | `op_id` (UUIDv7), `entity`, `entity_id`, `kind` (`upsert`/`delete`), `payload` (changed fields JSON), `hlc`, `attempts`, `last_error`, `created_at` |
| `sync_meta` | `cursor` (last server_seq), `last_success_at`, `last_error` |
| `scheduled_alarm` | Reconciliation ledger: `request_code`, `kind`, `owner_id`, `fire_at_utc`, `mode` |
| `*_fts` | FTS4 virtual tables for task/event/note text (diary excluded; diary search decrypts in memory when unlocked) |

## 3. Indexes (Room)
`task(due_date, due_time)`, `task(completed_at)`, `task(list_id)`, `event(start_utc)`, `event(start_date)`, `reminder(owner_id)`, `diary_entry(entry_date)`, `outbox(created_at)`, every table `(deleted_at)`.

## 4. Cloud schema (Supabase Postgres)
- Same tables in `public`, plus `user_id uuid not null references auth.users on delete cascade`, `server_seq bigint not null`.
- `user_sync_state(user_id pk, last_seq bigint)` — per-user monotonic counter (see `04-sync.md` §3).
- `applied_op(op_id uuid pk, user_id, applied_at)` — push idempotency; pruned after 30 days.
- `ai_usage(user_id, day, count)` — AI rate limit.
- Index `(user_id, server_seq)` on every synced table.

### Row Level Security (every table)
```sql
alter table public.task enable row level security;
create policy task_owner on public.task
  for all to authenticated
  using (user_id = (select auth.uid()))
  with check (user_id = (select auth.uid()));
```
- Clients never write tables directly: no insert/update/delete grants or RLS write policies exist for `authenticated` (direct writes fail). Writes only via `sync_push()`, reads via `sync_pull()` (or select under RLS).
- Both RPCs are `security definer` with `search_path = ''` and derive the user **only** from `auth.uid()`; `sync_push` rejects any row owned by another user. (Phase 5 change from the earlier `security invoker` note: invoker functions cannot write when table DML is revoked.)
- pgTAP tests: user B cannot select/push into user A rows; anonymous role sees nothing.

## 5. Migrations
| Side | Strategy |
|---|---|
| Room | `exportSchema = true`, schemas committed under `core/database/schemas`; AutoMigration where possible, hand-written `Migration` otherwise; `MigrationTestHelper` test for every version pair |
| Postgres | Supabase CLI migrations in `backend/supabase/migrations/NNNN_name.sql`; additive-only in minor releases; app tolerates unknown fields (ignore) and missing optional fields (default) for 1 version back |
| Block JSON (notes) | `v` field; upgraders in `core:domain` |
| Diary payload | `v` field inside ciphertext |

## 6. Time handling
- Timed items: store UTC instant + zone → display in the event's zone converted to device zone; travel keeps the meeting at the same instant.
- Floating items (task due dates/times without zone, all-day events): wall-clock follows device zone (a "9:00 gym" task stays at 9:00 after travel).
- Recurrence expands in the item's zone (DST-correct via `java.time.ZonedDateTime`), then converts to instants for scheduling.
- Midnight/zone change: `ReminderScheduler.reconcile()` + Home regroup on `ACTION_TIME_CHANGED` / `ACTION_TIMEZONE_CHANGED` / `ACTION_DATE_CHANGED`.
