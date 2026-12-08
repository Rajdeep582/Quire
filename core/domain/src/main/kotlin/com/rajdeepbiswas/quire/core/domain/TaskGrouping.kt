package com.rajdeepbiswas.quire.core.domain

import com.rajdeepbiswas.quire.core.model.Task
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Auto-organisation of tasks (brief §3.B B4/B5, §3.A A3). */
enum class TaskGroup { Overdue, Today, Upcoming, Later, Unscheduled, Completed }

data class GroupedTasks(
    val overdue: List<Task>,
    val today: List<Task>,
    val upcoming: List<Task>,
    val later: List<Task>,
    val unscheduled: List<Task>,
    val completed: List<Task>,
) {
    fun of(group: TaskGroup) = when (group) {
        TaskGroup.Overdue -> overdue
        TaskGroup.Today -> today
        TaskGroup.Upcoming -> upcoming
        TaskGroup.Later -> later
        TaskGroup.Unscheduled -> unscheduled
        TaskGroup.Completed -> completed
    }
}

object TaskGrouping {
    /** Upcoming = next 7 days after today. */
    const val UPCOMING_DAYS = 7L

    fun groupOf(task: Task, now: LocalDateTime): TaskGroup {
        if (task.isDone) return TaskGroup.Completed
        val date = task.dueDate ?: return TaskGroup.Unscheduled
        val today = now.toLocalDate()
        return when {
            date.isBefore(today) -> TaskGroup.Overdue
            date == today && task.dueTime != null && task.dueTime!!.isBefore(now.toLocalTime()) -> TaskGroup.Overdue
            date == today -> TaskGroup.Today
            !date.isAfter(today.plusDays(UPCOMING_DAYS)) -> TaskGroup.Upcoming
            else -> TaskGroup.Later
        }
    }

    fun group(tasks: List<Task>, now: LocalDateTime): GroupedTasks {
        val by = tasks.groupBy { groupOf(it, now) }
        fun sorted(g: TaskGroup) = (by[g] ?: emptyList()).sortedWith(order)
        return GroupedTasks(
            overdue = sorted(TaskGroup.Overdue),
            today = sorted(TaskGroup.Today),
            upcoming = sorted(TaskGroup.Upcoming),
            later = sorted(TaskGroup.Later),
            unscheduled = (by[TaskGroup.Unscheduled] ?: emptyList()).sortedWith(compareBy<Task> { it.priority.stored }.thenBy { it.createdAt }),
            completed = (by[TaskGroup.Completed] ?: emptyList()).sortedByDescending { it.completedAt },
        )
    }

    /** Date, then all-day before timed, then time, then priority, then creation. */
    val order: Comparator<Task> = compareBy<Task>(
        { it.dueDate ?: LocalDate.MAX },
        { if (it.dueTime == null) LocalTime.MIN else it.dueTime },
        { it.priority.stored },
        { it.createdAt },
    )
}
