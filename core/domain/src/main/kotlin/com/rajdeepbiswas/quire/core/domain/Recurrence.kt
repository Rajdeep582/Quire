package com.rajdeepbiswas.quire.core.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/**
 * RFC 5545 RRULE subset used by Quire: FREQ (DAILY|WEEKLY|MONTHLY|YEARLY), INTERVAL, BYDAY
 * (weekly days, or monthly/yearly ordinal like 2MO / -1FR), BYMONTHDAY, BYMONTH, COUNT, UNTIL.
 * Expansion happens on local dates in the item's zone, so DST never shifts wall-clock times.
 */
data class RRule(
    val freq: Freq,
    val interval: Int = 1,
    val byDay: List<WeekdayNum> = emptyList(),
    val byMonthDay: List<Int> = emptyList(),
    val byMonth: List<Int> = emptyList(),
    val count: Int? = null,
    val until: LocalDate? = null,
) {
    enum class Freq { DAILY, WEEKLY, MONTHLY, YEARLY }

    data class WeekdayNum(val ordinal: Int?, val day: DayOfWeek) {
        override fun toString() = (ordinal?.toString() ?: "") + CODES.getValue(day)
    }

    override fun toString(): String = buildList {
        add("FREQ=$freq")
        if (interval != 1) add("INTERVAL=$interval")
        if (byDay.isNotEmpty()) add("BYDAY=" + byDay.joinToString(","))
        if (byMonthDay.isNotEmpty()) add("BYMONTHDAY=" + byMonthDay.joinToString(","))
        if (byMonth.isNotEmpty()) add("BYMONTH=" + byMonth.joinToString(","))
        count?.let { add("COUNT=$it") }
        until?.let { add("UNTIL=" + it.format(DateTimeFormatter.BASIC_ISO_DATE)) }
    }.joinToString(";")

    companion object {
        private val CODES = mapOf(
            DayOfWeek.MONDAY to "MO", DayOfWeek.TUESDAY to "TU", DayOfWeek.WEDNESDAY to "WE", DayOfWeek.THURSDAY to "TH",
            DayOfWeek.FRIDAY to "FR", DayOfWeek.SATURDAY to "SA", DayOfWeek.SUNDAY to "SU",
        )
        private val BY_CODE = CODES.entries.associate { it.value to it.key }

        fun parse(value: String): RRule? = runCatching {
            val parts = value.removePrefix("RRULE:").split(';').filter { it.isNotBlank() }.associate {
                val (k, v) = it.split('=', limit = 2)
                k.uppercase() to v
            }
            RRule(
                freq = Freq.valueOf(parts.getValue("FREQ").uppercase()),
                interval = parts["INTERVAL"]?.toInt()?.coerceAtLeast(1) ?: 1,
                byDay = parts["BYDAY"]?.split(',')?.map { token ->
                    val code = token.takeLast(2).uppercase()
                    WeekdayNum(token.dropLast(2).takeIf { it.isNotEmpty() }?.toInt(), BY_CODE.getValue(code))
                } ?: emptyList(),
                byMonthDay = parts["BYMONTHDAY"]?.split(',')?.map { it.toInt() } ?: emptyList(),
                byMonth = parts["BYMONTH"]?.split(',')?.map { it.toInt() } ?: emptyList(),
                count = parts["COUNT"]?.toInt(),
                until = parts["UNTIL"]?.take(8)?.let { LocalDate.parse(it, DateTimeFormatter.BASIC_ISO_DATE) },
            )
        }.getOrNull()
    }
}

object Recurrence {
    /** Safety cap per expansion call. */
    private const val MAX_SCAN = 5_000

    /**
     * Occurrence dates of [rule] anchored at [start] that fall in [from]..[to] (inclusive).
     * [start] itself is always the first occurrence (RFC 5545 DTSTART semantics).
     */
    fun dates(rule: RRule, start: LocalDate, from: LocalDate, to: LocalDate): List<LocalDate> {
        val out = mutableListOf<LocalDate>()
        var produced = 0
        var scanned = 0
        val seq = candidates(rule, start, from).iterator()
        while (seq.hasNext() && scanned++ < MAX_SCAN) {
            val d = seq.next()
            if (rule.until != null && d.isAfter(rule.until)) break
            if (d.isBefore(start)) continue
            produced++
            if (rule.count != null && produced > rule.count) break
            if (d.isAfter(to)) break
            if (!d.isBefore(from)) out += d
        }
        return out
    }

    /** Next occurrence on or after [onOrAfter], or null when the series has ended. */
    fun next(rule: RRule, start: LocalDate, onOrAfter: LocalDate): LocalDate? =
        dates(rule, start, onOrAfter, onOrAfter.plusYears(10)).firstOrNull()

    /** Zoned instants for timed series (wall-clock time preserved across DST). */
    fun instants(rule: RRule, start: LocalDateTime, zone: ZoneId, from: LocalDate, to: LocalDate): List<ZonedDateTime> =
        dates(rule, start.toLocalDate(), from, to).map { ZonedDateTime.of(it, start.toLocalTime(), zone) }

    private fun candidates(rule: RRule, start: LocalDate, from: LocalDate): Sequence<LocalDate> = sequence {
        when (rule.freq) {
            RRule.Freq.DAILY -> {
                val step = rule.interval.toLong().coerceAtLeast(1L)
                var d = if (rule.byMonth.isEmpty() && rule.count == null && start.isBefore(from)) {
                    val daysBehind = java.time.temporal.ChronoUnit.DAYS.between(start, from)
                    start.plusDays((daysBehind / step) * step)
                } else {
                    start
                }
                while (true) {
                    if (matchesMonth(rule, d)) yield(d)
                    d = d.plusDays(step)
                }
            }
            RRule.Freq.WEEKLY -> {
                val step = rule.interval.toLong().coerceAtLeast(1L)
                val days = rule.byDay.map { it.day }.ifEmpty { listOf(start.dayOfWeek) }.sortedBy { it.value }
                val baseWeek = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                var weekStart = if (rule.byMonth.isEmpty() && rule.count == null && baseWeek.isBefore(from)) {
                    val targetWeek = from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val weeksBehind = java.time.temporal.ChronoUnit.WEEKS.between(baseWeek, targetWeek).coerceAtLeast(0L)
                    baseWeek.plusWeeks((weeksBehind / step) * step)
                } else {
                    baseWeek
                }
                while (true) {
                    for (day in days) {
                        val d = weekStart.plusDays((day.value - 1).toLong())
                        if (matchesMonth(rule, d)) yield(d)
                    }
                    weekStart = weekStart.plusWeeks(step)
                }
            }
            RRule.Freq.MONTHLY -> {
                var month = start.withDayOfMonth(1)
                while (true) {
                    if (rule.byMonth.isEmpty() || month.monthValue in rule.byMonth) {
                        yieldAll(daysInMonth(rule, month, start))
                    }
                    month = month.plusMonths(rule.interval.toLong())
                }
            }
            RRule.Freq.YEARLY -> {
                var year = start.withDayOfYear(1)
                while (true) {
                    val months = rule.byMonth.ifEmpty { listOf(start.monthValue) }
                    for (m in months.sorted()) yieldAll(daysInMonth(rule, year.withMonth(m), start))
                    year = year.plusYears(rule.interval.toLong())
                }
            }
        }
    }

    private fun daysInMonth(rule: RRule, firstOfMonth: LocalDate, start: LocalDate): List<LocalDate> {
        val len = firstOfMonth.lengthOfMonth()
        val result = sortedSetOf<LocalDate>()
        if (rule.byMonthDay.isNotEmpty()) {
            for (md in rule.byMonthDay) {
                val day = if (md > 0) md else len + md + 1
                if (day in 1..len) result += firstOfMonth.withDayOfMonth(day)
            }
        }
        if (rule.byDay.isNotEmpty()) {
            for (wd in rule.byDay) {
                val all = generateSequence(firstOfMonth.with(TemporalAdjusters.firstInMonth(wd.day))) { it.plusWeeks(1) }
                    .takeWhile { it.month == firstOfMonth.month }.toList()
                when {
                    wd.ordinal == null -> result += all
                    wd.ordinal > 0 -> all.getOrNull(wd.ordinal - 1)?.let { result += it }
                    else -> all.getOrNull(all.size + wd.ordinal)?.let { result += it }
                }
            }
        }
        if (rule.byMonthDay.isEmpty() && rule.byDay.isEmpty()) {
            // Default: same day-of-month as DTSTART; months without that day are skipped (RFC 5545).
            if (start.dayOfMonth <= len) result += firstOfMonth.withDayOfMonth(start.dayOfMonth)
        }
        return result.toList()
    }

    private fun matchesMonth(rule: RRule, d: LocalDate) = rule.byMonth.isEmpty() || d.monthValue in rule.byMonth

    /** Human summary for UI: "Every 2 weeks on Mon, Wed". */
    fun describe(rule: RRule): String {
        val unit = when (rule.freq) {
            RRule.Freq.DAILY -> "day"
            RRule.Freq.WEEKLY -> "week"
            RRule.Freq.MONTHLY -> "month"
            RRule.Freq.YEARLY -> "year"
        }
        val base = if (rule.interval == 1) "Every $unit" else "Every ${rule.interval} ${unit}s"
        val days = rule.byDay.takeIf { it.isNotEmpty() }?.joinToString(", ") { w ->
            val name = w.day.name.take(3).lowercase().replaceFirstChar(Char::uppercase)
            when (w.ordinal) {
                null -> name
                -1 -> "last $name"
                else -> "${ordinal(w.ordinal)} $name"
            }
        }
        val monthDays = rule.byMonthDay.takeIf { it.isNotEmpty() }?.joinToString(", ") { if (it > 0) ordinal(it) else "last day" }
        val tail = listOfNotNull(days?.let { if (rule.byDay.any { w -> w.ordinal != null }) "on the $it" else "on $it" }, monthDays?.let { "on the $it" }).joinToString(" ")
        val end = when {
            rule.count != null -> ", ${rule.count} times"
            rule.until != null -> ", until ${rule.until}"
            else -> ""
        }
        return listOf(base, tail).filter { it.isNotBlank() }.joinToString(" ") + end
    }

    private fun ordinal(n: Int) = n.toString() + when {
        n % 100 in 11..13 -> "th"
        n % 10 == 1 -> "st"
        n % 10 == 2 -> "nd"
        n % 10 == 3 -> "rd"
        else -> "th"
    }


}
