-- AI proxy quota (docs/04-ai.md §4): per-user daily request counter, consumed atomically.
create table public.ai_usage (
  user_id uuid not null references auth.users(id) on delete cascade,
  day     date not null,
  count   int  not null default 0,
  primary key (user_id, day)
);
alter table public.ai_usage enable row level security;
revoke all on public.ai_usage from anon, authenticated;

create or replace function public.ai_quota_consume(daily_limit int default 50)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  uid uuid := auth.uid();
  used int;
begin
  if uid is null then
    raise exception 'not authenticated' using errcode = '28000';
  end if;
  insert into public.ai_usage(user_id, day, count) values (uid, (now() at time zone 'utc')::date, 1)
  on conflict (user_id, day) do update set count = public.ai_usage.count + 1
  returning count into used;
  delete from public.ai_usage where user_id = uid and day < (now() at time zone 'utc')::date - 7;
  return used <= daily_limit;
end;
$$;
revoke all on function public.ai_quota_consume(int) from public, anon;
grant execute on function public.ai_quota_consume(int) to authenticated;
