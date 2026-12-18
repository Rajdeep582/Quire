package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.model.Task
import com.rajdeepbiswas.quire.core.model.TaskPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class DailyBriefTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 8)
    private val now = ZonedDateTime.of(today, LocalTime.of(14, 0), zone)

    private fun task(id: String, date: LocalDate? = today, time: LocalTime? = null, priority: TaskPriority = TaskPriority.None) = Task(
        id = id, title = id, priority = priority, dueDate = date, dueTime = time,
        createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH,
    )

    private fun occ(id: String, startHour: Int, endHour: Int, allDay: Boolean = false) = EventOccurrence(
        eventId = id, originalStart = startHour.toLong(), title = id, location = null, allDay = allDay,
        start = if (allDay) null else ZonedDateTime.of(today, LocalTime.of(startHour, 0), zone),
        end = if (allDay) null else ZonedDateTime.of(today, LocalTime.of(endHour, 0), zone),
        date = today, endDateExclusive = today.plusDays(1), color = null, recurring = false,
    )

    @Test
    fun `empty day produces calm message`() {
        val grouped = TaskGrouping.group(emptyList(), now.toLocalDateTime())
        assertEquals("Nothing scheduled for the rest of today.", DailyBrief.compose(now, grouped, emptyList()))
    }

    @Test
    fun `summarises tasks, upcoming event within 90 min, and top priority`() {
        val grouped = TaskGrouping.group(
            listOf(
                task("Pay rent", time = LocalTime.of(18, 0), priority = TaskPriority.P1),
                task("Buy milk", time = LocalTime.of(19, 0)),
            ),
            now.toLocalDateTime(),
        )
        val events = listOf(occ("Team call", 14, 15).copy(start = now.plusMinutes(30), end = now.plusMinutes(90)))
        val text = DailyBrief.compose(now, grouped, events)
        assertTrue(text.contains("2 tasks due today and 1 event ahead."))
        assertTrue(text.contains("Team call starts in 30 min."))
        assertTrue(text.contains("Top priority: Pay rent."))
    }

    @Test
    fun `next ignores past, in-progress, and all-day events`() {
        val events = listOf(
            occ("AllDay", 0, 0, allDay = true),
            occ("Past", 10, 11),
            occ("InProgress", 13, 15),
            occ("Future", 16, 17),
        )
        assertEquals("Future", DailyBrief.next(now, events)?.eventId)
        assertNull(DailyBrief.next(now, events.dropLast(1)))
    }

    @Test
    fun `in-progress event is not reported as upcoming next up at a past start time`() {
        val grouped = TaskGrouping.group(emptyList(), now.toLocalDateTime())
        val events = listOf(occ("Ongoing standup", 13, 15))
        val text = DailyBrief.compose(now, grouped, events)
        assertFalse("Ongoing event should not say 'Next up' with past time: $text", text.contains("Next up: Ongoing standup"))
    }
}
