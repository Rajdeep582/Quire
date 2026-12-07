# 01 — Research and Feasibility (Phase 1)

Status: **Approved 2026-12-07** (owner: full freedom; backend A, minSdk 30) · Date: 2026-12-07
Roles: Android Architect, Backend Architect, Sync Engineer, Security Engineer, AI Specialist, QA.

## 0. Owner input and defaults applied

Owner said "go ahead" without answering Q1–Q15. Defaults applied (change any at this gate):

| Q | Default taken |
|---|---|
| Q1 Backend | Best fit wins; Atlas evaluated as first-class candidate |
| Q2 Release | Design to be **Play-policy compliant** (costs nothing; keeps option open) |
| Q3 Device | Unknown → spikes listed with pass criteria, run once device is known |
| Q4 Account | **Sign-in required** (owner wants cloud copy so uninstall loses nothing); no local-only mode |
| Q5 Sign-in | Email/password + Google via Credential Manager |
| Q6 Multi-device | Yes (sync designed for ≥2 devices) |
| Q7 minSdk | **30** proposed (see §3) |
| Q8 Diary loss | Accepted: lose passphrase + recovery key = unrecoverable |
| Q9 DB at rest | Field-level diary encryption + Android FBE (see ADR-0003) |
| Q10 Cloud AI | Allowed for non-diary data, opt-in, with disclosure (see §6) |
| Q11 GCal import | Backlog (V1.x) |
| Q12 Accent | Phase 3 proposes 3 options |
| Q13 Name | Phase 2 proposes 3–5 |
| Q14 Git | Done: repo initialised, local commits only |
| Q15 Locale | DD/MM/YYYY default, week starts Monday, both user-changeable |

---

## 1. Toolchain and library versions (verified 2026-12-07)

| Component | Latest stable found | Source | Recommendation |
|---|---|---|---|
| Kotlin | 2.5.0 (released 2026-12-02); 2.4.21 (2026-10-08) | kotlinlang.org releases | **2.4.21** at scaffold (AGP 9.6 defaults to KGP 2.4.20; 2.5.0 is 5 days old — move after Hilt/Room/KSP confirm support) |
| AGP | 9.5.0 (Oct 2026) confirmed; docs reference 9.6 | developer.android.com AGP notes | Latest stable at Phase 5 scaffold (≥ 9.2 required by androidx.hilt 1.4 + Compose) |
| AGP built-in Kotlin | `kotlin-android` plugin no longer applied in AGP 9 | AGP 9 notes / community reports | Convention plugins use AGP built-in Kotlin + `kotlin-compose` plugin |
| KSP | Versioning decoupled from Kotlin since KSP 2.3.0 | developer.android.com migrate-to-ksp | Pin latest KSP release compatible with chosen KGP at scaffold |
| Compose BOM | `2026.12.00` | developer.android.com Compose BOM page | Use |
| Room | **Room 3.0.x** stable (`androidx.room3`, 3.0.3 Sep 2026); KSP-only, coroutine-only, Kotlin codegen only, `androidx.sqlite` driver APIs | Room 3 release notes | **Room 3** (new project; no 2.x migration cost) |
| Navigation 3 | Stable line (1.1.x/1.2.0 stable; 1.3.0 alpha). Deep links (`DeepLinkMatcher`) added in 1.2 line | navigation3 release notes | **Navigation 3** latest stable (ADR-0005) |
| Navigation 2 (fallback) | 2.10.2 | androidx versions page | Fallback only |
| androidx.hilt | 1.4.0 (requires AGP ≥ 9.2 with Compose) | hilt release notes | Use |
| Dagger/Hilt | 2.59.x line added AGP 9 support for Hilt Gradle plugin | dagger release notes (via dependabot log) | Pin latest 2.x at scaffold |
| WorkManager | 2.12.0 | androidx versions page | Use |
| Glance | 1.2.0 | androidx versions page | Widgets (if approved) |
| DataStore | 1.3.0 | androidx versions page | Use |
| Lifecycle / Activity / Core | 2.11.1 / 1.13.0 / 1.19.1 | androidx versions page | Use |
| Biometric | 1.4.0 | androidx versions page | Use |
| Credentials (Credential Manager) | 1.6.0 | androidx versions page | Google sign-in |
| Emoji2 | 1.7.0 | androidx versions page | EmojiCompat for diary |
| Benchmark / ProfileInstaller | 1.5.0 / 1.4.1 | androidx versions page | Macrobenchmark + Baseline Profiles |
| Tink (Android) | 1.24.0 | developers.google.com/tink setup | AEAD primitives (ADR-0003) |
| supabase-kt | v3 stable line; v4 is alpha (Ktor 3) | supabase.com Kotlin reference | v3 stable if Supabase chosen; community-maintained |
| PowerSync Kotlin | Room integration **beta**; ≥1.14.1 requires Room 3 | docs.powersync.com | Not V1 (beta violates stable-only rule) |
| Compose Rich Editor | 1.x on Maven Central (1.1.0 seen) | Maven Central | Spike candidate (ADR-0004) |
| RRULE | dmfs `lib-recur` (RFC 5545, rrule/rdate/exdate) — last updated 2024 | GitHub | Spike vs. own Kotlin impl (risk R6) |

## 2. Platform: SDK levels

| Item | Finding |
|---|---|
| Play target requirement | Since 2026-08-31 new apps + updates must target **API 36** (Android 16) |
| Latest platform | **Android 17 = API 37**; AGP 9.1+ supports up to 37.0 |
| Recommendation | `compileSdk 37`, `targetSdk 37` (≥ 36 mandatory) |
| Android 17 items that touch us | Stricter memory limit for notification custom views (alarm notification, widgets); per-app Keystore key cap (irrelevant at our scale); cleartext deprecation plan (we are TLS-only anyway) |

## 3. minSdk proposal: **30 (Android 11)**

| API | Why it matters |
|---|---|
| 30 | `BiometricPrompt` with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` combined (needed for diary key gating with device-credential fallback). Below 30 this combination is not supported (to be confirmed in spike S5). |
| 31 | Exact alarm permission model starts; handled at runtime above min |
| 33 | `POST_NOTIFICATIONS` runtime permission; handled at runtime |
| 34 | Full-screen-intent permission check; handled at runtime |

Trade-off: drops Android 10 and older (premium/high-end target per brief §6.3 makes this acceptable).

## 4. Reminders and alarms — platform + Play policy

| Topic | Finding | Design consequence |
|---|---|---|
| Exact alarms | `SCHEDULE_EXACT_ALARM` denied by default for new installs (Android 14+). **Calendar and alarm-clock apps may declare `USE_EXACT_ALARM`**, granted at install; Play restricts it to qualifying apps | We qualify (calendar + standalone alarm clock). Declare `USE_EXACT_ALARM`; still code the `canScheduleExactAlarms()` path + inexact fallback |
| Alarm-grade | `setAlarmClock()` | Used for alarm-mode reminders + standalone alarms |
| Full-screen intent | Android 14+: FSI default-granted only to apps with **calling or alarm** functionality; Play revokes for others; check with `NotificationManager.canUseFullScreenIntent()`, fix via `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` | Standalone Alarms feature is what qualifies us. Reliability Check shows FSI status + one-tap fix; fallback = heads-up + ongoing ring |
| Foreground services | Android 14+: FGS types must be declared + Play Console declaration | Ringing service type chosen in spike S1 and declared |
| Notification channels | Standard | Task, Event, Alarm, Daily brief, Sync/system |

## 5. Backend options (all verified no-card on free tier)

| Criterion | **A. Supabase + custom sync over Room** | B. Supabase + PowerSync | C. Firebase Spark | D. Atlas Free + Ktor on Render |
|---|---|---|---|---|
| Card needed | No | No (both) | No for Auth + Firestore | No (Atlas), No (Render) |
| Data model fit | Relational Postgres — strong for tasks/events/recurrence/reminders | Same | Document; recurrence/joins awkward | Document; fine but no relational constraints |
| Auth | Built-in (email, Google), refresh-token rotation | Same | Built-in | **Build ourselves** (hashing, JWT, refresh rotation, email verify, reset emails) |
| Per-user isolation | **Postgres RLS on server** | RLS + sync rules | Security rules | **App code only** (no RLS); Atlas App Services rules are EOL |
| Server functions / AI proxy | Edge Functions: 500K invocations/month free | Same | **Cloud Functions require Blaze (billing)** → no secure AI proxy | Ktor endpoints (same host) |
| Sync | We build (outbox + cursor pull) | Managed sync engine, but Room integration **beta** | Firestore offline cache (would compete with Room as source of truth) | We build; Atlas Device Sync **EOL 2025-09-30** |
| Idle behaviour | Project **paused after 7 days of low activity**; resume from dashboard; restorable for 90 days | Supabase pause **+** PowerSync instance deactivated after 1 week | None noted | Render web service **sleeps after 15 min**, ~1 min wake; Atlas may deactivate idle free clusters |
| Free quotas (relevant) | 500 MB DB/project, 5 GB egress, 50K MAU, 2 projects | + 500 MB hosted, 2 GB synced/month, 50 conns | Firestore 1 GiB, 50K reads/day | Atlas free: 100 ops/sec cap; Render: 750 h/month, ephemeral FS |
| Kotlin SDK | supabase-kt (community, mature, Ktor-based) | PowerSync Kotlin (official) | Firebase Android SDK (official) | MongoDB Kotlin driver server-side; our own Ktor API client-side |
| Lock-in | Low (plain Postgres) | Medium | High | Low |
| Owner familiarity | Low | Low | Medium | **High** |
| Build effort | Medium | Low–Medium | Medium | **High** (auth + isolation + sync + AI proxy all hand-built, larger attack surface) |

**Recommendation: A — Supabase + custom offline-first sync over Room 3** (ADR-0001).
- Atlas facts that decide it: Device Sync, Device SDKs, Data API, HTTPS Endpoints reached EOL on 2025-09-30; App Services auth, functions and data-access rules are affected; only Triggers remain. Atlas today = database only.
- Pause mitigation (A): normal daily use keeps the project active. Offline-first means a paused backend never blocks the app; sync resumes after the owner hits "Resume". Optional: scheduled GitHub Actions ping — check Supabase ToS before enabling (open item).
- Fallback path: sync engine talks to a `SyncBackend` interface; D (Atlas + Ktor) stays a documented migration target.

## 6. AI

| Option | Finding | Use |
|---|---|---|
| Gemini API free tier (Google AI Studio key) | No card. **Unpaid tier: Google uses prompts/responses to improve products; human reviewers may read them.** Paid-only if a Cloud billing account is attached (owner has no card) | Non-sensitive features only, opt-in with a plain disclosure. **Never diary.** Called only via Supabase Edge Function (key server-side, per-user rate limit) |
| On-device: ML Kit GenAI (Gemini Nano via AICore) | Feature APIs (summarise, proofread, rewrite) + Prompt API; limited flagship device list (Pixel 9/10, recent Samsung/OnePlus/Xiaomi/OPPO etc.) | Privacy-sensitive features (diary prompts, note summarise) where supported; graceful hide when unsupported |
| Deterministic parsing | Own Kotlin date/NL parser | Quick capture first; AI only for ambiguous input |

Ranked AI candidates → Phase 2 backlog: (1) NL quick capture, (2) daily brief, (3) note → action items, (4) task breakdown, (5) free-slot suggestions (rule-based core), (6) diary prompts on-device only, (7) semantic search — defer.

## 7. Encryption and keys

| Need | Option | Note |
|---|---|---|
| AEAD for diary content | Tink 1.24.0 `AES256_GCM` or JCA `AES/GCM/NoPadding` | Tink preferred (misuse-resistant API) |
| KDF for diary passphrase | Argon2id — not in Tink/JDK. Candidates: lazysodium-android (libsodium native), Bouncy Castle (pure JVM), argon2kt | Spike S4 benchmarks params (target ≥ 64 MiB, t=3) on device |
| Device-bound key cache | Android Keystore AES key, `setUserAuthenticationRequired` + biometric/device credential | Wraps DEK locally |
| DB at rest | SQLCipher vs. field-level + FBE | SQLCipher + Room 3 driver API compatibility unverified → field-level for V1 (ADR-0003) |

## 8. Rich text, calendar UI, recurrence

| Area | Finding | Direction |
|---|---|---|
| Notes / task notes editor | Compose Rich Editor (1.x, KMP, Apache-2.0) supports spans, lists, links, HTML/Markdown I/O | **Own block model** (stored as JSON) + Compose Rich Editor for inline text spans inside blocks — spike S3 |
| Diary editor | Needs page feel + per-entry font, not heavy formatting | Custom `BasicTextField` with own typography; no rich editor needed V1 |
| Calendar month/week/day | Must match custom design system | Custom Compose components (library evaluation in spike S6) |
| RRULE | lib-recur is RFC-complete but stale (2024) | Spike S7: lib-recur vs. own Kotlin expander over `java.time` with RFC test vectors |

## 9. Dev environment (Windows 11, Ryzen 5 7530U, 16 GB, AMD iGPU)

- Gradle: `org.gradle.jvmargs=-Xmx3g`, Kotlin daemon `-Xmx2g`, configuration cache + build cache on, parallel on.
- Prefer physical device over USB/Wi-Fi debugging. Emulator only via Windows Hypervisor Platform (AMD); document setup in Phase 5 if needed.

## 10. Spikes (Phase 1 close — need a physical device; see Q3)

| ID | Spike | Pass criteria |
|---|---|---|
| S1 | `setAlarmClock` + FSI + ringing FGS on real device, Doze forced (`dumpsys deviceidle force-idle`) | Rings on time ±1 s, full-screen on lock screen, snooze/dismiss work, survives reboot |
| S2 | Supabase: auth (email + Google) + RLS round trip from Kotlin | User B cannot read/write user A rows (negative test passes) |
| S3 | Block editor prototype (Compose Rich Editor inside blocks) | Smooth typing at 120 Hz, undo/redo, JSON round trip lossless |
| S4 | Argon2id benchmark (lazysodium vs. BC) | ≤ 1.5 s derive at chosen params on test device |
| S5 | BiometricPrompt `BIOMETRIC_STRONG or DEVICE_CREDENTIAL` + Keystore-bound key | Unlock + key use works; behaviour documented per API level |
| S6 | Month grid + week timeline prototype | No jank on swipe (Macrobenchmark frame timing) |
| S7 | RRULE expansion | Passes RFC 5545 examples + DST boundary cases |

## 11. Sources

All facts above are from the official pages checked on 2026-12-07: kotlinlang.org (releases), developer.android.com (AGP 9.x notes, Compose BOM, Room 3, Navigation 3, androidx versions, Hilt, KSP migration, Android 14 exact alarms, Android 17 behaviour changes, Play target-SDK), source.android.com (FSI limits), support.google.com/googleplay (target API, FGS/FSI requirements), mongodb.com docs (App Services deprecation, Free cluster limits), supabase.com (pricing, pausing, Edge Functions pricing, Kotlin reference), powersync.com (pricing, Room docs), firebase.google.com (pricing plans), render.com (free tier docs), ai.google.dev (Gemini API terms), developers.google.com (ML Kit GenAI, Tink setup), Maven Central / GitHub (Tink, Compose Rich Editor, lib-recur, lazysodium).
