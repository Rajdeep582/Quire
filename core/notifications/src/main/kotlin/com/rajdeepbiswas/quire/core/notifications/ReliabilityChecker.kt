package com.rajdeepbiswas.quire.core.notifications

import androidx.core.net.toUri
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.rajdeepbiswas.quire.core.common.NotificationChannelIds
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Settings › Reliability check (docs/04-reminders.md §8). */
class ReliabilityChecker @Inject constructor(@ApplicationContext private val context: Context) {
    enum class Id { Notifications, ExactAlarms, FullScreen, Battery, AlarmDnd, Oem }

    data class Check(val id: Id, val ok: Boolean, val title: String, val detail: String, val fix: Intent?)

    fun run(): List<Check> {
        val nm = context.getSystemService(NotificationManager::class.java)
        val am = context.getSystemService(AlarmManager::class.java)
        val pm = context.getSystemService(PowerManager::class.java)
        val pkg = "package:${context.packageName}".toUri()
        val appNotif = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        val fsiOk = if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true
        val alarmChannel = nm.getNotificationChannel(NotificationChannelIds.ALARMS)
        val oem = Build.MANUFACTURER.lowercase()
        val aggressive = listOf("xiaomi", "redmi", "poco", "samsung", "oneplus", "oppo", "realme", "vivo", "huawei", "honor")
            .firstOrNull { oem.contains(it) }
        val exactOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        return buildList {
            add(Check(Id.Notifications, nm.areNotificationsEnabled(), "Notifications", if (nm.areNotificationsEnabled()) "Allowed" else "Blocked — reminders can't appear", appNotif))
            add(
                Check(
                    Id.ExactAlarms, exactOk, "Exact alarms",
                    if (exactOk) "On time" else "Reminders may be up to 10 min late",
                    // The exact-alarm permission screen exists from Android 12; before that it's always on.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg) else appNotif,
                ),
            )
            add(
                Check(
                    Id.FullScreen, fsiOk, "Full-screen alarms", if (fsiOk) "Alarms can take over the lock screen" else "Alarms show as a banner only",
                    if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg) else null,
                ),
            )
            val battery = pm.isIgnoringBatteryOptimizations(context.packageName)
            add(
                Check(
                    Id.Battery, battery, "Battery optimisation",
                    if (battery) "Unrestricted" else "Optimised — usually fine; set Unrestricted if reminders arrive late",
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                ),
            )
            val dnd = alarmChannel?.canBypassDnd() == true
            add(Check(Id.AlarmDnd, dnd, "Alarms during Do Not Disturb", if (dnd) "Alarms ring in DND" else "Alarms may be silenced by DND", Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).putExtra(Settings.EXTRA_CHANNEL_ID, NotificationChannelIds.ALARMS)))
            if (aggressive != null) {
                add(Check(Id.Oem, false, "${Build.MANUFACTURER} background limits", OEM_TIPS[aggressive] ?: OEM_TIPS.getValue("samsung"), Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg)))
            }
        }
    }

    private companion object {
        val OEM_TIPS = mapOf(
            "xiaomi" to "Settings › Apps › Quire › Autostart on, Battery saver › No restrictions",
            "redmi" to "Settings › Apps › Quire › Autostart on, Battery saver › No restrictions",
            "poco" to "Settings › Apps › Quire › Autostart on, Battery saver › No restrictions",
            "samsung" to "Settings › Battery › Background usage limits › Never sleeping apps › add Quire",
            "oneplus" to "Settings › Battery › Battery optimisation › Quire › Don't optimise",
            "oppo" to "Settings › Battery › Quire › Allow background activity and auto launch",
            "realme" to "Settings › Battery › Quire › Allow background activity and auto launch",
            "vivo" to "Settings › Battery › Background power consumption › Quire › Allow",
            "huawei" to "Settings › Battery › App launch › Quire › Manage manually (all on)",
            "honor" to "Settings › Battery › App launch › Quire › Manage manually (all on)",
        )
    }
}
