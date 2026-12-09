#!/usr/bin/env bash
# One command for every automated suite (docs/07-qa-report.md §8).
#   bash scripts/test-all.sh            # backend SQL + all JVM/Robolectric tests (incl. Postgres integration)
#   LIVE=1 bash scripts/test-all.sh     # + live API checks against the Supabase project in local.properties
set -euo pipefail
cd "$(dirname "$0")/.."

echo "### 1/3 Backend SQL (local Postgres)"
KEEP=1 bash backend/supabase/tests/run_local.sh

echo "### 2/3 App: unit, repository, ViewModel, Compose UI, sync-against-real-SQL"
./gradlew --console=plain testDebugUnitTest :core:domain:test :core:common:test :core:model:test --continue

if [ "${LIVE:-0}" = 1 ]; then
  echo "### 3/3 Live API (creates and deletes throwaway accounts)"
  SUPABASE_URL="$(grep -E '^SUPABASE_URL=' local.properties | cut -d= -f2-)" \
  SUPABASE_KEY="$(grep -E '^SUPABASE_ANON_KEY=' local.properties | cut -d= -f2-)" \
    node --test backend/tests/live_api.test.mjs
else
  echo "### 3/3 Live API skipped (LIVE=1 to run)"
fi
