package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.Alarm
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.Event
import com.rajdeepbiswas.quire.core.model.EventOverride
import com.rajdeepbiswas.quire.core.model.Reminder
import com.rajdeepbiswas.quire.core.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class DomainEdgeCasesTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val tuesday = LocalDate.of(2026, 12, 8)

    @Test
    fun `remind me to phrase does not attach a spurious reminder or leave broken title`() {
        val r = QuickCaptureParser.parse("Remind me to buy milk", tuesday)
        assertEquals("Buy milk", r.title)
        assertTrue("Expected no reminder for 'Remind me to buy milk', got ${r.reminderOffsetsMin}", r.reminderOffsetsMin.isEmpty())
    }

    @Test
    fun `plain number range without meridiem or colons is not parsed as event time`() {
        val r = QuickCaptureParser.parse("Read chapter 4-5", tuesday)
        assertEquals(QuickCaptureParser.Kind.Task, r.kind)
        assertEquals("Read chapter 4-5", r.title)
        assertNull(r.time)
        assertNull(r.endTime)
    }

    @Test
    fun `next weekday means the following week rather than the upcoming weekday of this week`() {
        // Tuesday Dec 8 -> "Friday" is Dec 11, "next Friday" is Dec 18
        val thisFri = QuickCaptureParser.parse("Call mom Friday", tuesday)
        val nextFri = QuickCaptureParser.parse("Call mom next Friday", tuesday)
        assertEquals(LocalDate.of(2026, 12, 11), thisFri.date)
        assertEquals(LocalDate.of(2026, 12, 18), nextFri.date)
    }

    @Test
    fun `delivery mode Both expands into both alarm and notification fires`() {
        val now = ZonedDateTime.of(tuesday, LocalTime.of(8, 0), zone)
        val task = Task("t1", "Pay rent", dueDate = tuesday, dueTime = LocalTime.of(10, 0), deliveryMode = DeliveryMode.Both, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)
        val rem = Reminder("r1", Reminder.OwnerType.Task, "t1", 0, null, null)
        val fires = OccurrenceResolver.resolve(listOf(task), mapOf("t1" to listOf(rem)), emptyList(), emptyMap(), emptyMap(), emptyList(), DeliveryMode.Notification, now, now.plusDays(1))
        assertEquals(listOf(DeliveryMode.Alarm, DeliveryMode.Notification), fires.map { it.mode })
        assertEquals(2, fires.map { it.key }.distinct().size)
    }

    @Test
    fun `once-only alarm targets tomorrow at most when unfired and stops when disabled after fire`() {
        val alarm = Alarm("a1", LocalTime.of(7, 0), emptySet(), "Wake", null, true, 10, true, null)
        val afterFire = ZonedDateTime.of(tuesday, LocalTime.of(7, 1), zone)
        // Before firing (e.g. created at 07:01 or 22:00 for 07:00), a one-shot alarm schedules once for tomorrow 07:00;
        // once disabled after firing, no future recurrence is scheduled.
        assertEquals(tuesday.plusDays(1), OccurrenceResolver.nextAlarm(alarm, afterFire)?.toLocalDate())
        assertNull("Disabled one-shot alarm must not reschedule", OccurrenceResolver.nextAlarm(alarm.copy(enabled = false), afterFire))
    }

    @Test
    fun `weekly alarm with skipNextDate on next week still finds occurrence in 14 days`() {
        val monday = LocalDate.of(2026, 12, 7)
        val afterMondayAlarm = ZonedDateTime.of(monday, LocalTime.of(10, 0), zone)
        val alarm = Alarm("a1", LocalTime.of(9, 0), setOf(DayOfWeek.MONDAY), "Weekly", null, true, 10, true, skipNextDate = monday.plusWeeks(1))
        val next = OccurrenceResolver.nextAlarm(alarm, afterMondayAlarm)
        assertEquals(monday.plusWeeks(2), next?.toLocalDate())
    }

    @Test
    fun `moved multi-day all-day override from outside window preserves original span when endDate is null`() {
        val start = LocalDate.of(2026, 11, 28)
        val e = Event("trip", "Trip", null, null, true, null, null, start, start.plusDays(3), zone, "FREQ=MONTHLY", null, null)
        val ov = EventOverride("o1", "trip", start.toEpochDay(), cancelled = false, startDate = LocalDate.of(2026, 12, 2), endDate = null)
        val occ = EventExpander.expand(listOf(e), listOf(ov), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), zone)
        val moved = occ.first { it.originalStart == start.toEpochDay() }
        assertEquals(LocalDate.of(2026, 12, 5), moved.endDateExclusive)
    }
}
