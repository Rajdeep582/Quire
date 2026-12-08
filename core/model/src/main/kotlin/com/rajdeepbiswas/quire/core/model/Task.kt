package com.rajdeepbiswas.quire.core.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** P1 highest … None (stored as 4). */
enum class TaskPriority(val stored: Int) {
    P1(1), P2(2), P3(3), None(4);

    companion object {
        fun fromStored(value: Int): TaskPriority = entries.firstOrNull { it.stored == value } ?: None
    }
}

data class Task(
    val id: String,
    val title: String,
    val notes: String? = null,
    val priority: TaskPriority = TaskPriority.None,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val completedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    val isDone: Boolean get() = completedAt != null
}
