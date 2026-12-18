package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.Alarm
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.model.Reminder
import com.rajdeepbiswas.quire.core.model.Task
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** One thing that must ring or notify at [fireAt] (docs/04-reminders.md §3). */
data class Fire(
    val key: String,
    val kind: Kind,
    val ownerId: String,
    val fireAt: Long,
    val mode: DeliveryMode,
    val title: String,
    val body: String,
) {
    enum class Kind(val stored: String) { TaskReminder("task_reminder"), EventReminder("event_reminder"), Alarm("alarm"), Snooze("snooze"), Brief("brief") }
}

/** Expands tasks, event occurrences and alarms into concrete fire instants inside a window. */
object OccurrenceResolver {
    /** All-day items notify at this local time (minus offset). */
    val ALL_DAY_TIME: LocalTime = LocalTime.of(9, 0)
    const val MAX_SCHEDULED = 300
    private val timeFmt = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    private val dateFmt = DateTimeFormatter.ofPattern("EEE d MMM")

    fun resolve(
        tasks: List<Task>,
        taskReminders: Map<String, List<Reminder>>,
        events: List<EventOccurrence>,
        eventReminders: Map<String, List<Reminder>>,
        eventModes: Map<String, DeliveryMode?>,
        alarms: List<Alarm>,
        defaultMode: DeliveryMode,
        now: ZonedDateTime,
        windowEnd: ZonedDateTime,
        zone: ZoneId = now.zone,
    ): List<Fire> {
        val from = now.toInstant().toEpochMilli() + 1
        val to = windowEnd.toInstant().toEpochMilli()
        val out = ArrayList<Fire>()

        for (t in tasks) {
            if (t.isDone) continue
            val due = t.dueDate ?: continue
            val base = LocalDateTime.of(due, t.dueTime ?: ALL_DAY_TIME).atZone(zone)
            for (r in taskReminders[t.id].orEmpty()) {
                val at = r.absoluteUtcMillis ?: base.minusMinutes((r.offsetMin ?: 0).toLong()).toInstant().toEpochMilli()
                if (at !in from..to) continue
                val whenText = if (t.dueTime != null) base.format(timeFmt) else "Today"
                out += Fire(
                    key = "t:${r.id}:${due.toEpochDay()}", kind = Fire.Kind.TaskReminder, ownerId = t.id, fireAt = at,
                    mode = r.mode ?: t.deliveryMode ?: defaultMode, title = t.title,
                    body = if (base.toLocalDate() == now.toLocalDate()) "Due $whenText" else "Due ${base.format(dateFmt)}" + (t.dueTime?.let { " · ${base.format(timeFmt)}" } ?: ""),
                )
            }
        }

        for (o in events) {
            val start = o.start ?: LocalDateTime.of(o.date, ALL_DAY_TIME).atZone(zone)
            for (r in eventReminders[o.eventId].orEmpty()) {
                val at = start.minusMinutes((r.offsetMin ?: 0).toLong()).toInstant().toEpochMilli()
                if (at !in from..to) continue
                val time = if (o.allDay) "All day" else "${o.start!!.withZoneSameInstant(zone).format(timeFmt)}–${o.end?.withZoneSameInstant(zone)?.format(timeFmt) ?: ""}"
                out += Fire(
                    key = "e:${r.id}:${o.originalStart}", kind = Fire.Kind.EventReminder, ownerId = o.eventId, fireAt = at,
                    mode = r.mode ?: eventModes[o.eventId] ?: defaultMode, title = o.title,
                    body = listOfNotNull(time, o.location).joinToString(" · "),
                )
            }
        }

        for (a in alarms) {
            val next = nextAlarm(a, now) ?: continue
            out += Fire(
                key = "a:${a.id}:${next.toInstant().toEpochMilli()}", kind = Fire.Kind.Alarm, ownerId = a.id,
                fireAt = next.toInstant().toEpochMilli(), mode = DeliveryMode.Alarm,
                title = a.label.ifBlank { "Alarm" }, body = next.format(timeFmt),
            )
        }
        // "Both" = ring and notify: two independent fires at the same instant.
        val expanded = out.flatMap { f ->
            if (f.mode == DeliveryMode.Both) {
                listOf(f.copy(key = f.key + "#a", mode = DeliveryMode.Alarm), f.copy(key = f.key + "#n", mode = DeliveryMode.Notification))
            } else {
                listOf(f)
            }
        }
        return expanded.sortedBy { it.fireAt }.take(MAX_SCHEDULED)
    }

    /** Next ring strictly after [after], honouring repeat days and skip-next. One-shot when no days. */
    fun nextAlarm(alarm: Alarm, after: ZonedDateTime): ZonedDateTime? {
        if (!alarm.enabled) return null
        val horizon = if (alarm.days.isEmpty()) 1 else 15
        for (i in 0..horizon) {
            val date = after.toLocalDate().plusDays(i.toLong())
            if (alarm.days.isNotEmpty() && date.dayOfWeek !in alarm.days) continue
            if (alarm.skipNextDate == date) continue
            val at = LocalDateTime.of(date, alarm.time).atZone(after.zone)
            if (at.isAfter(after)) return at
        }
        return null
    }

    /** Stable positive 31-bit request code for a fire key. */
    fun requestCode(key: String): Int = key.hashCode() and 0x7fffffff
}
