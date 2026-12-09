# Backend (Supabase)

| Path | What |
|---|---|
| `supabase/migrations/` | Schema, RLS, `sync_push` / `sync_pull` RPCs, AI quota. Apply in order. |
| `supabase/functions/` | Edge Functions: `ai-proxy` (optional AI), `delete-account` (in-app account deletion), `diary-escrow` (diary account recovery). |
| `supabase/tests/` | Plain-SQL tests (merge rules, isolation, idempotency, AI quota). Throwaway Postgres only. |

**Apply to your project:** Supabase Dashboard → **SQL Editor** → **New query** → paste each migration file in order → **Run**:
1. `20261208000001_init.sql`
2. `20261208000002_ai_quota.sql`

**Edge Functions (optional — needed for AI features and "Delete account"):** Dashboard → **Edge Functions** → **Deploy a new function** → **Via Editor** → name `delete-account` → paste `functions/delete-account/index.ts` → Deploy. Repeat for `ai-proxy` and `diary-escrow` (diary "Forgot passphrase?"; needs migration `20261209000003_diary_escrow.sql` run in the SQL editor first). For AI also add the secret **GEMINI_API_KEY** (Edge Functions → Secrets; free key from aistudio.google.com, no card). Optional secret `GEMINI_MODEL` (default `gemini-3.5-flash-lite`).
With the Supabase CLI instead: `supabase functions deploy ai-proxy delete-account diary-escrow --project-ref <ref>`.

**Run tests locally (any Postgres 15+):**
```
psql -v ON_ERROR_STOP=1 -f supabase/tests/local_stub.sql -f supabase/migrations/20261208000001_init.sql -f supabase/migrations/20261208000002_ai_quota.sql -f supabase/tests/sync_test.sql -f supabase/tests/ai_quota_test.sql
```
Never run `tests/` against the real project (they insert into `auth.users`).

## Tests
- SQL suites on a throwaway local Postgres: `bash backend/supabase/tests/run_local.sh` (`KEEP=1` leaves it running for the app's `CloudRestoreIntegrationTest`).
- Live API checks (creates and deletes temporary accounts): `SUPABASE_URL=… SUPABASE_KEY=<publishable key> node --test backend/tests/live_api.test.mjs`.
- Everything at once: `bash scripts/test-all.sh` (`LIVE=1` to include the live checks).
