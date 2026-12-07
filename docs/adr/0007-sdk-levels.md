# ADR-0007: SDK levels

Status: **Accepted** · Date: 2026-12-07 · Roles: Android Architect

## Decision
| Setting | Value | Reason |
|---|---|---|
| minSdk | 30 | Biometric + device-credential combined auth for diary key; premium target devices |
| compileSdk | 37 | Latest platform (Android 17) |
| targetSdk | 37 | Play requires ≥ 36 since 2026-08-31 |

## Consequences
Android 10 and older unsupported. Exact-alarm (31+), notification permission (33+) and full-screen-intent checks (34+) handled at runtime.
