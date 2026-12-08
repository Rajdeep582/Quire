-- Sync RPC + RLS tests. Run on a disposable database after local_stub.sql + migrations:
--   psql -v ON_ERROR_STOP=1 -f tests/local_stub.sql -f migrations/*.sql -f tests/sync_test.sql
-- Never run against a real Supabase project (it inserts into auth.users).
\set ON_ERROR_STOP 1
\set A '''aaaaaaaa-0000-0000-0000-000000000001'''
\set B '''bbbbbbbb-0000-0000-0000-000000000002'''
\set T1 '''11111111-0000-0000-0000-000000000001'''

create function pg_temp.check(ok boolean, msg text) returns void language plpgsql as $$
begin if not coalesce(ok, false) then raise exception 'FAIL: %', msg; end if; raise notice 'ok - %', msg; end $$;
create function pg_temp.as_user(uid text) returns void language sql as $$
  select set_config('request.jwt.claim.sub', uid, false), set_config('role', 'authenticated', false) $$;
create function pg_temp.hlc(wall bigint, dev text) returns text language sql as $$
  select lpad(wall::text, 16, '0') || '-00000-' || dev $$;

insert into auth.users values (:A), (:B);

-- 1. create + pull
select pg_temp.as_user(:A);
select pg_temp.check(
  (public.sync_push(jsonb_build_array(jsonb_build_object(
     'op_id','00000000-0000-0000-0000-0000000000a1','entity','task','id',:T1,
     'fields', jsonb_build_object('title','Buy milk','priority',2,'created_at',1,'updated_at',1),
     'clocks', jsonb_build_object('title',pg_temp.hlc(1000,'devA'),'priority',pg_temp.hlc(1000,'devA'))))) -> 0 ->> 'status') = 'applied',
  'create task applied');
select pg_temp.check(jsonb_array_length(public.sync_pull(0)) = 1, 'pull returns created row');
select pg_temp.check((public.sync_pull(0) -> 0 -> 'row' ->> 'title') = 'Buy milk', 'pulled title matches');
select pg_temp.check(not (public.sync_pull(0) -> 0 -> 'row' ? 'user_id'), 'pull hides user_id');

-- 2. idempotency
select pg_temp.check(
  (public.sync_push(jsonb_build_array(jsonb_build_object(
     'op_id','00000000-0000-0000-0000-0000000000a1','entity','task','id',:T1,
     'fields', jsonb_build_object('title','Different'),'clocks', jsonb_build_object('title',pg_temp.hlc(9000,'devA'))))) -> 0 ->> 'status') = 'duplicate',
  'replayed op is duplicate');

-- 3. field LWW: older clock loses, newer wins; 4. different fields merge
select public.sync_push(jsonb_build_array(
  jsonb_build_object('op_id','00000000-0000-0000-0000-0000000000a2','entity','task','id',:T1,
    'fields', jsonb_build_object('title','Old title'),'clocks', jsonb_build_object('title',pg_temp.hlc(500,'devB'))),
  jsonb_build_object('op_id','00000000-0000-0000-0000-0000000000a3','entity','task','id',:T1,
    'fields', jsonb_build_object('priority',1),'clocks', jsonb_build_object('priority',pg_temp.hlc(2000,'devB'))),
  jsonb_build_object('op_id','00000000-0000-0000-0000-0000000000a4','entity','task','id',:T1,
    'fields', jsonb_build_object('title','Buy oat milk'),'clocks', jsonb_build_object('title',pg_temp.hlc(3000,'devA')))));
reset role;
select pg_temp.check((select title from public.task where id = :T1) = 'Buy oat milk', 'newest title wins, older ignored');
select pg_temp.check((select priority from public.task where id = :T1) = 1, 'concurrent field edit merged');
select pg_temp.check((select last_seq from public.user_sync_state where user_id = :A) = 4, 'server_seq gap-free (4 applied ops)');

-- 5. delete wins over a later edit of another field
select pg_temp.as_user(:A);
select public.sync_push(jsonb_build_array(
  jsonb_build_object('op_id','00000000-0000-0000-0000-0000000000a5','entity','task','id',:T1,
    'fields', jsonb_build_object('deleted_at',4000),'clocks', jsonb_build_object('deleted_at',pg_temp.hlc(4000,'devA'))),
  jsonb_build_object('op_id','00000000-0000-0000-0000-0000000000a6','entity','task','id',:T1,
    'fields', jsonb_build_object('title','Edited after delete'),'clocks', jsonb_build_object('title',pg_temp.hlc(5000,'devB')))));
reset role;
select pg_temp.check((select deleted_at from public.task where id = :T1) = 4000, 'tombstone survives later edit');

-- 6. clock skew rejected
select pg_temp.as_user(:A);
select pg_temp.check(
  (public.sync_push(jsonb_build_array(jsonb_build_object(
     'op_id','00000000-0000-0000-0000-0000000000a7','entity','task','id',:T1,
     'fields', jsonb_build_object('title','Future'),
     'clocks', jsonb_build_object('title',pg_temp.hlc((extract(epoch from now())*1000)::bigint + 86400000,'devA'))))) -> 0 ->> 'status') = 'clock_skew',
  'clock skew > 5 min rejected');

-- 7. diary revision conflict → conflicted copy
select public.sync_push(jsonb_build_array(jsonb_build_object(
  'op_id','00000000-0000-0000-0000-0000000000d1','entity','diary_entry','id','dddddddd-0000-0000-0000-000000000001',
  'fields', jsonb_build_object('entry_date',20000,'ciphertext','CT-v1'))));
select public.sync_push(jsonb_build_array(jsonb_build_object(
  'op_id','00000000-0000-0000-0000-0000000000d2','entity','diary_entry','id','dddddddd-0000-0000-0000-000000000001',
  'base_revision',1,'fields', jsonb_build_object('ciphertext','CT-v2-devA'))));
select pg_temp.check(
  (public.sync_push(jsonb_build_array(jsonb_build_object(
    'op_id','00000000-0000-0000-0000-0000000000d3','entity','diary_entry','id','dddddddd-0000-0000-0000-000000000001',
    'base_revision',1,'conflict_id','dddddddd-0000-0000-0000-0000000000c1',
    'fields', jsonb_build_object('entry_date',20000,'ciphertext','CT-v2-devB')))) -> 0 ->> 'status') = 'conflict',
  'stale diary revision reported as conflict');
reset role;
select pg_temp.check((select ciphertext from public.diary_entry where id = 'dddddddd-0000-0000-0000-000000000001') = 'CT-v2-devA', 'original entry keeps first write');
select pg_temp.check((select conflict_of from public.diary_entry where id = 'dddddddd-0000-0000-0000-0000000000c1') = 'dddddddd-0000-0000-0000-000000000001', 'conflicted copy stored');

-- 8. isolation: B sees nothing of A, cannot overwrite A's row, cannot write tables directly
select pg_temp.as_user(:B);
select pg_temp.check(jsonb_array_length(public.sync_pull(0)) = 0, 'user B pull sees none of A');
select pg_temp.check((select count(*) from public.task) = 0, 'RLS hides A rows from B on direct select');
do $$ begin
  perform public.sync_push(jsonb_build_array(jsonb_build_object(
    'op_id','00000000-0000-0000-0000-0000000000b1','entity','task','id','11111111-0000-0000-0000-000000000001',
    'fields', jsonb_build_object('title','pwned'),'clocks', jsonb_build_object('title','0000000000006000-00000-x'))));
  raise exception 'FAIL: B overwrote A';
exception when insufficient_privilege then raise notice 'ok - B cannot push into A row';
end $$;
do $$ begin
  insert into public.task(id, user_id) values (gen_random_uuid(), 'bbbbbbbb-0000-0000-0000-000000000002');
  raise exception 'FAIL: direct insert allowed';
exception when insufficient_privilege then raise notice 'ok - direct table writes denied';
end $$;
do $$ begin
  perform public.sync_push(jsonb_build_array(jsonb_build_object('op_id', gen_random_uuid(), 'entity','pg_authid','id', gen_random_uuid())));
  raise exception 'FAIL: unknown entity accepted';
exception when invalid_parameter_value then raise notice 'ok - unknown entity rejected';
end $$;
reset role;

-- 9. anon cannot call RPCs
select set_config('role', 'anon', false);
do $$ begin
  perform public.sync_pull(0);
  raise exception 'FAIL: anon executed sync_pull';
exception when insufficient_privilege then raise notice 'ok - anon cannot execute sync_pull';
end $$;
reset role;

-- 10. pull pagination is ordered and gap-free
select pg_temp.as_user(:A);
select pg_temp.check(
  (select bool_and((e -> 'row' ->> 'server_seq')::bigint > 2) from jsonb_array_elements(public.sync_pull(2)) e),
  'pull since cursor returns only newer rows');
select pg_temp.check(jsonb_array_length(public.sync_pull(0, 2)) = 2, 'pull respects limit');
reset role;
\echo ALL SYNC TESTS PASSED
