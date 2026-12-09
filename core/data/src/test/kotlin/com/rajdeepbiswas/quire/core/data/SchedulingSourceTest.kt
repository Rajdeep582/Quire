package com.rajdeepbiswas.quire.core.data

import com.rajdeepbiswas.quire.core.testing.TestRepos
import com.rajdeepbiswas.quire.core.data.repository.EventDraft
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import com.rajdeepbiswas.quire.core.domain.Fire
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class SchedulingSourceTest {
    private val r = TestRepos()
    private val now = Instant.ofEpochMilli(r.clock.millis).atZone(r.clock.zoneId)

    @After fun tearDown() = r.db.close()

    @Test fun `task and event reminders resolve, done tasks drop out`() = runBlocking {
        val day = now.toLocalDate().plusDays(1)
        val t = r.tasks.create(TaskDraft("Dentist", dueDate = day, dueTime = LocalTime.of(10, 0), reminderOffsetsMin = listOf(30)))
        r.events.create(EventDraft("Review", start = day.atTime(15, 0).atZone(now.zone), end = day.atTime(16, 0).atZone(now.zone), reminderOffsetsMin = listOf(10), deliveryMode = DeliveryMode.Alarm))

        val fires = r.scheduling.desired(now, now.plusDays(7))
        assertEquals(listOf(Fire.Kind.TaskReminder, Fire.Kind.EventReminder), fires.map { it.kind })
        assertEquals(day.atTime(9, 30).atZone(now.zone).toInstant().toEpochMilli(), fires[0].fireAt)
        assertEquals(DeliveryMode.Alarm, fires[1].mode)

        r.tasks.setDone(t, true)
        assertTrue(r.scheduling.desired(now, now.plusDays(7)).none { it.kind == Fire.Kind.TaskReminder })
    }

    @Test fun `settings default mode applies when owner has none`() = runBlocking {
        r.settings.update { it.copy(defaultDeliveryMode = DeliveryMode.Alarm) }
        r.tasks.create(TaskDraft("Pills", dueDate = now.toLocalDate().plusDays(1), dueTime = LocalTime.of(8, 0), reminderOffsetsMin = listOf(0)))
        assertEquals(DeliveryMode.Alarm, r.scheduling.desired(now, now.plusDays(7)).single().mode)
    }
}
