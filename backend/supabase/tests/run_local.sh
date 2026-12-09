#!/usr/bin/env bash
# Runs the backend SQL suites on a throwaway local Postgres (never a real Supabase project).
#   bash backend/supabase/tests/run_local.sh           # fresh cluster on :54329, all suites
#   KEEP=1 bash backend/supabase/tests/run_local.sh    # leave the server running (JVM integration tests use it)
set -euo pipefail
# Postgres refuses to run as root: re-run as the postgres OS user when needed.
if [ "$(id -u)" = 0 ] && id postgres >/dev/null 2>&1; then exec runuser -u postgres -- env KEEP="${KEEP:-0}" bash "$0" "$@"; fi
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/.." && pwd)"
PGBIN="$(ls -d /usr/lib/postgresql/*/bin 2>/dev/null | sort -V | tail -1)"
PGDATA="${PGDATA_DIR:-/tmp/quire-pg}"
PORT="${PGPORT:-54329}"
export PGHOST=127.0.0.1 PGPORT="$PORT" PGUSER=postgres

if ! "$PGBIN/pg_ctl" -D "$PGDATA" status >/dev/null 2>&1; then
  rm -rf "$PGDATA"
  "$PGBIN/initdb" -D "$PGDATA" -U postgres -A trust >/dev/null
  "$PGBIN/pg_ctl" -D "$PGDATA" -o "-p $PORT -k /tmp" -l "$PGDATA.log" -w start >/dev/null
fi


fail=0
for suite in "$HERE"/*_test.sql; do
  name="$(basename "$suite" .sql)"
  echo "== $name"
  db="quire_test_$name"
  dropdb --if-exists "$db" >/dev/null 2>&1 || true
  createdb "$db"
  if ! out=$(psql -X -v ON_ERROR_STOP=1 -d "$db" -f "$HERE/local_stub.sql" $(printf -- '-f %s ' "$ROOT"/migrations/*.sql) -f "$suite" 2>&1); then
    echo "$out" | grep -E "FAIL|ERROR" | head -5; fail=1
  fi
  echo "$out" | grep -c "ok - " | xargs echo "  passed checks:"
done

# A ready database for the JVM integration tests (core:sync PostgresSyncIT).
dropdb --if-exists quire_it >/dev/null 2>&1 || true
createdb quire_it
psql -q -X -v ON_ERROR_STOP=1 -d quire_it -f "$HERE/local_stub.sql" $(printf -- '-f %s ' "$ROOT"/migrations/*.sql) >/dev/null

[ "${KEEP:-0}" = 1 ] || "$PGBIN/pg_ctl" -D "$PGDATA" -w stop >/dev/null
exit $fail
