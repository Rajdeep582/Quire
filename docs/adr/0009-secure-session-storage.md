# ADR-0009: Secure storage of session tokens and local secrets

Status: **Accepted** · Date: 2026-12-08 · Roles: Security Engineer

## Context
`androidx.security:security-crypto` (EncryptedSharedPreferences / EncryptedFile / MasterKey) is deprecated as of 1.1.0-alpha07 (April 2025); Google points to Keystore-generated keys instead.

## Decision
Use **Tink** (`tink-android`) AEAD with a keyset wrapped by an Android Keystore master key (`AndroidKeysetManager`), storing encrypted values in a dedicated DataStore file. Used for the Supabase session and the diary local key cache metadata. Diary DEK unwrapping additionally requires biometric/device-credential-bound Keystore key (ADR-0003).

## Consequences
One crypto library (Tink) for both session and diary. No dependency on a deprecated or community-forked library.
