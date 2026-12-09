package com.rajdeepbiswas.quire.core.data

import com.rajdeepbiswas.quire.core.testing.TestRepos
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class TaskRepositoryTest {
    private val r = TestRepos()

    @After fun tearDown() = r.db.close()

    @Test fun `completing a recurring task rolls it forward and resets subtasks`() = runBlocking {
        val id = r.tasks.create(TaskDraft("Water plants", dueDate = LocalDate.of(2026, 12, 7), recurrence = "FREQ=WEEKLY;BYDAY=MO,TH"))
        r.tasks.addSubtask(id, "Balcony")
        val sub = r.tasks.observeDetail(id).first()!!.subtasks.single()
        r.tasks.setSubtaskDone(sub.id, true)

        val next = r.tasks.setDone(id, true)

        assertEquals(LocalDate.of(2026, 12, 10), next)
        val detail = r.tasks.observeDetail(id).first()!!
        assertFalse(detail.task.isDone)
        assertEquals(LocalDate.of(2026, 12, 10), detail.task.dueDate)
        assertFalse(detail.subtasks.single().done)
    }

    @Test fun `non recurring completes and reopens`() = runBlocking {
        val id = r.tasks.add("Call bank")
        assertNull(r.tasks.setDone(id, true))
        assertTrue(r.tasks.get(id)!!.isDone)
        r.tasks.setDone(id, false)
        assertFalse(r.tasks.get(id)!!.isDone)
    }

    @Test fun `reminders are diffed, not duplicated`() = runBlocking {
        val id = r.tasks.create(TaskDraft("Pay rent", dueDate = LocalDate.of(2026, 12, 9), dueTime = LocalTime.of(10, 0), reminderOffsetsMin = listOf(0, 60)))
        r.tasks.setReminders(id, listOf(60, 1440))
        val offsets = r.tasks.observeDetail(id).first()!!.reminders.mapNotNull { it.offsetMin }.sorted()
        assertEquals(listOf(60, 1440), offsets)
        assertTrue(r.tasks.observeTasks().first().single().hasReminder)
    }

    @Test fun `lists are reused by name and tags toggle`() = runBlocking {
        val a = r.tasks.createList("Work")
        assertEquals(a, r.tasks.createList("work"))
        val id = r.tasks.create(TaskDraft("Report", listId = a))
        val tag = r.tasks.createTag("#urgent")
        r.tasks.setTag(id, tag, true)
        assertEquals(listOf("urgent"), r.tasks.observeDetail(id).first()!!.tags.map { it.name })
        r.tasks.setTag(id, tag, false)
        assertTrue(r.tasks.observeDetail(id).first()!!.tags.isEmpty())
        assertEquals("Work", r.tasks.observeTasks().first().single().listName)
    }

    @Test fun `delete then restore`() = runBlocking {
        val id = r.tasks.add("Temp")
        r.tasks.delete(id)
        assertTrue(r.tasks.observeTasks().first().isEmpty())
        r.tasks.restore(id)
        assertEquals(1, r.tasks.observeTasks().first().size)
    }

    @Test fun `every write lands in the outbox`() = runBlocking {
        r.tasks.add("One")
        r.tasks.add("Two")
        assertEquals(2, r.db.outboxDao().observeCount().first())
    }
}
