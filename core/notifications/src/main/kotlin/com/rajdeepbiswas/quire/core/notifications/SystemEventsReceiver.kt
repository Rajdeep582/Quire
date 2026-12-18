package com.rajdeepbiswas.quire.core.notifications

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Boot, app update, time/zone change, exact-alarm permission change → reconcile. */
@AndroidEntryPoint
class SystemEventsReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: dagger.Lazy<ReminderScheduler>
    @Inject lateinit var mirror: DirectBootMirror
    @Inject lateinit var gateway: AlarmGateway
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> {
                // DB is locked: re-arm alarm-mode entries from the device-protected mirror only.
                val now = System.currentTimeMillis()
                mirror.read().filter { it.fireAt > now }.forEach {
                    gateway.schedule(Fire(it.key, it.kind, it.ownerId, it.fireAt, DeliveryMode.Alarm, it.title, it.body), it.requestCode)
                }
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_DATE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            -> {
                if (!context.getSystemService(UserManager::class.java).isUserUnlocked) return
                val pending = goAsync()
                scope.launch {
                    try {
                        // Time/zone/boot moves preserve device-local future snoozes while rebuilding schedules.
                        scheduler.get().rearmSystemChange(
                            reason = intent.action ?: "system",
                            forceRearm = intent.action != Intent.ACTION_DATE_CHANGED,
                        )
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
