# 04 — Architecture

Status: **Draft — awaiting owner approval** · Date: 2026-12-08 · Product: Quire
Roles: Android Architect (lead), Kotlin Developer, Sync Engineer, Security Engineer, Performance Engineer, QA.
Companion docs: `04-data-model.md`, `04-sync.md`, `04-security.md`, `04-reminders.md`, `04-ai.md`, `04-testing-strategy.md`.

## 1. Principles

| # | Rule |
|---|---|
| 1 | **Local first.** UI reads Room only (Flow). Network never on the UI path. |
| 2 | **Unidirectional data flow.** `Screen` ← immutable `UiState` (StateFlow) ← `ViewModel` ← use cases/repositories. Events go up as function calls; one-off effects via `Channel`. |
| 3 | **Features are islands.** `feature:*` never depends on another `feature:*`. Cross-feature = `core:navigation` keys + `core:data` contracts. |
| 4 | **Pure core.** `core:model` and `core:domain` are plain Kotlin/JVM (no Android) → fast unit tests. |
| 5 | **One owner per concern.** Time = `Clock` (injected). Scheduling = `ReminderScheduler`. Crypto = `core:security`. Network = `core:network`. |
| 6 | **No dead UI.** Unfinished work hidden behind `FeatureFlags`. |

## 2. Modules

| Module | Type | Responsibility | Depends on |
|---|---|---|---|
| `app` | Android app | Activity, Nav3 host + back stack, Hilt root, Application init, deep-link routing | all `feature:*`, `core:*` |
| `build-logic` | Gradle | Convention plugins (application, library, compose, hilt, room, test, detekt) | — |
| `core:model` | JVM | Domain types: `Task`, `Event`, `Reminder`, `Alarm`, `Note`, `DiaryEntry`, `Priority`, `Recurrence`, IDs, `Hlc` | — |
| `core:common` | JVM | `Clock`, dispatchers qualifiers, `Result` helpers, `QLog` API, UUIDv7/v5 | model |
| `core:domain` | JVM | Recurrence expansion (RRULE), agenda grouping, NL quick-capture parser, reminder time resolution, search ranking | model, common |
| `core:database` | Android lib | Room 3 DB, entities, DAOs, migrations, FTS tables | model, common |
| `core:datastore` | Android lib | Device-local prefs (theme, accent, last sync, lock timeout) via DataStore | model |
| `core:security` | Android lib | Keystore, Tink AEAD, Argon2id, diary key manager, encrypted session store, app-lock state | common |
| `core:network` | Android lib | supabase-kt client (Auth, Postgrest RPC, Realtime, Functions), `SyncBackend` impl, connectivity monitor | common, security |
| `core:sync` | Android lib | Outbox, HLC, push/pull engine, merge, `SyncWorker`, status flow | database, network, domain |
| `core:data` | Android lib | Repositories (`TaskRepository`…), each write = Room txn + outbox + scheduler nudge | database, datastore, sync, security, domain |
| `core:notifications` | Android lib | Channels, `ReminderScheduler`, receivers, `RingingService`, alarm ring activity, notification builders | data, designsystem |
| `core:ai` | Android lib | `AiProvider` interface, Edge-Function provider, on-device stub, schema validation | network, model |
| `core:navigation` | Android lib | Nav3 route keys (`@Serializable`), deep-link matchers, `EntryProviderInstaller` contract | model |
| `core:designsystem` | Android lib | Tokens + components (done, Phase 3) | — |
| `core:ui` | Android lib | Model-aware composables (task row binding, date/time formatting, relative time, permission UI helpers) | designsystem, model |
| `core:testing` | Android lib | Fakes (`FakeClock`, `FakeSyncBackend`, in-memory DB rule), test dispatchers, screenshot helpers | all core |
| `feature:home` | Android lib | Home dashboard | core:ui, data, navigation |
| `feature:tasks` | Android lib | Task list, task detail, lists/tags, subtasks | " |
| `feature:calendar` | Android lib | Month/week/day, event detail/editor, recurrence UI | " |
| `feature:alarms` | Android lib | Alarms list/editor, reminder sheet UI, Reliability Check | " + notifications |
| `feature:notes` | Android lib | Notes list, block editor, mentions | " |
| `feature:diary` | Android lib | Diary setup/lock/home/editor/reader | " + security |
| `feature:capture` | Android lib | Quick-capture sheet, share target, shortcuts | " + ai |
| `feature:search` | Android lib | Global search | " |
| `feature:settings` | Android lib | Settings, account, export, delete | " |
| `feature:auth` | Android lib | Sign-in/up, restore progress | " |
| `feature:onboarding` | Android lib | Welcome, defaults, permission rationale | " |
| `baselineprofile` | Test | Baseline Profile + Macrobenchmark | app |
| `catalog` | Android app (debug) | Design system showcase | designsystem |
| `backend/supabase` | SQL/TS (not Gradle) | Migrations, RLS, RPC functions, Edge Functions, pgTAP tests | — |

Widgets (BL-11) later as `feature:widget` (Glance) — slot reserved.

```mermaid
graph TD
  app --> F[feature:*]
  F --> ui[core:ui] --> ds[core:designsystem]
  F --> nav[core:navigation]
  F --> data[core:data]
  data --> db[core:database]
  data --> dstore[core:datastore]
  data --> sync[core:sync]
  data --> sec[core:security]
  data --> dom[core:domain]
  sync --> net[core:network] --> sec
  sync --> db
  notif[core:notifications] --> data
  ai[core:ai] --> net
  dom --> model[core:model]
  db --> model
  common[core:common] --> model
```

Enforcement: convention plugins forbid `feature → feature` (dependency check task fails build); detekt rule bans `android.*` imports in `core:model/common/domain`.

## 3. Presentation pattern

```kotlin
@HiltViewModel
class TaskDetailViewModel @Inject constructor(
    savedState: SavedStateHandle, private val tasks: TaskRepository, private val clock: Clock,
) : ViewModel() {
    val state: StateFlow<TaskDetailUiState> = tasks.observe(taskId)
        .map(::toUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskDetailUiState.Loading)
    fun onToggleDone(done: Boolean) = viewModelScope.launch { tasks.setDone(taskId, done) }
}
```
- `UiState` = sealed/immutable data classes, annotated `@Immutable`; lists as `ImmutableList` (kotlinx.collections.immutable) for Compose stability.
- Screens split: `XxxRoute` (collects state, wires VM) + stateless `XxxScreen` (previewable, screenshot-tested).

## 4. Navigation (ADR-0005)
- Back stack owned in `app` as `rememberNavBackStack(HomeKey)`; top-level tabs keep separate back stacks (state saved per tab).
- Each feature contributes entries via Hilt `@IntoSet EntryProviderInstaller`; `app` assembles `entryProvider { }`.
- Deep links (`quire://…` per `02-flows.md`) parsed in `MainActivity` → key list pushed onto stack. Notification/widget PendingIntents use the same URIs.
- Diary lock: `DiaryLockGate` wraps all diary entries; on lock, diary keys are popped from back stack.

## 5. DI (Hilt)
Components: Singleton (DB, clients, schedulers, repositories), ViewModel. Dispatchers via `@Dispatcher(IO|Default)` qualifiers. Workers via `@HiltWorker`. Receivers via `@AndroidEntryPoint`.

## 6. Threading & performance
- Room/DataStore/crypto on IO; parsing/recurrence on Default. Strict mode on in debug (disk/network on main = crash).
- Startup: no blocking init in `Application`; WorkManager on-demand init; Hilt lazy providers; fonts preloaded async.
- Baseline Profile covers: cold start → Home, Home scroll, task detail open, calendar swipe, diary unlock.
- R8 full mode; Compose compiler stability reports checked in CI (no unstable params in design system).

## 7. Error handling & logging
- Repositories return data or throw domain exceptions; VMs map to `UiState.error` messages from string resources.
- Sync errors never surface as dialogs — status flow → inline card (`03-screens.md`).
- `QLog` facade: debug → Logcat; release → only warnings/errors with **no user content** (IDs hashed); no third-party crash reporter in V1 (no free no-card option worth the privacy cost). Diary text, note text, titles are never logged in any build.

## 8. Feature flags & configuration
- `FeatureFlags` interface (`aiCapture`, `dailyBrief`, `widgets`, …). Release values from `BuildConfig`; debug builds allow overrides in a hidden debug screen.
- Build variants: `debug` (dev Supabase project, debug screen, StrictMode, LeakCanary), `release` (prod project, R8, no debug UI). Supabase free tier allows 2 projects → dev + prod.
- Config from `local.properties` (never committed) → `BuildConfig`: `SUPABASE_URL`, `SUPABASE_ANON_KEY` (public by design, protected by RLS). No other secrets in the app.

## 9. Build & quality
- Gradle convention plugins (exists), version catalog, configuration + build cache.
- Static analysis: detekt + ktlint (via Spotless), Android Lint with `warningsAsErrors` on new code, dependency-guard style check for feature isolation.
- CI (GitHub Actions, free tier, runs when owner pushes a repo — never pushed by agent): assemble, unit tests, screenshot verify, lint, detekt; nightly sync torture suite; Supabase pgTAP tests via Supabase CLI in Docker on CI runner.

## 10. Adding a new module (extensibility)
1. Add entity + DAO in `core:database` (+ Room migration) and table + RLS + RPC mapping in `backend/supabase/migrations`.
2. Register entity in `core:sync` `SyncRegistry` (field merge rules).
3. Repository in `core:data`.
4. New `feature:x` with its route keys in `core:navigation` and an `EntryProviderInstaller`.
No change to other features.
