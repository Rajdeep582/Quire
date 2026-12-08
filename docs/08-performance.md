# 08 — Performance

Date: 2026-12-08

| Topic | Approach |
|---|---|
| Startup | Hilt graph built lazily (`dagger.Lazy` for auth/scheduler in Application); WorkManager on-demand initialisation; Baseline Profile module (`:baselineprofile`) with startup + navigation journeys; `profileinstaller` |
| Main thread | Room 3 with coroutine query context; all repository writes suspend; crypto (Argon2id 64 MiB) on `Dispatchers.Default`; sync in WorkManager |
| Lists | `LazyColumn` with stable keys everywhere (tasks, notes, search, diary, alarms, agenda) |
| Recomposition | Immutable UI state data classes per screen, `collectAsStateWithLifecycle`, `WhileSubscribed(5 s)` |
| Database | Indexed columns: due date/time, completed_at, list_id, deleted_at, server_seq-driven sync, owner_id, event start; event expansion bounded to the visible window (± 1 week) |
| Scheduling | Max 300 OS alarms, rolling 7-day window, diffed against a ledger (no cancel/re-set churn) |
| Sync | Push batches of 200, pull pages of 500, debounced 2 s after writes, 15-min periodic |
| APK size | Release/QA with R8 + resource shrinking ≈ 13 MB (debug ≈ 73 MB unshrunk) |
| Battery | No polling; exact alarms only for user reminders; brief uses inexact window; Home ticker only while visible |

Measure on the emulator (optional):
```
adb shell am start -W -n com.rajdeepbiswas.quire.qa/com.rajdeepbiswas.quire.MainActivity   # TotalTime
./gradlew :baselineprofile:pixel6Api36BenchmarkAndroidTest   # if a managed device is configured
```
