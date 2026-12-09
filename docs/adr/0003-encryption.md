# ADR-0003: Diary encryption and local data at rest

Status: **Accepted** (2026-12-08, Phase 4) · Roles: Security Engineer, Android Architect

## Decision
| Layer | Choice |
|---|---|
| Content cipher | Random 256-bit **DEK**; AES-256-GCM via **Tink** AEAD; associated data = entry ID + revision |
| Cross-device recovery | DEK wrapped by key from **Argon2id(passphrase)**; library chosen by spike S4 (lazysodium-android vs. Bouncy Castle) |
| Recovery key | Random high-entropy key shown once at setup; second wrap of DEK |
| Local cache | DEK wrapped by Android Keystore AES key requiring biometric/device credential (`BIOMETRIC_STRONG or DEVICE_CREDENTIAL`) |
| Server | Stores only ciphertext, wrapped DEKs, salts, KDF params, IDs, timestamps, revision |
| Rest of DB | Android file-based encryption + no backup of DB/keys. **No SQLCipher in V1** (Room 3 driver compatibility unverified; revisit via ADR) |
| Screens | `FLAG_SECURE` on all diary screens; diary hidden from notifications, widgets, search when locked |

## Consequences
Lose passphrase **and** recovery key = diary unrecoverable (accepted by default; confirm). Passphrase change = re-wrap DEK only. Key rotation = new DEK + background re-encrypt.

## Amendment (2026-12-08, Phase 6.6 — spikes S4/S5 resolved)
| Item | Final |
|---|---|
| Content cipher | AES-256-GCM via JCA (`javax.crypto`) with a raw 256-bit DEK; random 96-bit IV per write. Tink stays for the session store. Reason: the DEK must be wrapped by three different KEKs (passphrase, recovery, Keystore) and exported raw — simpler and auditable with JCA. |
| Associated data | `entry id ‖ key version` (revision removed: the server bumps revision on every accepted write, which would make ciphertext undecryptable). Server conflict copies keep the original id as AAD; the client falls back to `conflict_of`. |
| Argon2id | Bouncy Castle `bcprov-jdk18on` 1.87, m = 64 MiB, t = 3, p = 1 (params stored per keyring for future tuning) |
| Recovery key | 128-bit, shown once as 26 Base32 chars in groups of 4; KEK = HKDF-SHA256 |
| Device unlock | Keystore AES-GCM key, `setUserAuthenticationParameters(0, BIOMETRIC_STRONG or DEVICE_CREDENTIAL)`, invalidated on enrolment change; only offered when the device has a screen lock |


## Amendment 2 (2026-12-09): account recovery
Owner asked that a forgotten passphrase never loses entries. Decision: server-side escrow of the DEK via Edge Function `diary-escrow`, released only after a fresh account-password sign-in (JWT `amr` ≤ 10 min). Recovery-key UI hidden (code kept). Consequence: project owner could technically decrypt diaries; accepted for a personal app. See docs/04-security.md §5a.
