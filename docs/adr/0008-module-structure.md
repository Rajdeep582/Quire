# ADR-0008: Module structure and dependency rules

Status: **Accepted** · Date: 2026-12-08 · Roles: Android Architect

## Context
Brief §11 Phase 4/10: new modules (habits, goals, focus) must be addable without touching unrelated features.

## Decision
Module list and graph in `docs/04-architecture.md` §2. Rules:
1. `feature:*` → `core:*` only; never `feature → feature`.
2. `core:model`, `core:common`, `core:domain` are pure JVM.
3. Navigation by `@Serializable` keys in `core:navigation`; features register entries through a Hilt multibound `EntryProviderInstaller`.
4. Each synced entity registers its merge rules in `core:sync` `SyncRegistry`.
Enforced by a convention-plugin dependency check and detekt.

## Consequences
More modules → more Gradle configuration time; mitigated by configuration cache and convention plugins.
