package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.TaskPriority
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * Deterministic natural-language capture (brief §4.2 / BL-1). Recognises dates, times, ranges,
 * repeats, reminders, priority (!1 / p1) and list (#name). Anything left is the title.
 * Example: "Pay rent every 5th 10am remind 1 day before #home !1".
 */
object QuickCaptureParser {
    enum class Kind { Task, Event }

    data class Result(
        val kind: Kind,
        val title: String,
        val date: LocalDate? = null,
        val time: LocalTime? = null,
        val endTime: LocalTime? = null,
        val rrule: RRule? = null,
        val reminderOffsetsMin: List<Int> = emptyList(),
        val priority: TaskPriority = TaskPriority.None,
        val list: String? = null,
        /** 0..1; below ~0.5 the AI fallback may be offered (when enabled). */
        val confidence: Double = 1.0,
    )

    private val WEEKDAYS = mapOf(
        "monday" to DayOfWeek.MONDAY, "mon" to DayOfWeek.MONDAY, "tuesday" to DayOfWeek.TUESDAY, "tue" to DayOfWeek.TUESDAY,
        "tues" to DayOfWeek.TUESDAY, "wednesday" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "thu" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY, "saturday" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY, "sun" to DayOfWeek.SUNDAY,
    )
    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private const val WD = "monday|mon|tuesday|tues|tue|wednesday|wed|thursday|thurs|thu|friday|fri|saturday|sat|sunday|sun"
    private const val TIME = "(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?"

    fun parse(input: String, today: LocalDate): Result {
        var text = " " + input.trim() + " "
        var date: LocalDate? = null
        var time: LocalTime? = null
        var end: LocalTime? = null
        var rrule: RRule? = null
        val reminders = mutableListOf<Int>()
        var priority = TaskPriority.None
        var list: String? = null
        var hits = 0

        fun take(regex: Regex, block: (MatchResult) -> Boolean) {
            val m = regex.find(text) ?: return
            if (block(m)) {
                text = text.removeRange(m.range).let { " " + it.trim() + " " }
                hits++
            }
        }

        // Priority and list
        take(Regex("\\s(?:!|p)([1-3])(?=\\s)", RegexOption.IGNORE_CASE)) { priority = TaskPriority.fromStored(it.groupValues[1].toInt()); true }
        take(Regex("\\s#([\\p{L}\\p{N}_-]+)(?=\\s)")) { list = it.groupValues[1]; true }

        // Reminders: "remind (me) 30 min / 1 hour / 2 days before", "remind at time"
        take(Regex("\\sremind(?: me)?\\s+(\\d+)\\s*(min(?:ute)?s?|m|h(?:ours?)?|hrs?|d(?:ays?)?)\\s+before(?=\\s)", RegexOption.IGNORE_CASE)) {
            val n = it.groupValues[1].toInt()
            val unit = it.groupValues[2].lowercase()
            reminders += when {
                unit.startsWith("h") -> n * 60
                unit.startsWith("d") -> n * 1440
                else -> n
            }
            true
        }
        take(Regex("\\sremind(?!\\s+(?:me\\s+)?to\\b)(?:\\s+me)?(?:\\s+at\\s+time)?(?=\\s)", RegexOption.IGNORE_CASE)) { reminders += 0; true }

        // Repeats
        take(Regex("\\s(?:every|each)\\s+(\\d{1,2})(?:st|nd|rd|th)(?=\\s)", RegexOption.IGNORE_CASE)) {
            val day = it.groupValues[1].toInt()
            if (day !in 1..31) return@take false
            rrule = RRule(RRule.Freq.MONTHLY, byMonthDay = listOf(day))
            date = nextMonthDay(today, day)
            true
        }
        take(Regex("\\s(?:every|each)\\s+((?:(?:$WD)(?:\\s*,\\s*|\\s+and\\s+)?)+)(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
            val days = Regex(WD, RegexOption.IGNORE_CASE).findAll(m.groupValues[1]).map { WEEKDAYS.getValue(it.value.lowercase()) }.distinct().toList()
            rrule = RRule(RRule.Freq.WEEKLY, byDay = days.map { RRule.WeekdayNum(null, it) })
            date = days.map { today.with(TemporalAdjusters.nextOrSame(it)) }.min()
            true
        }
        take(Regex("\\s(?:every|each)\\s+(?:(\\d+)\\s+)?(day|week|month|year|weekday)s?(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
            val n = m.groupValues[1].toIntOrNull() ?: 1
            rrule = when (m.groupValues[2].lowercase()) {
                "day" -> RRule(RRule.Freq.DAILY, interval = n)
                "week" -> RRule(RRule.Freq.WEEKLY, interval = n)
                "month" -> RRule(RRule.Freq.MONTHLY, interval = n)
                "year" -> RRule(RRule.Freq.YEARLY, interval = n)
                else -> RRule(RRule.Freq.WEEKLY, byDay = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY).map { RRule.WeekdayNum(null, it) })
            }
            date = date ?: today
            true
        }
        take(Regex("\\s(daily|weekly|monthly|yearly)(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
            rrule = RRule(
                when (m.groupValues[1].lowercase()) {
                    "daily" -> RRule.Freq.DAILY
                    "weekly" -> RRule.Freq.WEEKLY
                    "monthly" -> RRule.Freq.MONTHLY
                    else -> RRule.Freq.YEARLY
                },
            )
            date = date ?: today
            true
        }

        // Time range "4-5pm", "16:00-17:30", "from 4 to 5pm" (avoid bare numeric ranges like "chapter 4-5")
        take(Regex("\\s(?:(from)\\s+)?$TIME\\s*(?:-|–|to)\\s*$TIME(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
            val hasFrom = m.groupValues[1].isNotEmpty()
            val hasMinOrMer = listOf(m.groupValues[3], m.groupValues[4], m.groupValues[6], m.groupValues[7]).any { it.isNotEmpty() }
            if (!hasFrom && !hasMinOrMer) return@take false
            val endMer = m.groupValues[7]
            val startMer = m.groupValues[4].ifEmpty { endMer }
            val s = toTime(m.groupValues[2], m.groupValues[3], startMer)
            val e = toTime(m.groupValues[5], m.groupValues[6], endMer)
            if (s == null || e == null) return@take false
            time = s; end = e; true
        }
        // Single time "at 10", "10am", "10:30", "at 18:00"
        if (time == null) {
            take(Regex("\\s(?:at\\s+)?(\\d{1,2}):(\\d{2})\\s*(am|pm)?(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
                toTime(m.groupValues[1], m.groupValues[2], m.groupValues[3])?.also { time = it } != null
            }
        }
        if (time == null) {
            take(Regex("\\s(?:at\\s+)?(\\d{1,2})\\s*(am|pm)(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
                toTime(m.groupValues[1], "", m.groupValues[2])?.also { time = it } != null
            }
        }
        if (time == null) {
            take(Regex("\\sat\\s+(\\d{1,2})(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
                toTime(m.groupValues[1], "", "")?.also { time = it } != null
            }
        }
        take(Regex("\\s(noon|midday)(?=\\s)", RegexOption.IGNORE_CASE)) { time = LocalTime.NOON; true }
        take(Regex("\\s(tonight)(?=\\s)", RegexOption.IGNORE_CASE)) { date = date ?: today; time = time ?: LocalTime.of(20, 0); true }

        // Dates
        if (date == null) {
            take(Regex("\\s(today|tod)(?=\\s)", RegexOption.IGNORE_CASE)) { date = today; true }
            take(Regex("\\s(tomorrow|tmrw|tmr)(?=\\s)", RegexOption.IGNORE_CASE)) { date = today.plusDays(1); true }
            take(Regex("\\sin\\s+(\\d+)\\s+(day|week|month)s?(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
                val n = m.groupValues[1].toLong()
                date = when (m.groupValues[2].lowercase()) { "day" -> today.plusDays(n); "week" -> today.plusWeeks(n); else -> today.plusMonths(n) }
                true
            }
            take(Regex("\\snext\\s+week(?=\\s)", RegexOption.IGNORE_CASE)) { date = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)); true }
            take(Regex("\\s(?:(next)\\s+|on\\s+)?($WD)(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
                val dow = WEEKDAYS.getValue(m.groupValues[2].lowercase())
                date = if (m.groupValues[1].isNotEmpty()) {
                    today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).with(TemporalAdjusters.nextOrSame(dow))
                } else {
                    today.with(TemporalAdjusters.next(dow))
                }
                true
            }
            // "12 dec", "dec 12", "12th december"
            take(Regex("\\s(?:on\\s+)?(\\d{1,2})(?:st|nd|rd|th)?\\s+(${MONTHS.joinToString("|")})[a-z]*(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
                monthDay(today, MONTHS.indexOf(m.groupValues[2].lowercase().take(3)) + 1, m.groupValues[1].toInt())?.also { date = it } != null
            }
            take(Regex("\\s(?:on\\s+)?(${MONTHS.joinToString("|")})[a-z]*\\s+(\\d{1,2})(?:st|nd|rd|th)?(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
                monthDay(today, MONTHS.indexOf(m.groupValues[1].lowercase().take(3)) + 1, m.groupValues[2].toInt())?.also { date = it } != null
            }
            // "on 5th"
            take(Regex("\\son\\s+(?:the\\s+)?(\\d{1,2})(?:st|nd|rd|th)(?=\\s)", RegexOption.IGNORE_CASE)) { m ->
                val d = m.groupValues[1].toInt()
                if (d !in 1..31) false else { date = nextMonthDay(today, d); true }
            }
            // dd/mm or dd/mm/yyyy (owner locale: day first)
            take(Regex("\\s(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?(?=\\s)")) { m ->
                val y = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
                runCatching { LocalDate.of(y ?: today.year, m.groupValues[2].toInt(), m.groupValues[1].toInt()) }.getOrNull()
                    ?.let { if (y == null && it.isBefore(today)) it.plusYears(1) else it }
                    ?.also { date = it } != null
            }
        }
        if (time != null && date == null) date = today

        val title = text.trim().replace(Regex("\\s{2,}"), " ").replace(Regex("^(?:remind me to|todo:?)\\s+", RegexOption.IGNORE_CASE), "")
        val kind = if (end != null) Kind.Event else Kind.Task
        val confidence = when {
            title.isBlank() -> 0.0
            hits == 0 && Regex("\\b(next|after|before|later|soon|weekend|morning|evening|afternoon)\\b", RegexOption.IGNORE_CASE).containsMatchIn(title) -> 0.4
            else -> 1.0
        }
        return Result(kind, title.replaceFirstChar { it.uppercase() }, date, time, end, rrule, reminders.distinct(), priority, list, confidence)
    }

    private fun toTime(h: String, m: String, meridiem: String): LocalTime? {
        var hour = h.toIntOrNull() ?: return null
        val minute = m.toIntOrNull() ?: 0
        when (meridiem.lowercase()) {
            "am" -> if (hour == 12) hour = 0
            "pm" -> if (hour < 12) hour += 12
        }
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime.of(hour, minute)
    }

    private fun nextMonthDay(today: LocalDate, day: Int): LocalDate {
        var d = today.withDayOfMonth(1)
        repeat(13) {
            if (day <= d.lengthOfMonth()) {
                val c = d.withDayOfMonth(day)
                if (!c.isBefore(today)) return c
            }
            d = d.plusMonths(1)
        }
        return today
    }

    private fun monthDay(today: LocalDate, month: Int, day: Int): LocalDate? {
        val d = runCatching { LocalDate.of(today.year, month, day) }.getOrNull() ?: return null
        return if (d.isBefore(today)) d.plusYears(1) else d
    }
}
