# ADR-0004: Notes and diary editor

Status: **Accepted** (2026-12-08, Phase 4). Note: editor library choice still confirmed by spike S3 · Roles: Android Architect, UI/UX Architect, Kotlin Developer

## Decision
- **Notes + task notes:** own block document model (paragraph, heading 1–3, bullet, numbered, checklist, quote, divider, code, task/event mention, link) serialised as versioned JSON. Inline formatting inside text blocks via **Compose Rich Editor** (Apache-2.0) if spike S3 passes; otherwise own `AnnotatedString` span layer.
- **Diary:** separate journal editor on `BasicTextField` with own typography (font, size, line height per entry). No rich formatting in V1 (matches §3.E scope).

## Consequences
Owning the model keeps sync/merge, search indexing and future migration under our control; the library is replaceable.
