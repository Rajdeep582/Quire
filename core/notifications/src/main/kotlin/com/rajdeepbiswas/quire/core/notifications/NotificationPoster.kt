package com.rajdeepbiswas.quire.core.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.NotificationChannelIds
import com.rajdeepbiswas.quire.core.data.repository.EventRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.domain.TaskGrouping
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject
import javax.inject.Singleton

/** Builds and posts reminder notifications with actions (docs/04-reminders.md §6). */
@Singleton
class NotificationPoster @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tasks: TaskRepository,
    private val events: EventRepository,
    private val clock: Clock,
) {
    private val nm = context.getSystemService(NotificationManager::class.java)

    fun notificationId(fire: Fire) = (fire.kind.stored + fire.ownerId).hashCode()

    fun post(fire: Fire) {
        if (fire.kind == Fire.Kind.Brief) return
        val kind = if (fire.kind == Fire.Kind.Snooze) snoozedKind(fire.ownerId) else fire.kind
        val owner = fire.ownerId.substringAfter(':')
        val channel = if (kind == Fire.Kind.EventReminder) NotificationChannelIds.EVENT_REMINDERS else NotificationChannelIds.TASK_REMINDERS
        val id = notificationId(fire.copy(kind = kind, ownerId = owner))
        val builder = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_quire)
            .setContentTitle(fire.title)
            .setContentText(fire.body)
            .setCategory(if (kind == Fire.Kind.EventReminder) NotificationCompat.CATEGORY_EVENT else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setWhen(fire.fireAt)
            .setContentIntent(activity(id, Intents.open(context, kind, owner)))
        if (kind == Fire.Kind.TaskReminder) {
            builder.addAction(0, context.getString(R.string.action_done), action(id, NotificationActionReceiver.done(context, owner, id)))
        }
        builder.addAction(0, context.getString(R.string.action_snooze_15), action(id + 1, NotificationActionReceiver.snooze(context, kind, owner, fire.title, fire.body, 15, id)))
        builder.addAction(0, context.getString(R.string.action_snooze_60), action(id + 2, NotificationActionReceiver.snooze(context, kind, owner, fire.title, fire.body, 60, id)))
        runCatching { nm.notify(id, builder.build()) }
    }

    /** Rule-based morning summary (no AI unless enabled — the brief text is local). */
    suspend fun postBrief() {
        val zone = clock.zone()
        val now = Instant.ofEpochMilli(clock.nowMillis()).atZone(zone)
        val today = now.toLocalDate()
        val grouped = TaskGrouping.group(tasks.observeTasks().first(), now.toLocalDateTime())
        val occ = events.occurrences(today, today, zone).filter { !it.allDay || it.date <= today }
        val first = occ.firstOrNull { !it.allDay && it.start != null && it.start!!.isAfter(now) }
        val fmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        val text = buildList {
            add(plural(grouped.today.size, "task") + " today")
            if (grouped.overdue.isNotEmpty()) add("${grouped.overdue.size} overdue")
            add(plural(occ.size, "event"))
            first?.let { add("first: ${it.title} at ${it.start!!.format(fmt)}") }
        }.joinToString(" · ")
        val n = NotificationCompat.Builder(context, NotificationChannelIds.DAILY_BRIEF)
            .setSmallIcon(R.drawable.ic_stat_quire)
            .setContentTitle(context.getString(R.string.brief_title, today.format(DateTimeFormatter.ofPattern("EEEE d MMM"))))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(activity(BRIEF_ID, Intents.open(context, "home")))
            .build()
        runCatching { nm.notify(BRIEF_ID, n) }
    }

    fun missedAlarm(fire: Fire) {
        val n = NotificationCompat.Builder(context, NotificationChannelIds.ALARMS)
            .setSmallIcon(R.drawable.ic_stat_quire)
            .setContentTitle(context.getString(R.string.missed_alarm))
            .setContentText(fire.title + " · " + fire.body)
            .setAutoCancel(true)
            .setContentIntent(activity(fire.key.hashCode(), Intents.open(context, fire.kind, fire.ownerId)))
            .build()
        runCatching { nm.notify(fire.key.hashCode(), n) }
    }

    fun cancel(id: Int) = nm.cancel(id)

    private fun plural(n: Int, word: String) = "$n $word" + if (n == 1) "" else "s"

    private fun snoozedKind(owner: String) = when {
        owner.startsWith("event:") -> Fire.Kind.EventReminder
        else -> Fire.Kind.TaskReminder
    }

    private fun activity(code: Int, intent: android.content.Intent) =
        PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun action(code: Int, intent: android.content.Intent) =
        PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    companion object {
        const val BRIEF_ID = 7001
    }
}
