# Backend (Supabase)

| Path | What |
|---|---|
| `supabase/migrations/` | Schema, RLS, `sync_push` / `sync_pull` RPCs. Apply in order. |
| `supabase/tests/` | Plain-SQL tests (sync merge rules, isolation, idempotency). Run on a throwaway Postgres only. |

**Apply to your project:** Supabase Dashboard → **SQL Editor** → **New query** → paste the migration file → **Run**.

**Run tests locally (any Postgres 15+):**
```
psql -v ON_ERROR_STOP=1 -f supabase/tests/local_stub.sql -f supabase/migrations/20261208000001_init.sql -f supabase/tests/sync_test.sql
```
Never run `tests/` against the real project (they insert into `auth.users`).
