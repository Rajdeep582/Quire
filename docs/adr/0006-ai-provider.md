# ADR-0006: AI provider

Status: **Accepted** (2026-12-08, Phase 4) · Roles: AI Specialist, Security Engineer

## Decision
| Tier | Provider | Data allowed |
|---|---|---|
| 1 Deterministic | Own Kotlin NL date/recurrence parser | All (on device) |
| 2 On-device | ML Kit GenAI / Gemini Nano (supported flagships only) | Incl. diary (opt-in) |
| 3 Cloud | Gemini API **free tier** via Supabase Edge Function (key server-side, per-user rate limit, JSON-schema output) | Tasks, events, notes only, opt-in. **Never diary.** |

Disclosure required in Settings: free-tier prompts/responses are used by Google to improve products and may be read by human reviewers. `AiProvider` interface allows swapping provider later.
