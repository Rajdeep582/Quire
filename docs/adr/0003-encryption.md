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
