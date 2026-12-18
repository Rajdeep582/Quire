package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.database.dao.ReminderDao
import com.rajdeepbiswas.quire.core.database.dao.SyncRowsDao
import com.rajdeepbiswas.quire.core.database.dao.TaskDao
import com.rajdeepbiswas.quire.core.database.dao.TaskExtrasDao
import com.rajdeepbiswas.quire.core.database.entity.ReminderEntity
import com.rajdeepbiswas.quire.core.database.entity.SubtaskEntity
import com.rajdeepbiswas.quire.core.database.entity.TagEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskListEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskTagEntity
import com.rajdeepbiswas.quire.core.domain.RRule
import com.rajdeepbiswas.quire.core.domain.Recurrence
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.Task
import com.rajdeepbiswas.quire.core.model.TaskDetail
import com.rajdeepbiswas.quire.core.model.TaskList
import com.rajdeepbiswas.quire.core.model.TaskPriority
import com.rajdeepbiswas.quire.core.model.Tag
import com.rajdeepbiswas.quire.core.sync.LocalWriter
import com.rajdeepbiswas.quire.core.sync.adapter.ReminderSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.SubtaskSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TagSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskListSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskTagSyncAdapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/** Everything a task can carry: schedule, priority, list, tags, subtasks, reminders, recurrence. */
data class TaskDraft(
    val title: String,
    val notes: String? = null,
    val priority: TaskPriority = TaskPriority.None,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val recurrence: String? = null,
    val listId: String? = null,
    val deliveryMode: DeliveryMode? = null,
    val reminderOffsetsMin: List<Int> = emptyList(),
)

@Singleton
class TaskRepository @Inject constructor(
    private val dao: TaskDao,
    private val extras: TaskExtrasDao,
    private val rows: SyncRowsDao,
    private val reminderDao: ReminderDao,
    private val adapter: TaskSyncAdapter,
    private val subtaskAdapter: SubtaskSyncAdapter,
    private val listAdapter: TaskListSyncAdapter,
    private val tagAdapter: TagSyncAdapter,
    private val taskTagAdapter: TaskTagSyncAdapter,
    private val reminderAdapter: ReminderSyncAdapter,
    private val writer: LocalWriter,
    private val clock: Clock,
) {
    fun observeTasks(): Flow<List<Task>> = combine(
        dao.observeAll(),
        extras.observeSubtaskCounts(),
        reminderDao.observeOwnersWithReminders(),
        extras.observeLists(),
    ) { tasks, counts, withReminders, lists ->
        val c = counts.associateBy { it.taskId }
        val r = withReminders.toHashSet()
        val l = lists.associate { it.id to it.name }
        tasks.map { t -> t.toModel(c[t.id]?.total ?: 0, c[t.id]?.done ?: 0, t.id in r, t.listId?.let(l::get)) }
    }

    fun observeLists(): Flow<List<TaskList>> = extras.observeLists().map { it.map { l -> l.toModel() } }
    fun observeTags(): Flow<List<Tag>> = extras.observeTags().map { it.map { t -> t.toModel() } }

    fun observeDetail(id: String): Flow<TaskDetail?> = extras.observeTask(id).flatMapLatest { t ->
        if (t == null) {
            flowOf(null)
        } else {
            combine(
                extras.observeSubtasks(id),
                reminderDao.observeFor(id),
                extras.observeTaskTags(),
                extras.observeTags(),
                extras.observeLists(),
            ) { subs, rems, links, tags, lists ->
                val tagIds = links.filter { it.taskId == id }.map { it.tagId }.toSet()
                val list = lists.firstOrNull { it.id == t.listId }
                TaskDetail(
                    task = t.toModel(subs.size, subs.count { it.done }, rems.isNotEmpty(), list?.name),
                    subtasks = subs.map { it.toModel() },
                    reminders = rems.map { it.toModel() },
                    tags = tags.filter { it.id in tagIds }.map { it.toModel() },
                    list = list?.toModel(),
                )
            }
        }
    }

    suspend fun add(title: String): String = create(TaskDraft(title))

    suspend fun create(draft: TaskDraft): String {
        val now = clock.nowMillis()
        val id = Ids.newId(now)
        writer.save(
            adapter, null,
            TaskEntity(
                id = id,
                title = draft.title.trim(),
                notes = draft.notes,
                priority = draft.priority.stored,
                dueDate = draft.dueDate?.toStored(),
                dueTime = draft.dueTime?.toStored(),
                dueZone = if (draft.dueTime != null) clock.zone().id else null,
                recurrence = draft.recurrence,
                recurrenceAnchor = draft.dueDate?.toStored(),
                listId = draft.listId,
                deliveryMode = draft.deliveryMode?.stored,
                createdAt = now,
                updatedAt = now,
            ),
        )
        setReminders(id, draft.reminderOffsetsMin)
        return id
    }

    suspend fun get(id: String): Task? = dao.get(id)?.takeIf { it.deletedAt == null }?.toModel()

    /**
     * Completing a recurring task rolls it forward to the next occurrence instead of closing it
     * (docs/02-prd.md T-07). Returns the new due date when it rolled.
     */
    suspend fun setDone(id: String, done: Boolean): LocalDate? {
        val before = dao.get(id) ?: return null
        val rule = before.recurrence?.let(RRule::parse)
        val due = before.dueDate
        if (done && rule != null && due != null) {
            val anchor = (before.recurrenceAnchor ?: due).toDate()
            val next = Recurrence.next(rule, anchor, due.toDate().plusDays(1))
            if (next != null) {
                writer.save(adapter, before, before.copy(dueDate = next.toStored(), completedAt = null, updatedAt = clock.nowMillis()))
                // Fresh subtasks for the next cycle.
                extras.subtasks(id).filter { it.done }.forEach { st ->
                    writer.save(subtaskAdapter, st, st.copy(done = false, updatedAt = clock.nowMillis()))
                }
                return next
            }
        }
        update(id) { it.copy(completedAt = if (done) clock.nowMillis() else null) }
        return null
    }

    suspend fun rename(id: String, title: String) = update(id) { it.copy(title = title.trim()) }
    suspend fun setNotes(id: String, notes: String?) = update(id) { it.copy(notes = notes?.ifBlank { null }) }
    suspend fun setPriority(id: String, p: TaskPriority) = update(id) { it.copy(priority = p.stored) }
    suspend fun setList(id: String, listId: String?) = update(id) { it.copy(listId = listId) }
    suspend fun setDeliveryMode(id: String, mode: DeliveryMode?) = update(id) { it.copy(deliveryMode = mode?.stored) }

    suspend fun setDue(id: String, date: LocalDate?, time: LocalTime?) = update(id) {
        it.copy(
            dueDate = date?.toStored(),
            dueTime = if (date == null) null else time?.toStored(),
            dueZone = if (date != null && time != null) clock.zone().id else null,
            recurrenceAnchor = if (it.recurrence != null) date?.toStored() else it.recurrenceAnchor,
            recurrence = if (date == null) null else it.recurrence,
        )
    }

    suspend fun setRecurrence(id: String, rrule: String?) = update(id) {
        val due = it.dueDate ?: clock.today().toStored()
        it.copy(recurrence = rrule, dueDate = if (rrule != null) due else it.dueDate, recurrenceAnchor = if (rrule != null) due else null)
    }

    suspend fun delete(id: String) = update(id) { it.copy(deletedAt = clock.nowMillis()) }
    suspend fun restore(id: String) = update(id) { it.copy(deletedAt = null) }

    suspend fun duplicate(id: String): String? {
        val t = dao.get(id) ?: return null
        val newId = create(
            TaskDraft(
                title = t.title, notes = t.notes, priority = TaskPriority.fromStored(t.priority),
                dueDate = t.dueDate?.toDate(), dueTime = t.dueTime?.toTime(), recurrence = t.recurrence, listId = t.listId,
                deliveryMode = DeliveryMode.fromStored(t.deliveryMode),
                reminderOffsetsMin = reminderDao.forOwner(id).mapNotNull { it.offsetMin },
            ),
        )
        extras.subtasks(id).forEach { st ->
            val now = clock.nowMillis()
            writer.save(subtaskAdapter, null, SubtaskEntity(Ids.newId(now), newId, st.title, false, st.sortOrder, now, now))
        }
        extras.taskTags(id).forEach { tt -> setTag(newId, tt.tagId, true) }
        return newId
    }

    // Subtasks
    suspend fun addSubtask(taskId: String, title: String) {
        if (title.isBlank()) return
        val now = clock.nowMillis()
        val last = extrasLastSubtaskKey(taskId)
        writer.save(subtaskAdapter, null, SubtaskEntity(Ids.newId(now), taskId, title.trim(), false, nextSortKey(last), now, now))
    }

    private suspend fun extrasLastSubtaskKey(taskId: String): String? =
        extras.subtasks(taskId).maxOfOrNull { it.sortOrder }

    suspend fun setSubtaskDone(id: String, done: Boolean) = updateRow(subtaskAdapter, rows.getSubtask(id)) { it.copy(done = done, updatedAt = clock.nowMillis()) }
    suspend fun renameSubtask(id: String, title: String) = updateRow(subtaskAdapter, rows.getSubtask(id)) { it.copy(title = title.trim(), updatedAt = clock.nowMillis()) }
    suspend fun deleteSubtask(id: String) = updateRow(subtaskAdapter, rows.getSubtask(id)) { it.copy(deletedAt = clock.nowMillis(), updatedAt = clock.nowMillis()) }

    // Lists & tags
    suspend fun createList(name: String, color: String? = null): String {
        extras.findListByName(name.trim())?.let { return it.id }
        val now = clock.nowMillis()
        val id = Ids.newId(now)
        writer.save(listAdapter, null, TaskListEntity(id, name.trim(), color, nextSortKey(null), now, now))
        return id
    }

    suspend fun renameList(id: String, name: String) = updateRow(listAdapter, rows.getTaskList(id)) { it.copy(name = name.trim(), updatedAt = clock.nowMillis()) }
    suspend fun deleteList(id: String) = updateRow(listAdapter, rows.getTaskList(id)) { it.copy(deletedAt = clock.nowMillis(), updatedAt = clock.nowMillis()) }

    suspend fun createTag(name: String): String {
        val clean = name.trim().removePrefix("#").trim()
        if (clean.isBlank()) return ""
        extras.findTagByName(clean)?.let { return it.id }
        val now = clock.nowMillis()
        val id = Ids.newId(now)
        writer.save(tagAdapter, null, TagEntity(id, clean, null, now, now))
        return id
    }

    suspend fun setTag(taskId: String, tagId: String, on: Boolean) {
        if (tagId.isBlank()) return
        val existing = extras.findTaskTag(taskId, tagId)
        val now = clock.nowMillis()
        when {
            existing == null && on -> writer.save(taskTagAdapter, null, TaskTagEntity(Ids.newId(now), taskId, tagId, now, now))
            existing != null -> writer.save(taskTagAdapter, existing, existing.copy(deletedAt = if (on) null else now, updatedAt = now))
        }
    }

    // Reminders (offset minutes before due)
    suspend fun setReminders(taskId: String, offsetsMin: List<Int>) {
        val now = clock.nowMillis()
        val current = reminderDao.forOwner(taskId)
        val wanted = offsetsMin.distinct()
        current.filter { it.offsetMin !in wanted }.forEach { writer.save(reminderAdapter, it, it.copy(deletedAt = now, updatedAt = now)) }
        val have = current.mapNotNull { it.offsetMin }.toSet()
        wanted.filter { it !in have }.forEach {
            writer.save(reminderAdapter, null, ReminderEntity(Ids.newId(now), "task", taskId, it, null, null, now, now))
        }
    }

    private suspend fun update(id: String, change: (TaskEntity) -> TaskEntity) {
        val before = dao.get(id) ?: return
        writer.save(adapter, before, change(before).copy(updatedAt = clock.nowMillis()))
    }

    private suspend fun <E : com.rajdeepbiswas.quire.core.database.entity.SyncRow> updateRow(
        a: com.rajdeepbiswas.quire.core.sync.SyncAdapter<E>, before: E?, change: (E) -> E,
    ) {
        if (before == null) return
        writer.save(a, before, change(before))
    }
}
