-- Quire — initial cloud schema (docs/04-data-model.md, docs/04-sync.md, ADR-0010).
-- Apply: Supabase Dashboard → SQL Editor → paste this file → Run. (Or `supabase db push` with the CLI.)
-- Clients never write tables directly: every write goes through public.sync_push(), which serializes
-- per user (gap-free server_seq) and enforces ownership with auth.uid().

-- ───────────────────────── Sync bookkeeping ─────────────────────────
create table public.user_sync_state (
  user_id  uuid primary key references auth.users(id) on delete cascade,
  last_seq bigint not null default 0
);

create table public.applied_op (
  op_id      uuid primary key,
  user_id    uuid not null references auth.users(id) on delete cascade,
  applied_at timestamptz not null default now()
);
create index applied_op_user_idx on public.applied_op(user_id, applied_at);

-- ───────────────────────── Entities ─────────────────────────
-- Common sync columns on every entity table.
create or replace function public._quire_sync_columns() returns text language sql immutable as $$
  select 'id uuid primary key,
          user_id uuid not null references auth.users(id) on delete cascade,
          created_at bigint not null default 0,
          updated_at bigint not null default 0,
          deleted_at bigint,
          version int not null default 1,
          device_id text not null default '''',
          field_clock jsonb not null default ''{}''::jsonb,
          server_seq bigint not null default 0'
$$;

do $$
declare
  defs constant jsonb := jsonb_build_object(
    'task', 'title text not null default '''', notes text, priority smallint not null default 4,
             due_date int, due_time int, due_zone text, completed_at bigint, recurrence text,
             recurrence_anchor int, list_id uuid, sort_order text not null default '''', delivery_mode text',
    'subtask', 'task_id uuid not null, title text not null default '''', done boolean not null default false,
                sort_order text not null default ''''',
    'task_list', 'name text not null default '''', color text, sort_order text not null default ''''',
    'tag', 'name text not null default '''', color text',
    'task_tag', 'task_id uuid not null, tag_id uuid not null',
    'event', 'title text not null default '''', description text, location text, all_day boolean not null default false,
              start_utc bigint, end_utc bigint, start_date int, end_date int, zone text, recurrence text,
              color text, delivery_mode text',
    'event_override', 'event_id uuid not null, original_start bigint not null, cancelled boolean not null default false,
                       title text, description text, location text, all_day boolean, start_utc bigint, end_utc bigint,
                       start_date int, end_date int',
    'reminder', 'owner_type text not null default ''task'', owner_id uuid not null, offset_min int, absolute_utc bigint, mode text',
    'alarm', 'time_min int not null default 420, days_mask int not null default 0, label text not null default '''',
              sound_uri text, vibrate boolean not null default true, snooze_min int not null default 10,
              enabled boolean not null default true, skip_next_date int',
    'note', 'title text not null default '''', body text not null default '''', pinned boolean not null default false,
             sort_order text not null default ''''',
    'note_link', 'note_id uuid not null, target_type text not null default ''task'', target_id uuid not null',
    'diary_entry', 'entry_date int not null default 0, ciphertext text not null default '''',
                    key_version int not null default 1, revision int not null default 1, conflict_of uuid',
    'diary_keyring', 'wrapped_dek_pass text, pass_salt text, kdf_params text, wrapped_dek_recovery text,
                      key_version int not null default 1, revision int not null default 1',
    'settings_synced', 'default_reminder_offsets text, default_delivery_mode text, week_start smallint,
                        date_format text, time_format text, ai_capture boolean, ai_brief boolean, brief_time_min int'
  );
  t text;
begin
  for t in select jsonb_object_keys(defs) loop
    execute format('create table public.%I (%s, %s)', t, public._quire_sync_columns(), defs->>t);
    execute format('create index %I on public.%I(user_id, server_seq)', t || '_seq_idx', t);
    execute format('alter table public.%I enable row level security', t);
    execute format('create policy %I on public.%I for select to authenticated using (user_id = (select auth.uid()))', t || '_owner_read', t);
    execute format('revoke all on public.%I from anon, authenticated', t);
    execute format('grant select on public.%I to authenticated', t);
  end loop;
end $$;

create unique index diary_keyring_user_uq on public.diary_keyring(user_id);
create unique index settings_synced_user_uq on public.settings_synced(user_id);
create unique index event_override_occurrence_uq on public.event_override(event_id, original_start);

alter table public.user_sync_state enable row level security;
create policy user_sync_state_owner_read on public.user_sync_state for select to authenticated using (user_id = (select auth.uid()));
revoke all on public.user_sync_state from anon, authenticated;
grant select on public.user_sync_state to authenticated;
alter table public.applied_op enable row level security;
revoke all on public.applied_op from anon, authenticated;

-- Entities the sync RPCs accept (whitelist).
create or replace function public._quire_entities() returns text[] language sql immutable as $$
  select array['task','subtask','task_list','tag','task_tag','event','event_override','reminder','alarm',
               'note','note_link','diary_entry','diary_keyring','settings_synced']
$$;

-- ───────────────────────── sync_push ─────────────────────────
-- ops: [{op_id, entity, id, fields:{col:value}, clocks:{col:hlc}, base_revision?, conflict_id?}]
-- HLC string: 16-digit wall millis '-' 5-digit counter '-' device id → lexicographically ordered.
create or replace function public.sync_push(ops jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  uid        uuid := auth.uid();
  now_ms     bigint := (extract(epoch from clock_timestamp()) * 1000)::bigint;
  results    jsonb := '[]'::jsonb;
  op         jsonb;
  ent        text;
  rid        uuid;
  inc        jsonb;
  clocks     jsonb;
  existing   jsonb;
  merged     jsonb;
  fc         jsonb;
  k          text;
  seq        bigint;
  cols       text;
  skewed     boolean;
  target_id  uuid;
  op_status  text;
begin
  if uid is null then
    raise exception 'not authenticated' using errcode = '28000';
  end if;
  perform pg_advisory_xact_lock(hashtextextended(uid::text, 0));
  insert into public.user_sync_state(user_id) values (uid) on conflict do nothing;

  for op in select value from jsonb_array_elements(ops) loop
    if exists (select 1 from public.applied_op a where a.op_id = (op->>'op_id')::uuid) then
      results := results || jsonb_build_object('op_id', op->>'op_id', 'status', 'duplicate');
      continue;
    end if;

    ent := op->>'entity';
    if not (ent = any (public._quire_entities())) then
      raise exception 'unknown entity %', ent using errcode = '22023';
    end if;
    rid    := (op->>'id')::uuid;
    inc    := coalesce(op->'fields', '{}'::jsonb) - 'id' - 'user_id' - 'server_seq' - 'field_clock';
    clocks := coalesce(op->'clocks', '{}'::jsonb);

    select bool_or(left(value #>> '{}', 16)::bigint > now_ms + 300000) into skewed
      from jsonb_each(clocks);
    if coalesce(skewed, false) then
      results := results || jsonb_build_object('op_id', op->>'op_id', 'status', 'clock_skew');
      continue;
    end if;

    execute format('select to_jsonb(t) from public.%I t where t.id = $1', ent) into existing using rid;
    if existing is null and ent = 'event_override' and inc ? 'event_id' and inc ? 'original_start' then
      select to_jsonb(t) into existing
        from public.event_override t
       where t.event_id = (inc->>'event_id')::uuid
         and t.original_start = (inc->>'original_start')::bigint;
      if existing is not null then
        rid := (existing->>'id')::uuid;
      end if;
    end if;
    if existing is not null and (existing->>'user_id')::uuid <> uid then
      raise exception 'forbidden' using errcode = '42501';
    end if;

    target_id := rid;
    op_status := 'applied';

    if ent in ('diary_entry', 'diary_keyring') then
      -- Opaque ciphertext: entry-level revision check, never field merge (docs/04-sync.md §7).
      if existing is null then
        merged := inc || jsonb_build_object('revision', 1);
      elsif coalesce((op->>'base_revision')::int, -1) = (existing->>'revision')::int then
        merged := (existing - 'field_clock') || inc
                  || jsonb_build_object('revision', (existing->>'revision')::int + 1);
      elsif ent = 'diary_entry' and op ? 'conflict_id' then
        target_id := (op->>'conflict_id')::uuid;
        perform 1 from public.diary_entry t where t.id = target_id and t.user_id <> uid;
        if found then
          raise exception 'forbidden' using errcode = '42501';
        end if;
        merged := inc || jsonb_build_object('revision', 1, 'conflict_of', rid);
        op_status := 'conflict';
      else
        results := results || jsonb_build_object('op_id', op->>'op_id', 'status', 'conflict');
        insert into public.applied_op(op_id, user_id) values ((op->>'op_id')::uuid, uid);
        continue;
      end if;
      fc := '{}'::jsonb;
    elsif existing is null then
      merged := inc;
      fc := clocks;
    else
      merged := existing - 'field_clock';
      fc := coalesce(existing->'field_clock', '{}'::jsonb);
      for k in select jsonb_object_keys(inc) loop
        if clocks ? k and (not fc ? k or (clocks->>k) > (fc->>k)) then
          merged := jsonb_set(merged, array[k], inc->k, true);
          fc := jsonb_set(fc, array[k], clocks->k, true);
        end if;
      end loop;
    end if;

    update public.user_sync_state set last_seq = last_seq + 1 where user_id = uid returning last_seq into seq;
    merged := merged || jsonb_build_object('id', target_id, 'user_id', uid, 'server_seq', seq, 'field_clock', fc);

    select string_agg(quote_ident(c.column_name), ', ' order by c.ordinal_position) into cols
      from information_schema.columns c
     where c.table_schema = 'public' and c.table_name = ent and merged ? c.column_name;

    execute format(
      'insert into public.%1$I (%2$s) select %2$s from jsonb_populate_record(null::public.%1$I, $1)
       on conflict (id) do update set (%2$s) = (select %2$s from jsonb_populate_record(null::public.%1$I, $1))',
      ent, cols) using merged;

    insert into public.applied_op(op_id, user_id) values ((op->>'op_id')::uuid, uid);
    results := results || jsonb_build_object('op_id', op->>'op_id', 'status', op_status, 'server_seq', seq, 'id', target_id);
  end loop;

  return results;
end;
$$;

-- ───────────────────────── sync_pull ─────────────────────────
-- Returns rows of all entities with server_seq > since, ordered, limited. Gap-free per ADR-0010.
create or replace function public.sync_pull(since bigint, max_rows int default 500)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  uid uuid := auth.uid();
  q   text;
  r   jsonb;
begin
  if uid is null then
    raise exception 'not authenticated' using errcode = '28000';
  end if;
  select string_agg(format(
           'select %L as entity, (to_jsonb(t) - ''user_id'') as row, t.server_seq as seq from public.%I t where t.user_id = $1 and t.server_seq > $2',
           e, e), ' union all ')
    into q
    from unnest(public._quire_entities()) e;
  execute format(
    'select coalesce(jsonb_agg(jsonb_build_object(''entity'', s.entity, ''row'', s.row) order by s.seq), ''[]''::jsonb)
       from (%s order by seq limit $3) s', q)
    into r using uid, since, least(greatest(max_rows, 1), 1000);
  return r;
end;
$$;

revoke all on function public.sync_push(jsonb) from public, anon;
revoke all on function public.sync_pull(bigint, int) from public, anon;
grant execute on function public.sync_push(jsonb) to authenticated;
grant execute on function public.sync_pull(bigint, int) to authenticated;
revoke all on function public._quire_sync_columns() from public, anon, authenticated;
revoke all on function public._quire_entities() from public, anon, authenticated;

-- Realtime nudge (Supabase only): clients subscribe to their own user_sync_state row, then pull.
do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    alter publication supabase_realtime add table public.user_sync_state;
  end if;
end $$;
