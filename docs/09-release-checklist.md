# 09 — Release Checklist

| # | Item | Owner | Status |
|---|---|---|---|
| 1 | Run both SQL migrations in Supabase SQL Editor (`20261208000001_init.sql`, `20261208000002_ai_quota.sql`) | Owner | ☐ |
| 2 | Supabase Auth: disable "Confirm email" (or keep and confirm via inbox) | Owner | ☐ |
| 3 | `local.properties`: `SUPABASE_URL`, `SUPABASE_ANON_KEY` | Owner | ☐ |
| 4 | Deploy Edge Functions `ai-proxy`, `delete-account`; set secret `GEMINI_API_KEY` (only if AI wanted) | Owner | ☐ |
| 5 | Full manual pass (docs/07-qa-report.md §2) on emulator, QA build | Owner | ☐ |
| 6 | Create upload keystore (keep outside repo); configure release `signingConfig` via `keystore.properties` (gitignored) | Owner | ☐ |
| 7 | `./gradlew :app:bundleRelease` → AAB | Owner | ☐ |
| 8 | Play Console: app access (test account), Data safety (per privacy policy), exact-alarm declaration (calendar/alarm), FGS `systemExempted`/`mediaPlayback` declaration with video, full-screen intent declaration | Owner | ☐ |
| 9 | Host privacy policy (docs/09-privacy-policy.md) at a public URL | Owner | ☐ |
| 10 | Store listing: screenshots (light/dark), short + full description | Owner | ☐ |
| 11 | Internal testing track → closed testing (Play requires 12 testers × 14 days for new personal accounts) → production | Owner | ☐ |
| 12 | Version bump (`versionCode`, `versionName`) and CHANGELOG entry per release | Dev | ☐ |
