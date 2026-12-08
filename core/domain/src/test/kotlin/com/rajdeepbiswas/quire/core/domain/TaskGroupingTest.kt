package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.Task
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class TaskGroupingTest {
    private val now = LocalDateTime.of(2026, 12, 8, 15, 0)
    private fun task(id: String, date: LocalDate? = null, time: LocalTime? = null, done: Boolean = false) = Task(
        id = id, title = id, dueDate = date, dueTime = time,
        completedAt = if (done) Instant.EPOCH else null, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH,
    )

    @Test fun groups() {
        val g = TaskGrouping.group(
            listOf(
                task("yesterday", now.toLocalDate().minusDays(1)),
                task("earlierToday", now.toLocalDate(), LocalTime.of(9, 0)),
                task("laterToday", now.toLocalDate(), LocalTime.of(18, 0)),
                task("allDayToday", now.toLocalDate()),
                task("in3", now.toLocalDate().plusDays(3)),
                task("in30", now.toLocalDate().plusDays(30)),
                task("none"),
                task("done", now.toLocalDate(), done = true),
            ),
            now,
        )
        assertEquals(listOf("yesterday", "earlierToday"), g.overdue.map { it.id })
        assertEquals(listOf("allDayToday", "laterToday"), g.today.map { it.id })
        assertEquals(listOf("in3"), g.upcoming.map { it.id })
        assertEquals(listOf("in30"), g.later.map { it.id })
        assertEquals(listOf("none"), g.unscheduled.map { it.id })
        assertEquals(listOf("done"), g.completed.map { it.id })
    }
}
