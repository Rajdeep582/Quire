-- Whole-schema coverage: every synced entity round-trips, account deletion wipes everything,
-- private tables stay private. Same harness as sync_test.sql (local Postgres only).
\set ON_ERROR_STOP 1
\set A '''aaaaaaaa-0000-0000-0000-00000000000a'''
\set B '''bbbbbbbb-0000-0000-0000-00000000000b'''

create function pg_temp.check(ok boolean, msg text) returns void language plpgsql as $$
begin if not coalesce(ok, false) then raise exception 'FAIL: %', msg; end if; raise notice 'ok - %', msg; end $$;
create function pg_temp.as_user(uid text) returns void language sql as $$
  select set_config('request.jwt.claim.sub', uid, false), set_config('role', 'authenticated', false) $$;
create function pg_temp.as_admin() returns void language sql as $$
  select set_config('request.jwt.claim.sub', '', false), set_config('role', 'postgres', false) $$;
create function pg_temp.op(n int, ent text, id text, fields jsonb) returns jsonb language sql as $$
  select jsonb_build_object('op_id', lpad(to_hex(n), 8, '0') || '-0000-4000-8000-000000000000', 'entity', ent, 'id', id,
    'fields', fields, 'clocks', (select coalesce(jsonb_object_agg(k, lpad('1000', 16, '0') || '-00000-devA'), '{}'::jsonb) from jsonb_object_keys(fields) k)) $$;

insert into auth.users values (:A), (:B);
select pg_temp.as_user(:A);

-- One row of every entity, with realistic values (what the app sends).
select pg_temp.check(
  (select bool_and(r->>'status' = 'applied') from jsonb_array_elements(public.sync_push(jsonb_build_array(
    pg_temp.op(1, 'task_list', '10000000-0000-4000-8000-000000000001', '{"name":"Home","color":"sage","sort_order":"a","created_at":1,"updated_at":1}'),
    pg_temp.op(2, 'task', '10000000-0000-4000-8000-000000000002', '{"title":"Pay rent","notes":"by UPI","priority":1,"due_date":20431,"due_time":1080,"due_zone":"Asia/Kolkata","recurrence":"FREQ=MONTHLY;BYMONTHDAY=5","recurrence_anchor":20431,"list_id":"10000000-0000-4000-8000-000000000001","sort_order":"a","delivery_mode":"both","created_at":1,"updated_at":1}'),
    pg_temp.op(3, 'subtask', '10000000-0000-4000-8000-000000000003', '{"task_id":"10000000-0000-4000-8000-000000000002","title":"Transfer","done":true,"sort_order":"a"}'),
    pg_temp.op(4, 'tag', '10000000-0000-4000-8000-000000000004', '{"name":"bills","color":"clay"}'),
    pg_temp.op(5, 'task_tag', '10000000-0000-4000-8000-000000000005', '{"task_id":"10000000-0000-4000-8000-000000000002","tag_id":"10000000-0000-4000-8000-000000000004"}'),
    pg_temp.op(6, 'event', '10000000-0000-4000-8000-000000000006', '{"title":"Team call","description":"agenda","location":"Office","all_day":false,"start_utc":1796900000000,"end_utc":1796903600000,"zone":"Asia/Kolkata","recurrence":"FREQ=WEEKLY","color":"sky","delivery_mode":"alarm"}'),
    pg_temp.op(7, 'event_override', '10000000-0000-4000-8000-000000000007', '{"event_id":"10000000-0000-4000-8000-000000000006","original_start":1797504800000,"cancelled":true}'),
    pg_temp.op(8, 'reminder', '10000000-0000-4000-8000-000000000008', '{"owner_type":"task","owner_id":"10000000-0000-4000-8000-000000000002","offset_min":15,"mode":null}'),
    pg_temp.op(9, 'alarm', '10000000-0000-4000-8000-000000000009', '{"time_min":390,"days_mask":31,"label":"Wake","vibrate":true,"snooze_min":10,"enabled":true}'),
    pg_temp.op(10, 'note', '10000000-0000-4000-8000-00000000000a', '{"title":"Shopping","body":"{\"blocks\":[]}","pinned":true,"sort_order":"a"}'),
    pg_temp.op(11, 'note_link', '10000000-0000-4000-8000-00000000000b', '{"note_id":"10000000-0000-4000-8000-00000000000a","target_type":"task","target_id":"10000000-0000-4000-8000-000000000002"}'),
    pg_temp.op(12, 'settings_synced', '10000000-0000-4000-8000-00000000000c', '{"default_reminder_offsets":"[10]","default_delivery_mode":"both","week_start":1,"ai_capture":true,"brief_time_min":480}')
  ))) r),
  'every field-merged entity accepted');
select pg_temp.check(
  public.sync_push(jsonb_build_array(jsonb_build_object('op_id','0000000d-0000-4000-8000-000000000000','entity','diary_entry',
    'id','10000000-0000-4000-8000-00000000000d','fields','{"entry_date":20431,"ciphertext":"{\"v\":1,\"body\":\"plain\"}","key_version":0,"created_at":1,"updated_at":1}'::jsonb,
    'clocks','{}'::jsonb))) -> 0 ->> 'status' = 'applied',
  'plain diary entry (security off, key_version 0) accepted');

-- Pull = what a reinstalled phone receives.
select pg_temp.check(jsonb_array_length(public.sync_pull(0, 1000)) = 13, 'fresh install pulls all 13 rows');
select pg_temp.check((select count(distinct e->>'entity') from jsonb_array_elements(public.sync_pull(0, 1000)) e) = 13, 'one row per entity type');
select pg_temp.check((select e->'row'->>'delivery_mode' from jsonb_array_elements(public.sync_pull(0)) e where e->>'entity' = 'task') = 'both', 'task delivery_mode "both" survives');
select pg_temp.check((select (e->'row'->>'due_time')::int from jsonb_array_elements(public.sync_pull(0)) e where e->>'entity' = 'task') = 1080, 'task due_time survives');
select pg_temp.check((select (e->'row'->>'done')::boolean from jsonb_array_elements(public.sync_pull(0)) e where e->>'entity' = 'subtask'), 'subtask done survives');
select pg_temp.check((select (e->'row'->>'cancelled')::boolean from jsonb_array_elements(public.sync_pull(0)) e where e->>'entity' = 'event_override'), 'override cancelled survives');
select pg_temp.check((select (e->'row'->>'key_version')::int from jsonb_array_elements(public.sync_pull(0)) e where e->>'entity' = 'diary_entry') = 0, 'diary key_version 0 survives');
select pg_temp.check((select e->'row'->>'ciphertext' from jsonb_array_elements(public.sync_pull(0)) e where e->>'entity' = 'diary_entry') like '%plain%', 'diary text survives');
select pg_temp.check((select count(*) from jsonb_array_elements(public.sync_pull(0)) e where e->'row' ? 'user_id') = 0, 'no row leaks user_id');

-- Paging: a reinstall with a small page size still gets everything, in order, once.
select pg_temp.check(
  jsonb_array_length(public.sync_pull(0, 5)) = 5
  and (select count(*) from jsonb_array_elements(public.sync_pull(0, 5)) a
         join jsonb_array_elements(public.sync_pull(5, 5)) b on a->'row'->>'id' = b->'row'->>'id') = 0,
  'pages do not overlap');

-- Delete = tombstone that still syncs.
select public.sync_push(jsonb_build_array(jsonb_build_object('op_id','0000000e-0000-4000-8000-000000000000','entity','note',
  'id','10000000-0000-4000-8000-00000000000a','fields','{"deleted_at":99}'::jsonb,'clocks',jsonb_build_object('deleted_at', lpad('2000',16,'0') || '-00000-devA'))));
select pg_temp.check((select (e->'row'->>'deleted_at')::bigint from jsonb_array_elements(public.sync_pull(13)) e where e->>'entity' = 'note') = 99, 'note deletion syncs as tombstone');

-- Guards.
select pg_temp.as_user(:B);
select pg_temp.check(jsonb_array_length(public.sync_pull(0)) = 0, 'user B sees nothing of A');
do $$ begin
  perform public.sync_push(jsonb_build_array(jsonb_build_object('op_id','0000000f-0000-4000-8000-000000000000','entity','task',
    'id','10000000-0000-4000-8000-000000000002','fields','{"title":"hijack"}'::jsonb,'clocks',jsonb_build_object('title', lpad('9000',16,'0') || '-00000-devB'))));
  raise exception 'FAIL: B overwrote A''s task';
exception when insufficient_privilege then raise notice 'ok - B cannot overwrite A''s row';
end $$;
do $$ begin
  perform public.sync_push('[{"op_id":"00000010-0000-4000-8000-000000000000","entity":"user_sync_state","id":"10000000-0000-4000-8000-000000000099","fields":{},"clocks":{}}]'::jsonb);
  raise exception 'FAIL: unknown entity accepted';
exception when invalid_parameter_value then raise notice 'ok - unknown entity rejected';
end $$;
do $$ begin perform * from public.diary_escrow; raise exception 'FAIL: diary_escrow readable';
exception when insufficient_privilege then raise notice 'ok - diary_escrow not readable by app users'; end $$;
do $$ begin insert into public.task(id, user_id) values (gen_random_uuid(), auth.uid()); raise exception 'FAIL: direct insert allowed';
exception when insufficient_privilege then raise notice 'ok - tables are write-protected (sync_push only)'; end $$;
select set_config('request.jwt.claim.sub', '', false);
do $$ begin perform public.sync_pull(0); raise exception 'FAIL: pull without user';
exception when invalid_authorization_specification then raise notice 'ok - pull requires a signed-in user'; end $$;

-- Delete account (delete-account Edge Function deletes the auth user) → nothing left behind.
select pg_temp.as_admin();
insert into public.diary_escrow(user_id, escrow_key, wrapped_dek) values (:A, 'k', 'w');
delete from auth.users where id = :A;
select pg_temp.check(
  (select sum(n) from (
     select count(*) n from public.task union all select count(*) from public.subtask union all select count(*) from public.task_list
     union all select count(*) from public.tag union all select count(*) from public.task_tag union all select count(*) from public.event
     union all select count(*) from public.event_override union all select count(*) from public.reminder union all select count(*) from public.alarm
     union all select count(*) from public.note union all select count(*) from public.note_link union all select count(*) from public.diary_entry
     union all select count(*) from public.diary_keyring union all select count(*) from public.settings_synced
     union all select count(*) from public.applied_op union all select count(*) from public.user_sync_state union all select count(*) from public.diary_escrow) s) = 0,
  'deleting the account removes every row');
