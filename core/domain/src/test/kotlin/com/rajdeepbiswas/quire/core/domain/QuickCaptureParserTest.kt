package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class QuickCaptureParserTest {
    private val today = LocalDate.of(2026, 12, 8) // Tuesday

    @Test fun `brief example`() {
        val r = QuickCaptureParser.parse("Pay rent every 5th 10am remind 1 day before", today)
        assertEquals("Pay rent", r.title)
        assertEquals(LocalDate.of(2027, 1, 5), r.date)
        assertEquals(LocalTime.of(10, 0), r.time)
        assertEquals(RRule(RRule.Freq.MONTHLY, byMonthDay = listOf(5)), r.rrule)
        assertEquals(listOf(1440), r.reminderOffsetsMin)
    }

    @Test fun `event with range and reminder`() {
        val r = QuickCaptureParser.parse("Team call Thursday 4-5pm remind me 30 min before", today)
        assertEquals(QuickCaptureParser.Kind.Event, r.kind)
        assertEquals("Team call", r.title)
        assertEquals(LocalDate.of(2026, 12, 10), r.date)
        assertEquals(LocalTime.of(16, 0), r.time)
        assertEquals(LocalTime.of(17, 0), r.endTime)
        assertEquals(listOf(30), r.reminderOffsetsMin)
    }

    @Test fun `tomorrow with 24h time, priority and list`() {
        val r = QuickCaptureParser.parse("Submit report tomorrow at 18:30 !1 #work", today)
        assertEquals("Submit report", r.title)
        assertEquals(today.plusDays(1), r.date)
        assertEquals(LocalTime.of(18, 30), r.time)
        assertEquals(TaskPriority.P1, r.priority)
        assertEquals("work", r.list)
    }

    @Test fun `weekly days`() {
        val r = QuickCaptureParser.parse("Gym every mon, wed and fri 7am", today)
        assertEquals("Gym", r.title)
        assertEquals(3, r.rrule!!.byDay.size)
        assertEquals(LocalDate.of(2026, 12, 9), r.date)
    }

    @Test fun `explicit date forms`() {
        assertEquals(LocalDate.of(2026, 12, 25), QuickCaptureParser.parse("Gift 25 dec", today).date)
        assertEquals(LocalDate.of(2027, 1, 3), QuickCaptureParser.parse("Trip jan 3", today).date)
        assertEquals(LocalDate.of(2027, 2, 14), QuickCaptureParser.parse("Card 14/2", today).date)
    }

    @Test fun `plain text stays unscheduled`() {
        val r = QuickCaptureParser.parse("Buy milk", today)
        assertEquals("Buy milk", r.title)
        assertNull(r.date)
        assertNull(r.time)
    }

    @Test fun `vague phrasing lowers confidence`() =
        assertEquals(0.4, QuickCaptureParser.parse("call dentist sometime next weekend morning", today).confidence, 0.0)
}
