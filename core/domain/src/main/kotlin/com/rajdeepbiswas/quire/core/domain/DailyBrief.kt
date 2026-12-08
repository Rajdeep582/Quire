package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.model.TaskPriority
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Rule-based daily brief (no AI): 2–3 calm sentences about today (docs/02-prd.md H-05). */
object DailyBrief {
    private val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

    fun compose(now: ZonedDateTime, grouped: GroupedTasks, todayEvents: List<EventOccurrence>): String {
        val parts = mutableListOf<String>()
        val timed = todayEvents.filter { !it.allDay && it.start != null }
        val upcoming = timed.filter { it.end?.isAfter(now) ?: it.start!!.isAfter(now) }
        val tasksLeft = grouped.today.size
        parts += when {
            tasksLeft == 0 && upcoming.isEmpty() -> "Nothing scheduled for the rest of today."
            tasksLeft == 0 -> "No tasks due today and ${count(upcoming.size, "event")} ahead."
            upcoming.isEmpty() -> "${count(tasksLeft, "task")} due today and no more events."
            else -> "${count(tasksLeft, "task")} due today and ${count(upcoming.size, "event")} ahead."
        }
        upcoming.firstOrNull()?.let { e ->
            val mins = Duration.between(now, e.start).toMinutes()
            parts += if (mins in 0..90) "${e.title} starts in $mins min." else "Next up: ${e.title} at ${e.start!!.toLocalTime().format(time)}."
        }
        val top = (grouped.overdue + grouped.today).filter { it.priority == TaskPriority.P1 }
        if (top.isNotEmpty()) parts += "Top priority: ${top.first().title}."
        if (grouped.overdue.isNotEmpty()) parts += "${count(grouped.overdue.size, "task")} overdue — reschedule or let go."
        return parts.take(3).joinToString(" ")
    }

    /** First timed event still ahead today, or null. */
    fun next(now: ZonedDateTime, events: List<EventOccurrence>): EventOccurrence? =
        events.filter { !it.allDay && it.start != null && it.start!!.isAfter(now) }.minByOrNull { it.start!! }

    private fun count(n: Int, word: String) = "$n $word" + if (n == 1) "" else "s"

}
