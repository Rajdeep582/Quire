# 04 — Reminders & Alarms Architecture

Status: **Draft** · Date: 2026-12-08 · Roles: Android Architect (lead), Sync Engineer, QA
Critical subsystem (pillar P3). A missed reminder is a critical defect.

## 1. Components (`core:notifications`)
| Component | Role |
|---|---|
| `ReminderScheduler` | Single entry point. `reconcile(reason)` computes desired alarms from DB and diffs against the `scheduled_alarm` ledger. Idempotent, mutex-guarded. |
| `OccurrenceResolver` (`core:domain`) | Expands tasks/events/alarms into concrete fire instants within the window (RRULE, overrides, floating vs zoned time, all-day 09:00 default). |
| `AlarmManagerGateway` | Thin wrapper over `AlarmManager` (testable fake). |
| `ReminderReceiver` | Fires notification-mode reminders; posts notification; schedules next occurrence. |
| `AlarmFireReceiver` | Fires alarm-mode reminders + standalone alarms; starts `RingingService`. |
| `RingingService` | Foreground service: alarm audio stream (`USAGE_ALARM`), vibration, wake; posts full-screen-intent notification → `AlarmRingActivity`. Auto-stop after 10 min → missed-alarm notification. |
| `AlarmRingActivity` | Shows over lock screen (`setShowWhenLocked`, `setTurnScreenOn`), Snooze / slide-to-Dismiss. |
| `NotificationActionReceiver` | Done / Snooze / Reschedule / Dismiss; works with process dead (`goAsync()` + Room write + outbox + reconcile). |
| `SystemEventsReceiver` | `BOOT_COMPLETED`, `LOCKED_BOOT_COMPLETED`*, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`, `DATE_CHANGED`*, `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` → reconcile |
| `ChannelRegistry` | Creates channels at startup (idempotent) |

*`LOCKED_BOOT_COMPLETED`: only alarms (standalone + alarm-mode) are kept in a tiny device-protected-storage mirror so they ring before first unlock; DB is credential-encrypted and unavailable until unlock. `DATE_CHANGED` is not delivered reliably → also schedule an inexact midnight tick for Home regrouping.

## 2. Scheduling API per mode
| Mode | API | Doze | Permission |
|---|---|---|---|
| Alarm (alarm-mode reminder, standalone alarm) | `setAlarmClock(AlarmClockInfo(fireAt, showIntent), operation)` | Exempt, shows status-bar alarm icon | `USE_EXACT_ALARM` (calendar/alarm app) |
| Notification (exact) | `setExactAndAllowWhileIdle` | Fires in Doze (rate-limited by OS) | same |
| Notification (fallback if exact not allowed) | `setWindow(fireAt, 10 min)` | Inexact | none — UI states "may be up to 10 min late" |
| Daily brief | `setWindow(07:30, 15 min)` | Inexact OK | none |

`canScheduleExactAlarms()` checked before every exact call; fallback path is automatic.

## 3. Reconciliation algorithm
```
reconcile(reason):
  lock mutex
  window = [now - 1 min, now + 7 days]      // rolling
  desired = OccurrenceResolver.fireTimes(window)          // reminders of open tasks + events + enabled alarms
            take next 2 occurrences per recurring series even if beyond window
  current = ledger.all()
  for c in current - desired: gateway.cancel(c.requestCode); ledger.delete(c)
  for d in desired - current: gateway.schedule(d); ledger.insert(d)
  for d in changed(mode or fireAt): reschedule
  schedule housekeeping tick at min(window end, next midnight)
```
- `requestCode` = stable 31-bit hash of (`kind`, `owner_id`, `reminder_id`, `fire_at`) with collision check against ledger.
- Called on: app start, any repository write touching tasks/events/reminders/alarms/settings, sync pull with relevant rows, every system event in §1, exact-permission grant, sign-in/restore, after each fire (roll forward).
- Completed/deleted items drop out of `desired` → cancelled automatically.

## 4. Delivery mode resolution
`reminder.mode ?: owner.delivery_mode ?: settings.defaultMode` (global default: Notification).

## 5. Channels
| ID | Name | Importance | Sound |
|---|---|---|---|
| `task_reminders` | Task reminders | HIGH | default |
| `event_reminders` | Event reminders | HIGH | default |
| `alarms` | Alarms | HIGH, category ALARM, bypass DnD request shown in Reliability Check | alarm (played by service, channel silent) |
| `daily_brief` | Daily brief | DEFAULT | none |
| `sync_system` | Sync & system | LOW | none |

## 6. Notification content & actions
- Task: title, time, list; actions **Done**, **Snooze** (+15 min / +1 h / Tomorrow 09:00 via action sheet notification), **Open**.
- Event: title, time range, location; actions **Snooze**, **Open**.
- Alarm: full-screen; actions **Snooze N min**, **Dismiss**.
- Diary never appears in notifications.
- Snooze creates a one-off `snooze` ledger entry (not synced; device-local) so it does not fan out to other devices.

## 7. Foreground service type for ringing
Android 14+ requires a declared FGS type. **Candidate: `systemExempted`** (documented for apps holding exact-alarm permission that continue alarms in the background); fallback candidate `mediaPlayback`. Final choice verified on device in spike S1 and declared in Play Console.

## 8. Reliability Check (Settings)
| Check | Status source | Fix |
|---|---|---|
| Notifications allowed | `NotificationManagerCompat.areNotificationsEnabled()` + `POST_NOTIFICATIONS` | runtime request / channel settings |
| Exact alarms | `canScheduleExactAlarms()` | `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` |
| Full-screen alarms | `canUseFullScreenIntent()` | `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` |
| Battery optimisation | `isIgnoringBatteryOptimizations()` | settings screen with rationale (not the direct request, to stay within Play policy) |
| OEM auto-start / background | manufacturer detection | static guides for Xiaomi/HyperOS, Samsung, OnePlus/Oppo/Realme, Vivo |
| Alarms channel DnD bypass | channel `canBypassDnd()` | channel settings |

## 9. Test matrix (Phase 6.4 / 7)
| Case | Method |
|---|---|
| Fire on time in Doze | `adb shell dumpsys deviceidle force-idle`, both modes |
| App standby buckets (rare/restricted) | `adb shell am set-standby-bucket` |
| Reboot (before + after unlock) | real device |
| Time zone change / manual time change | settings + receiver |
| DST boundary | unit (resolver) + device with zone near transition |
| Exact permission revoked | fallback inexact + UI warning |
| FSI denied | heads-up + ongoing ring |
| App force-stopped | documented platform limit: alarms cancelled until next launch; Reliability Check warns |
| App update | `MY_PACKAGE_REPLACED` reconcile |
| Notification actions with process dead | kill via `am kill`, tap action, verify DB + sync |
| Device | **Emulator on owner's PC** (Pixel profile, API 36 + API 37, Google Play image). No physical phone (owner decision 2026-12-08) |
| OEM battery killers (Xiaomi, Samsung…) | **Not testable on emulator** → residual risk; mitigated by Reliability Check OEM guides |
Unit coverage ≥ 80 % for resolver + reconcile (fake gateway + fake clock).
