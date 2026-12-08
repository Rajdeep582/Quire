package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.Alarm
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.Reminder
import com.rajdeepbiswas.quire.core.model.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class OccurrenceResolverTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 8, 8, 0, 0, 0, zone) // Tue
    private fun task(id: String, date: LocalDate?, time: LocalTime?, done: Boolean = false, mode: DeliveryMode? = null) =
        Task(id, id, dueDate = date, dueTime = time, completedAt = if (done) Instant.EPOCH else null, deliveryMode = mode, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH)
    private fun rem(id: String, owner: String, offset: Int, mode: DeliveryMode? = null) = Reminder(id, Reminder.OwnerType.Task, owner, offset, null, mode)

    private fun resolve(tasks: List<Task>, rems: List<Reminder>, alarms: List<Alarm> = emptyList()) = OccurrenceResolver.resolve(
        tasks, rems.groupBy { it.ownerId }, emptyList(), emptyMap(), emptyMap(), alarms, DeliveryMode.Notification, now, now.plusDays(7),
    )

    @Test fun `timed task reminder with offset and mode resolution`() {
        val fires = resolve(
            listOf(task("a", now.toLocalDate(), LocalTime.of(10, 0), mode = DeliveryMode.Alarm)),
            listOf(rem("r1", "a", 30), rem("r2", "a", 0, DeliveryMode.Notification)),
        )
        assertEquals(2, fires.size)
        assertEquals(now.withHour(9).withMinute(30).toInstant().toEpochMilli(), fires[0].fireAt)
        assertEquals(DeliveryMode.Alarm, fires[0].mode)
        assertEquals(DeliveryMode.Notification, fires[1].mode)
    }

    @Test fun `done, past and unscheduled tasks are skipped`() {
        val fires = resolve(
            listOf(task("done", now.toLocalDate(), LocalTime.NOON, done = true), task("past", now.toLocalDate(), LocalTime.of(7, 0)), task("none", null, null)),
            listOf(rem("1", "done", 0), rem("2", "past", 0), rem("3", "none", 0)),
        )
        assertTrue(fires.isEmpty())
    }

    @Test fun `all-day task reminds at 9`() {
        val fires = resolve(listOf(task("a", now.toLocalDate().plusDays(1), null)), listOf(rem("1", "a", 0)))
        assertEquals(now.plusDays(1).withHour(9).toInstant().toEpochMilli(), fires.single().fireAt)
    }

    @Test fun `repeating alarm picks next allowed day and honours skip`() {
        val a = Alarm("al", LocalTime.of(7, 0), setOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY), "", null, true, 10, true, LocalDate.of(2026, 12, 9))
        val next = OccurrenceResolver.nextAlarm(a, now)!!
        assertEquals(LocalDate.of(2026, 12, 15), next.toLocalDate()) // Tue 8 past, Wed 9 skipped
    }

    @Test fun `request code stable and non negative`() {
        assertEquals(OccurrenceResolver.requestCode("x"), OccurrenceResolver.requestCode("x"))
        assertTrue(OccurrenceResolver.requestCode("anything") >= 0)
    }
}
