-- AI quota RPC tests. Run after local_stub.sql + migrations (same disposable DB as sync_test.sql).
\set ON_ERROR_STOP 1
create or replace function pg_temp.check(ok boolean, msg text) returns void language plpgsql as $$
begin if not coalesce(ok, false) then raise exception 'FAIL: %', msg; end if; raise notice 'ok - %', msg; end $$;
insert into auth.users(id) values ('cccccccc-0000-0000-0000-000000000003') on conflict do nothing;
select set_config('request.jwt.claim.sub', 'cccccccc-0000-0000-0000-000000000003', false), set_config('role', 'authenticated', false);
select pg_temp.check(public.ai_quota_consume(2), 'first call allowed');
select pg_temp.check(public.ai_quota_consume(2), 'second call allowed');
select pg_temp.check(not public.ai_quota_consume(2), 'third call over the limit');
do $$ begin
  perform 1 from public.ai_usage;
  raise exception 'FAIL: authenticated can read ai_usage';
exception when insufficient_privilege then raise notice 'ok - ai_usage not readable by clients';
end $$;
reset role;
select set_config('request.jwt.claim.sub', '', false);
do $$ begin
  set local role anon;
  perform public.ai_quota_consume(1);
  raise exception 'FAIL: anon could call';
exception when insufficient_privilege then raise notice 'ok - anon denied';
end $$;
