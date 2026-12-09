-- Diary account recovery (owner decision 2026-12-09, ADR-0003 amendment 2).
-- One row per user, readable only by the service role (Edge Function `diary-escrow`).
-- `wrapped_dek` = AES-256-GCM(escrow_key, diary key, aad = user id). Removed with the account.
create table if not exists public.diary_escrow (
  user_id     uuid primary key references auth.users(id) on delete cascade,
  escrow_key  text not null,
  wrapped_dek text,
  updated_at  timestamptz not null default now()
);
alter table public.diary_escrow enable row level security;
-- No policies: app users can never read or write this table directly.
revoke all on public.diary_escrow from anon, authenticated;
