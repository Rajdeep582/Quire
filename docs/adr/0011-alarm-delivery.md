# ADR-0011: Alarm delivery and ringing

Status: **Accepted** (2026-12-08, Phase 6.4) · Roles: Android Architect · Resolves spike S1

## Decision
| Concern | Choice |
|---|---|
| Scheduling | Single `ReminderScheduler.reconcile()` diffing a desired set (rolling 7 days, ≤ 300) against a `scheduled_alarm` ledger; triggered by data changes (debounced), fires, boot/time/zone/package events, permission changes and a 12-hour WorkManager tick |
| Fire payload | Title/body/mode travel in the PendingIntent, so a fire needs no database (works in direct boot and with the process dead) |
| Alarm mode | `setAlarmClock`; `RingingService` foreground service plays the alarm stream (`USAGE_ALARM`) with vibration and a full-screen intent to `AlarmRingActivity`; auto-stop after 10 min → missed-alarm notification |
| FGS type | `systemExempted` (permitted for apps holding exact-alarm permission), fallback `mediaPlayback`, final fallback heads-up notification |
| Direct boot | Alarm-mode entries mirrored to device-protected storage and re-armed on `LOCKED_BOOT_COMPLETED` |
| Snooze | Device-local ledger entry (`snooze` kind), never synced |

## Consequences
Play Console needs exact-alarm, full-screen-intent and FGS-type declarations. OEM background killers are mitigated only by the Reliability Check guidance.
