package com.rajdeepbiswas.quire.core.ui

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

/** Human labels for dates, times and reminder offsets. */
object Format {
    private val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    private val dayMonth = DateTimeFormatter.ofPattern("EEE d MMM")
    private val full = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy")

    fun time(t: LocalTime): String = t.format(time)
    fun fullDate(d: LocalDate): String = d.format(full)

    fun day(d: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, d)) {
        0L -> "Today"
        1L -> "Tomorrow"
        -1L -> "Yesterday"
        in 2..6 -> d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
        else -> d.format(dayMonth) + if (d.year != today.year) " ${d.year}" else ""
    }

    fun due(date: LocalDate?, t: LocalTime?, today: LocalDate): String? {
        if (date == null) return null
        return day(date, today) + (t?.let { " · " + time(it) } ?: "")
    }

    fun offset(minutes: Int): String = when {
        minutes == 0 -> "At time"
        minutes % 1440 == 0 -> (minutes / 1440).let { if (it == 1) "1 day before" else "$it days before" }
        minutes % 60 == 0 -> (minutes / 60).let { if (it == 1) "1 hour before" else "$it hours before" }
        else -> "$minutes min before"
    }

    fun offsets(list: List<Int>): String = when {
        list.isEmpty() -> "None"
        list.size == 1 -> offset(list.first())
        else -> "${list.size} reminders"
    }
}
