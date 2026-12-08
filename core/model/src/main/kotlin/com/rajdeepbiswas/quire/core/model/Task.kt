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

enum class DeliveryMode(val stored: String) {
    Notification("notification"), Alarm("alarm"),

    /** Ring like an alarm and also leave a notification. */
    Both("both");

    companion object {
        fun fromStored(value: String?): DeliveryMode? = entries.firstOrNull { it.stored == value }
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
    val recurrence: String? = null,
    val listId: String? = null,
    val deliveryMode: DeliveryMode? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val subtaskTotal: Int = 0,
    val subtaskDone: Int = 0,
    val hasReminder: Boolean = false,
    val listName: String? = null,
) {
    val isDone: Boolean get() = completedAt != null
}

data class Subtask(val id: String, val taskId: String, val title: String, val done: Boolean, val sortOrder: String)

data class TaskList(val id: String, val name: String, val color: String?)

data class Tag(val id: String, val name: String, val color: String?)

/** A reminder attached to a task or event (offset before start, or absolute). */
data class Reminder(
    val id: String,
    val ownerType: OwnerType,
    val ownerId: String,
    val offsetMin: Int?,
    val absoluteUtcMillis: Long?,
    val mode: DeliveryMode?,
) {
    enum class OwnerType(val stored: String) { Task("task"), Event("event") }
}

data class TaskDetail(
    val task: Task,
    val subtasks: List<Subtask>,
    val reminders: List<Reminder>,
    val tags: List<Tag>,
    val list: TaskList?,
)
