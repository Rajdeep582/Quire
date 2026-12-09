# 04 — Security Design & Threat Model

Status: **Draft** · Date: 2026-12-08 · Roles: Application Security Engineer (lead), Android Architect, Backend Architect
Implements ADR-0003, ADR-0009.

## 1. Assets
| Asset | Sensitivity |
|---|---|
| Diary content | Highest — zero-knowledge to server |
| Tasks, events, notes, reminders | Personal — protected by auth + RLS + TLS |
| Session tokens | High — account takeover |
| Diary passphrase / recovery key / DEK | Highest |

## 2. Threat model
| Threat | Impact | Mitigations | Residual |
|---|---|---|---|
| Lost/stolen phone (locked) | Data exposure | Android FBE; diary DEK only usable after biometric/credential; tokens encrypted with Keystore key | Low |
| Someone uses unlocked phone | Diary read | Diary lock + auto-lock on background/timeout; `FLAG_SECURE`; diary hidden from search/notifications/widgets | Non-diary data visible (by design, like any app) |
| Backend breach / malicious admin | Read cloud data | Diary ciphertext only (server never sees DEK/passphrase); other data readable — documented in privacy policy | Non-diary data exposed |
| Cross-user access bug | Data leak | RLS on every table, writes only via RPC, pgTAP negative tests in CI | Low |
| Network attacker | Interception | TLS only, `cleartextTrafficPermitted=false`; no custom trust | Low |
| Malicious app on device | Token/data theft | App-private storage, no exported components except launcher/share/receivers with permission checks, `PendingIntent.FLAG_IMMUTABLE` | Low |
| Backup extraction (adb/cloud backup) | Data/key theft | `allowBackup=false`, `dataExtractionRules` exclude all; cloud is the backup | Low |
| AI provider sees data | Privacy | AI off by default, opt-in with disclosure, diary never sent, proxy strips IDs | Prompts of opted-in features |
| Brute force diary passphrase from server ciphertext | Diary exposure | Argon2id memory-hard (≥ 64 MiB), min passphrase strength (zxcvbn-style score ≥ 3) | Weak passphrase still a risk |

## 3. Authentication
- Supabase Auth: email + password (verify email), Google via Credential Manager → Google ID token → `signInWith(IDToken)`.
- Refresh-token rotation (Supabase default) on; access token short-lived.
- Session persisted via custom `SessionManager` → **encrypted DataStore**: Tink AEAD keyset wrapped by Android Keystore key (`AndroidKeysetManager`). `androidx.security:security-crypto` is deprecated, so it is not used.
- Sign-out: revoke session server-side (`signOut(scope = LOCAL)` + server revoke), wipe local DB, DataStore, Keystore aliases, cancel alarms.

## 4. Authorization (server)
RLS `user_id = auth.uid()` on all tables; table DML revoked from `authenticated`; RPCs `security invoker`; Edge Functions verify JWT. `delete-account` Edge Function uses service-role key **server-side only** → deletes `auth.users` row (cascade).

## 5. Diary end-to-end encryption

> **Currently OFF (owner decision 2026-12-09).** The diary is fully open: no passphrase, lock, screenshot block, encryption or account-recovery backup. Entries are stored as plain JSON (`key_version = 0`) and sync like other data. All code for §5 / §5a is kept, commented out, in `DiaryRepository`, `DiaryScreen`, `DiaryEntryScreen` and `DiaryViewModels`; backend `diary-escrow` is ready but not needed. Older encrypted entries (`key_version ≥ 1`) are left in the database and hidden while security is off. Re-enabling needs a step that encrypts the plain entries.

### Keys
| Key | Generated | Stored | Purpose |
|---|---|---|---|
| DEK (256-bit, Tink AES256_GCM keyset) | Device, at setup | Never in plaintext outside memory | Encrypts entries |
| PassKEK | Argon2id(passphrase, 16-byte salt, m=64 MiB, t=3, p=1 — tuned in spike S4) | Not stored | Wraps DEK → `wrapped_dek_pass` |
| RecoveryKEK | From 128-bit random recovery key (shown once as 26-char Base32, grouped) via HKDF | Not stored | Wraps DEK → `wrapped_dek_recovery` |
| DeviceKEK | Android Keystore AES-256-GCM, `setUserAuthenticationRequired(true)` with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`, `setInvalidatedByBiometricEnrollment(true)` | Keystore (TEE/StrongBox when available) | Wraps local DEK cache |

Entry encryption: `AEAD(DEK, plaintextJson, associatedData = entryId ‖ revision ‖ keyVersion)`.
Plaintext metadata (needed for sync/order): id, entry_date, created/updated timestamps, revision, key_version. Body, title, mood, font, word count are encrypted.

### Lifecycle
```mermaid
flowchart TD
  S[Setup] --> G[Generate DEK]
  G --> P[Argon2id passphrase → wrap DEK]
  G --> R[Recovery key → wrap DEK]
  G --> K[Keystore key → wrap DEK locally]
  P & R --> U[Upload diary_keyring (wrapped only)]
  N[New device] --> D[Download keyring] --> E[Enter passphrase or recovery key] --> K
  B[Biometric enrollment changed] --> I[DeviceKEK invalidated] --> E
  C[Change passphrase] --> C1[Unwrap DEK] --> C2[Re-wrap with new PassKEK, same DEK] --> U
  RT[Rotate key] --> RT1[New DEK v+1] --> RT2[Background re-encrypt all entries] --> U
```
- Unlock: biometric prompt → DeviceKEK unwraps DEK into memory; DEK zeroed on lock.
- Auto-lock: on `ON_STOP` after grace (default 1 min, options: immediately / 1 / 5 / 15 min).
- ~~Lose passphrase **and** recovery key → diary unrecoverable.~~ Superseded 2026-12-09 by §5a.

### 5a. Account recovery (owner decision 2026-12-09)
- After any unlock the app sends the DEK once to Edge Function `diary-escrow` (`store`). The function encrypts it with a random per-user key (AES-256-GCM, aad = user id) into `public.diary_escrow` (RLS on, no policies; service role only; `on delete cascade` with the account).
- Forgot passphrase → app re-signs in with the account password → `recover` returns the DEK only if the JWT `amr` shows a password/OTP sign-in in the last 10 minutes → app checks the key opens an entry → user sets a new passphrase (same DEK re-wrapped).
- Fingerprint unlock is offered right after setup. Recovery-key screens are hidden (code kept, commented out); old recovery keys still unwrap.
- **Trade-off accepted:** the diary is no longer zero-knowledge to whoever controls the Supabase project (service role + `diary_escrow`). Other users, the publishable key and the app API still cannot read it; at rest it stays ciphertext.

## 6. Local data at rest
Android FBE for app storage. Field-level encryption for diary only (ADR-0003). No SQLCipher in V1.

## 7. Platform hardening
- `FLAG_SECURE` on diary activity windows + app switcher thumbnail hidden for diary.
- Exported components: launcher activity, share target (text only), boot/time receivers (system-protected broadcasts), notification action receiver **not exported**.
- `PendingIntent.FLAG_IMMUTABLE` everywhere.
- Network security config: no cleartext; certificate pinning **not used** (Supabase rotates certs; pin breakage would brick sync) — documented trade-off.
- Release: R8 full mode, debug screens stripped, `QLog` no content, no `WebView`.

## 8. Secrets
| Secret | Where |
|---|---|
| Supabase URL + anon key | `local.properties` → BuildConfig (public by design; RLS protects data) |
| Supabase service-role key | Edge Function env only |
| Gemini API key | Edge Function secret only |
| Release keystore | Owner's machine only; never committed |

## 9. Compliance
In-app export (JSON + Markdown; diary exported decrypted only when unlocked, with warning), in-app account deletion, privacy policy draft + Play Data Safety in Phase 9.
