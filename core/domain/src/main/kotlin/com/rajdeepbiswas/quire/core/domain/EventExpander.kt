package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.Event
import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.model.EventOverride
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/**
 * Expands stored events into concrete occurrences in [from]..[to] (inclusive dates, viewer's [zone]),
 * applying overrides. Original-start keys: epoch millis (timed) or epoch day (all-day).
 */
object EventExpander {
    fun expand(
        events: List<Event>,
        overrides: List<EventOverride>,
        from: LocalDate,
        to: LocalDate,
        zone: ZoneId,
    ): List<EventOccurrence> {
        val byEvent = overrides.groupBy { it.eventId }
        val out = ArrayList<EventOccurrence>()
        for (e in events) {
            val ovs = byEvent[e.id].orEmpty().associateBy { it.originalStart }
            val rule = e.recurrence?.let(RRule::parse)
            if (e.allDay) {
                val start = e.startDate ?: continue
                val endEx = e.endDate ?: start.plusDays(1)
                val span = (endEx.toEpochDay() - start.toEpochDay()).coerceAtLeast(1)
                val dates = if (rule == null) listOf(start) else Recurrence.dates(rule, start, from.minusDays(span - 1), to)
                for (d in dates) {
                    val key = d.toEpochDay()
                    val ov = ovs[key]
                    if (ov?.cancelled == true) continue
                    val s = ov?.startDate ?: d
                    val en = ov?.endDate ?: s.plusDays(span)
                    if (en <= from || s > to) continue
                    out += EventOccurrence(e.id, key, ov?.title ?: e.title, ov?.location ?: e.location, true, null, null, s, en, e.color, rule != null)
                }
                // Moved overrides whose original date is outside the window but new date inside.
                byEvent[e.id].orEmpty().filter { !it.cancelled && it.startDate != null && out.none { o -> o.eventId == e.id && o.originalStart == it.originalStart } }
                    .filter { it.startDate!! <= to && (it.endDate ?: it.startDate!!.plusDays(1)) > from }
                    .forEach { ov -> out += EventOccurrence(e.id, ov.originalStart, ov.title ?: e.title, ov.location ?: e.location, true, null, null, ov.startDate!!, ov.endDate ?: ov.startDate!!.plusDays(1), e.color, true) }
            } else {
                val start = e.start ?: continue
                val end = e.end ?: start.plusHours(1)
                val dur = Duration.between(start, end)
                val instants = if (rule == null) {
                    listOf(start)
                } else {
                    val spanDays = dur.toDays() + 1
                    Recurrence.instants(rule, start.withZoneSameInstant(e.zone).toLocalDateTime(), e.zone, from.minusDays(spanDays + 1), to.plusDays(1))
                }
                val seen = HashSet<Long>()
                for (inst in instants) {
                    val key = inst.toInstant().toEpochMilli()
                    seen += key
                    val ov = ovs[key]
                    if (ov?.cancelled == true) continue
                    val s = (ov?.start ?: inst).withZoneSameInstant(zone)
                    val en = (ov?.end ?: ov?.start?.plus(dur) ?: inst.plus(dur)).withZoneSameInstant(zone)
                    add(out, e, key, ov, s, en, from, to, rule != null)
                }
                if (rule != null) {
                    ovs.values.filter { !it.cancelled && it.start != null && it.originalStart !in seen }.forEach { ov ->
                        val s = ov.start!!.withZoneSameInstant(zone)
                        val en = (ov.end ?: ov.start!!.plus(dur)).withZoneSameInstant(zone)
                        add(out, e, ov.originalStart, ov, s, en, from, to, true)
                    }
                }
            }
        }
        return out.sortedWith(compareBy<EventOccurrence>({ it.date }, { !it.allDay }, { it.start?.toInstant() }, { it.title }))
    }

    private fun add(
        out: MutableList<EventOccurrence>, e: Event, key: Long, ov: EventOverride?,
        s: java.time.ZonedDateTime, en: java.time.ZonedDateTime, from: LocalDate, to: LocalDate, recurring: Boolean,
    ) {
        val sd = s.toLocalDate()
        val lastDay = if (en.toLocalTime() == java.time.LocalTime.MIDNIGHT && en.toLocalDate() > sd) en.toLocalDate().minusDays(1) else en.toLocalDate()
        if (lastDay < from || sd > to) return
        out += EventOccurrence(e.id, key, ov?.title ?: e.title, ov?.location ?: e.location, false, s, en, sd, lastDay.plusDays(1), e.color, recurring)
    }

    /** Occurrences touching [day] (multi-day events appear on each day they span). */
    fun onDay(occurrences: List<EventOccurrence>, day: LocalDate) =
        occurrences.filter { it.date <= day && it.endDateExclusive > day }
}
