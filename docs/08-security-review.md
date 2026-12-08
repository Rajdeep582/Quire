# 08 — Security Review

Date: 2026-12-08 · Reviewer role: Security Engineer · Scope: app + Supabase backend

| # | Area | Check | Result |
|---|---|---|---|
| 1 | Secrets | No service-role or Gemini key in app or repo; publishable key + URL only in `local.properties` (gitignored); Gemini key only in Edge Function secrets; service role only inside `delete-account` function env | ✅ |
| 2 | Authorization | RLS on every table, **select-only** for owners; all writes via `SECURITY DEFINER` RPCs with `search_path=''` and `auth.uid()`; anon denied (SQL tests) | ✅ |
| 3 | Sync integrity | Idempotent ops (`applied_op`), clock-skew rejection, per-user advisory lock, gap-free `server_seq` | ✅ |
| 4 | Diary E2E | Argon2id (m=64 MiB, t=3, p=1) → PassKEK; HKDF recovery KEK; DEK AES-256-GCM, AAD = entry id ‖ key version; server sees ciphertext + wrapped keys only | ✅ |
| 5 | Diary on device | DEK in memory only while unlocked, zeroed on lock; auto-lock; optional Keystore key with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`, invalidated on enrolment change; `FLAG_SECURE`; never in notifications, widgets, AI or search when locked | ✅ |
| 6 | Session storage | Supabase session encrypted with Tink AEAD wrapped by Keystore master key; no-backup dir; `allowBackup=false`, data-extraction rules exclude everything | ✅ |
| 7 | Transport | HTTPS only; network security config denies cleartext | ✅ |
| 8 | Intents | All receivers/services/activities `exported=false` except launcher (MAIN + SEND text) and the system-events receiver (protected system broadcasts); PendingIntents `FLAG_IMMUTABLE` | ✅ |
| 9 | Exact alarms / FGS | `USE_EXACT_ALARM` (calendar/alarm app), `SCHEDULE_EXACT_ALARM` ≤ API 32; ringing FGS `systemExempted` with `mediaPlayback` fallback — declare in Play Console | ⚠ Play declaration needed |
| 10 | AI | Off by default; disclosure before enabling; only typed capture text / rule-based brief sent; JWT required; 50 calls/user/day quota; server-side prompts | ✅ |
| 11 | Account deletion | In-app; Edge Function verifies JWT then deletes auth user; FK cascades remove rows | ✅ |
| 12 | Logging | `QLog` release: warnings/errors only, never content | ✅ |
| 13 | Export | Diary included only if unlocked and explicitly toggled, with warning | ✅ |
| 14 | Dependencies | All versions pinned in the version catalog and verified against official repositories | ✅ |

Residual risks: weak passphrase still brute-forceable offline (mitigated by Argon2id + strength meter); non-diary data readable by the backend operator (documented in privacy policy); a rooted device can read the unlocked DEK from memory.
