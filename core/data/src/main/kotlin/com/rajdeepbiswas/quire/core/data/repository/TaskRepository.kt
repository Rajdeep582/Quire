package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.database.dao.TaskDao
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity
import com.rajdeepbiswas.quire.core.model.Task
import com.rajdeepbiswas.quire.core.model.TaskPriority
import com.rajdeepbiswas.quire.core.sync.LocalWriter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskSyncAdapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

/**
 * Phase 5 foundation subset (create, complete, rename, delete) proving the write → outbox → sync path.
 * Scheduling, recurrence, subtasks, lists and tags arrive in slice 6.1.
 */
class TaskRepository @Inject constructor(
    private val dao: TaskDao,
    private val adapter: TaskSyncAdapter,
    private val writer: LocalWriter,
    private val clock: Clock,
) {
    fun observeTasks(): Flow<List<Task>> = dao.observeAll().map { rows -> rows.map { it.toModel() } }

    suspend fun add(title: String): String {
        val now = clock.nowMillis()
        val id = Ids.newId(now)
        writer.save(adapter, null, TaskEntity(id = id, title = title.trim(), createdAt = now, updatedAt = now))
        return id
    }

    suspend fun setDone(id: String, done: Boolean) = update(id) { it.copy(completedAt = if (done) clock.nowMillis() else null) }

    suspend fun rename(id: String, title: String) = update(id) { it.copy(title = title.trim()) }

    suspend fun delete(id: String) = update(id) { it.copy(deletedAt = clock.nowMillis()) }

    suspend fun restore(id: String) = update(id) { it.copy(deletedAt = null) }

    private suspend fun update(id: String, change: (TaskEntity) -> TaskEntity) {
        val before = dao.get(id) ?: return
        writer.save(adapter, before, change(before).copy(updatedAt = clock.nowMillis()))
    }
}

internal fun TaskEntity.toModel() = Task(
    id = id,
    title = title,
    notes = notes,
    priority = TaskPriority.fromStored(priority),
    dueDate = dueDate?.let { LocalDate.ofEpochDay(it.toLong()) },
    dueTime = dueTime?.let { LocalTime.ofSecondOfDay(it * 60L) },
    completedAt = completedAt?.let(Instant::ofEpochMilli),
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)
