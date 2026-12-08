package com.rajdeepbiswas.quire.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class RecurrenceTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun rule(s: String) = RRule.parse(s)!!

    @Test fun `daily with interval`() = assertEquals(
        listOf(d("2026-01-01"), d("2026-01-03"), d("2026-01-05")),
        Recurrence.dates(rule("FREQ=DAILY;INTERVAL=2"), d("2026-01-01"), d("2026-01-01"), d("2026-01-05")),
    )

    @Test fun `weekly on mon and wed (RFC example)`() = assertEquals(
        listOf(d("2026-01-05"), d("2026-01-07"), d("2026-01-12"), d("2026-01-14")),
        Recurrence.dates(rule("FREQ=WEEKLY;BYDAY=MO,WE"), d("2026-01-05"), d("2026-01-01"), d("2026-01-15")),
    )

    @Test fun `every other week respects interval`() = assertEquals(
        listOf(d("2026-01-05"), d("2026-01-19"), d("2026-02-02")),
        Recurrence.dates(rule("FREQ=WEEKLY;INTERVAL=2;BYDAY=MO"), d("2026-01-05"), d("2026-01-01"), d("2026-02-05")),
    )

    @Test fun `monthly on 31st skips short months`() = assertEquals(
        listOf(d("2026-01-31"), d("2026-03-31"), d("2026-05-31")),
        Recurrence.dates(rule("FREQ=MONTHLY"), d("2026-01-31"), d("2026-01-01"), d("2026-06-15")),
    )

    @Test fun `monthly last friday`() = assertEquals(
        listOf(d("2026-01-30"), d("2026-02-27"), d("2026-03-27")),
        Recurrence.dates(rule("FREQ=MONTHLY;BYDAY=-1FR"), d("2026-01-30"), d("2026-01-01"), d("2026-03-31")),
    )

    @Test fun `monthly second tuesday`() = assertEquals(
        listOf(d("2026-01-13"), d("2026-02-10")),
        Recurrence.dates(rule("FREQ=MONTHLY;BYDAY=2TU"), d("2026-01-13"), d("2026-01-01"), d("2026-02-28")),
    )

    @Test fun `yearly feb 29 only on leap years`() = assertEquals(
        listOf(d("2028-02-29"), d("2032-02-29")),
        Recurrence.dates(rule("FREQ=YEARLY"), d("2028-02-29"), d("2028-01-01"), d("2033-01-01")),
    )

    @Test fun `count limits occurrences`() = assertEquals(
        3,
        Recurrence.dates(rule("FREQ=DAILY;COUNT=3"), d("2026-01-01"), d("2026-01-01"), d("2026-12-31")).size,
    )

    @Test fun `until is inclusive`() = assertEquals(
        d("2026-01-10"),
        Recurrence.dates(rule("FREQ=DAILY;UNTIL=20260110"), d("2026-01-01"), d("2026-01-01"), d("2026-12-31")).last(),
    )

    @Test fun `next returns null after series ends`() =
        assertNull(Recurrence.next(rule("FREQ=DAILY;COUNT=2"), d("2026-01-01"), d("2026-01-05")))

    @Test fun `wall clock kept across DST (New York, March 2026)`() {
        val zone = ZoneId.of("America/New_York")
        val times = Recurrence.instants(
            rule("FREQ=DAILY"), LocalDateTime.of(2026, 3, 7, 9, 0), zone, d("2026-03-07"), d("2026-03-09"),
        )
        times.forEach { assertEquals(LocalTime.of(9, 0), it.toLocalTime()) }
        // 9:00 EST (UTC-5) then 9:00 EDT (UTC-4)
        assertEquals(14, times.first().withZoneSameInstant(ZoneId.of("UTC")).hour)
        assertEquals(13, times.last().withZoneSameInstant(ZoneId.of("UTC")).hour)
    }

    @Test fun `round trip and describe`() {
        val r = RRule(RRule.Freq.WEEKLY, interval = 2, byDay = listOf(RRule.WeekdayNum(null, DayOfWeek.MONDAY), RRule.WeekdayNum(null, DayOfWeek.WEDNESDAY)))
        assertEquals(r, RRule.parse(r.toString()))
        assertEquals("Every 2 weeks on Mon, Wed", Recurrence.describe(r))
        assertEquals("Every month on the last Fri", Recurrence.describe(rule("FREQ=MONTHLY;BYDAY=-1FR")))
    }
}
