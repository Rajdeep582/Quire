# 04 — Testing Strategy

Status: **Draft** · Date: 2026-12-08 · Roles: QA & Testing Engineer (lead), all roles

## 1. Layers
| Layer | Tools | Scope | Target |
|---|---|---|---|
| Unit (JVM) | JUnit 4, kotlinx-coroutines-test, Turbine, MockK (sparingly; fakes preferred) | model, domain (recurrence, grouping, parser), sync merge/HLC, scheduler logic, ViewModels | **≥ 80 % line coverage** on `core:domain`, `core:sync`, `core:notifications` scheduling, recurrence (Kover report) |
| Integration (Robolectric) | Room in-memory, WorkManager test utils, FakeSyncBackend | Repositories (write = row + outbox), DAOs, migrations, sync engine with 2 simulated devices | All DAOs + every migration |
| UI (Compose) | `createComposeRule`, Robolectric | Key flows per feature (traceability IDs `UI-*`) | Every Section 3 flow |
| Screenshot | Roborazzi (exists) | Every screen + component, dark + light, 200 % font for key screens | Verify on CI, record on intent |
| Backend | pgTAP via Supabase CLI | RLS negative tests, `sync_push` merge rules, idempotency | All tables + RPCs |
| Instrumented (device) | AndroidX Test on owner's phone | Alarm scheduling, notifications, biometric, FSI | Reminder matrix (`04-reminders.md` §9) |
| Performance | Macrobenchmark + Baseline Profile | Cold start → Home < 800 ms, scroll/swipe jank | Phase 8 |
| Manual | Checklists in `docs/07-qa-report.md` | Traceability walk, accessibility (TalkBack, 200 %, contrast), dead-control audit | Phase 7 |

## 2. Test doubles (core:testing)
`FakeClock` (settable instant + zone), `FakeSyncBackend` (Kotlin implementation of server merge rules — the same rules tested against real Postgres via contract tests), `FakeAlarmGateway`, `FakeAiProvider`, `InMemoryDatabaseRule`, `TestDispatcherRule`.

## 3. Sync torture suite (nightly CI + before each release)
Property-based: random sequences of create/edit/complete/delete/restore/split-series on 2–3 simulated devices, random network partitions, kill points between every step, clock skew ±48 h → assert convergence + no lost completion/deletion/reminder change. 10 000 seeds nightly, 500 on every PR.

## 4. CI pipeline (GitHub Actions — only once the owner pushes a repo)
| Stage | On | Steps |
|---|---|---|
| Verify | every push/PR | spotless check, detekt, lint, unit + Robolectric tests, Roborazzi verify, Kover thresholds |
| Backend | PR touching `backend/` | Supabase CLI start (Docker) → migrations → pgTAP |
| Nightly | schedule | sync torture (10k seeds), dependency update report |
| Release | tag | assemble release (unsigned; owner signs locally), Baseline Profile generation |

## 5. Definition of Done hooks
Each feature PR must: add traceability test IDs, pass screenshot verify in both themes, keep coverage thresholds, and update `PROGRESS.md`/`CHANGELOG.md` (brief §12).
