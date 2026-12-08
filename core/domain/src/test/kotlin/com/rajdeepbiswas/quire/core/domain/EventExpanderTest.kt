package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.Event
import com.rajdeepbiswas.quire.core.model.EventOverride
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class EventExpanderTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun timed(id: String, start: ZonedDateTime, rule: String? = null) = Event(
        id, id, null, null, false, start, start.plusHours(1), null, null, zone, rule, null, null,
    )

    @Test fun `weekly series with cancelled and moved occurrence`() {
        val start = ZonedDateTime.of(2026, 12, 7, 10, 0, 0, 0, zone) // Monday
        val e = timed("standup", start, "FREQ=WEEKLY;BYDAY=MO")
        val second = start.plusWeeks(1).toInstant().toEpochMilli()
        val third = start.plusWeeks(2).toInstant().toEpochMilli()
        val ovs = listOf(
            EventOverride("o1", "standup", second, cancelled = true),
            EventOverride("o2", "standup", third, cancelled = false, title = "Moved", start = start.plusWeeks(2).plusDays(1)),
        )
        val occ = EventExpander.expand(listOf(e), ovs, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), zone)
        assertEquals(listOf("2026-12-07", "2026-12-22", "2026-12-28"), occ.map { it.date.toString() })
        assertEquals("Moved", occ[1].title)
    }

    @Test fun `all-day multi-day event appears on each day`() {
        val e = Event("trip", "Trip", null, null, true, null, null, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 13), zone, null, null, null)
        val occ = EventExpander.expand(listOf(e), emptyList(), LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 11), zone)
        assertEquals(1, occ.size)
        assertEquals(1, EventExpander.onDay(occ, LocalDate.of(2026, 12, 12)).size)
        assertEquals(0, EventExpander.onDay(occ, LocalDate.of(2026, 12, 13)).size)
    }

    @Test fun `timed event shown in viewer zone`() {
        val ny = ZoneId.of("America/New_York")
        val e = Event("x", "Call", null, null, false, ZonedDateTime.of(2026, 12, 8, 20, 0, 0, 0, ny), ZonedDateTime.of(2026, 12, 8, 21, 0, 0, 0, ny), null, null, ny, null, null, null)
        val occ = EventExpander.expand(listOf(e), emptyList(), LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 9), zone)
        assertEquals(LocalDate.of(2026, 12, 9), occ.single().date) // 06:30 IST next day
    }
}
