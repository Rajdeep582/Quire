package com.rajdeepbiswas.quire.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import com.rajdeepbiswas.quire.core.common.NotificationChannelIds

/** Creates all channels (idempotent). Settings per docs/04-reminders.md §5. */
object NotificationChannels {
    fun ensure(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val channels = listOf(
            NotificationChannel(NotificationChannelIds.TASK_REMINDERS, context.getString(R.string.channel_task_reminders), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(NotificationChannelIds.EVENT_REMINDERS, context.getString(R.string.channel_event_reminders), NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(NotificationChannelIds.ALARMS, context.getString(R.string.channel_alarms), NotificationManager.IMPORTANCE_HIGH).apply {
                setBypassDnd(true)
                // Sound is played by the ringing service on the alarm stream; the channel stays silent.
                setSound(null, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                enableVibration(false)
            },
            NotificationChannel(NotificationChannelIds.DAILY_BRIEF, context.getString(R.string.channel_daily_brief), NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
            },
            NotificationChannel(NotificationChannelIds.SYNC_SYSTEM, context.getString(R.string.channel_sync), NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
            },
        )
        manager.createNotificationChannels(channels)
    }
}
