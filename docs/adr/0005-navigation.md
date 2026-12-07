# ADR-0005: Navigation

Status: **Proposed** · Roles: Android Architect

## Decision (proposed)
**Jetpack Navigation 3** (latest stable). Back stack is app-owned Compose state → simpler state restoration, predictive back, adaptive list-detail scenes for tablets/foldables. Deep links via Nav3 `DeepLinkMatcher` (1.2 line) for notifications, widgets, shortcuts. Navigation 2 (2.10.2) is the fallback if a blocker appears in Phase 5.
