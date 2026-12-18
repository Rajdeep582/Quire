package com.rajdeepbiswas.quire.core.database.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import com.rajdeepbiswas.quire.core.database.entity.AlarmEntity
import com.rajdeepbiswas.quire.core.database.entity.DiaryEntryEntity
import com.rajdeepbiswas.quire.core.database.entity.DiaryKeyringEntity
import com.rajdeepbiswas.quire.core.database.entity.EventEntity
import com.rajdeepbiswas.quire.core.database.entity.EventOverrideEntity
import com.rajdeepbiswas.quire.core.database.entity.NoteEntity
import com.rajdeepbiswas.quire.core.database.entity.NoteLinkEntity
import com.rajdeepbiswas.quire.core.database.entity.ReminderEntity
import com.rajdeepbiswas.quire.core.database.entity.ScheduledAlarmEntity
import com.rajdeepbiswas.quire.core.database.entity.SettingsSyncedEntity
import com.rajdeepbiswas.quire.core.database.entity.SubtaskEntity
import com.rajdeepbiswas.quire.core.database.entity.TagEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskListEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskTagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskExtrasDao {
    @Query("SELECT * FROM task WHERE id = :id AND deleted_at IS NULL")
    fun observeTask(id: String): Flow<TaskEntity?>

    @Query("SELECT * FROM subtask WHERE task_id = :taskId AND deleted_at IS NULL ORDER BY sort_order, created_at")
    fun observeSubtasks(taskId: String): Flow<List<SubtaskEntity>>

    @Query("SELECT * FROM subtask WHERE task_id = :taskId AND deleted_at IS NULL ORDER BY sort_order")
    suspend fun subtasks(taskId: String): List<SubtaskEntity>

    @Query("SELECT task_id, COUNT(*) AS total, SUM(CASE WHEN done THEN 1 ELSE 0 END) AS done FROM subtask WHERE deleted_at IS NULL GROUP BY task_id")
    fun observeSubtaskCounts(): Flow<List<SubtaskCount>>

    @Query("SELECT * FROM task_list WHERE deleted_at IS NULL ORDER BY sort_order, name")
    fun observeLists(): Flow<List<TaskListEntity>>

    @Query("SELECT * FROM tag WHERE deleted_at IS NULL ORDER BY name")
    fun observeTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM task_tag WHERE deleted_at IS NULL")
    fun observeTaskTags(): Flow<List<TaskTagEntity>>

    @Query("SELECT * FROM task_tag WHERE task_id = :taskId AND tag_id = :tagId LIMIT 1")
    suspend fun findTaskTag(taskId: String, tagId: String): TaskTagEntity?

    @Query("SELECT * FROM task_tag WHERE task_id = :taskId AND deleted_at IS NULL")
    suspend fun taskTags(taskId: String): List<TaskTagEntity>

    @Query("SELECT * FROM task_list WHERE lower(name) = lower(:name) AND deleted_at IS NULL LIMIT 1")
    suspend fun findListByName(name: String): TaskListEntity?

    @Query("SELECT * FROM tag WHERE lower(name) = lower(:name) AND deleted_at IS NULL LIMIT 1")
    suspend fun findTagByName(name: String): TagEntity?

    @Query("SELECT * FROM task WHERE deleted_at IS NULL")
    suspend fun allTasks(): List<TaskEntity>

    @Query("SELECT * FROM task WHERE deleted_at IS NULL AND (title LIKE '%' || :q || '%' OR notes LIKE '%' || :q || '%') LIMIT 50")
    suspend fun searchTasks(q: String): List<TaskEntity>
}

data class SubtaskCount(
    @androidx.room3.ColumnInfo(name = "task_id") val taskId: String,
    val total: Int,
    val done: Int,
)

@Dao
interface EventDao {
    @Query("SELECT * FROM event WHERE deleted_at IS NULL")
    fun observeAll(): Flow<List<EventEntity>>

    @Query("SELECT * FROM event WHERE deleted_at IS NULL")
    suspend fun all(): List<EventEntity>

    @Query("SELECT * FROM event WHERE id = :id")
    fun observe(id: String): Flow<EventEntity?>

    @Query("SELECT * FROM event_override WHERE deleted_at IS NULL")
    fun observeOverrides(): Flow<List<EventOverrideEntity>>

    @Query("SELECT * FROM event_override WHERE event_id = :eventId AND deleted_at IS NULL")
    fun observeOverridesFor(eventId: String): Flow<List<EventOverrideEntity>>

    @Query("SELECT * FROM event_override WHERE deleted_at IS NULL")
    suspend fun allOverrides(): List<EventOverrideEntity>

    @Query("SELECT * FROM event_override WHERE event_id = :eventId AND original_start = :originalStart LIMIT 1")
    suspend fun findOverride(eventId: String, originalStart: Long): EventOverrideEntity?

    @Query("SELECT * FROM event WHERE deleted_at IS NULL AND (title LIKE '%' || :q || '%' OR description LIKE '%' || :q || '%' OR location LIKE '%' || :q || '%') LIMIT 50")
    suspend fun search(q: String): List<EventEntity>
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminder WHERE owner_id = :ownerId AND deleted_at IS NULL ORDER BY offset_min")
    fun observeFor(ownerId: String): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminder WHERE owner_id = :ownerId AND deleted_at IS NULL")
    suspend fun forOwner(ownerId: String): List<ReminderEntity>

    @Query("SELECT * FROM reminder WHERE deleted_at IS NULL")
    suspend fun all(): List<ReminderEntity>

    @Query("SELECT DISTINCT owner_id FROM reminder WHERE deleted_at IS NULL")
    fun observeOwnersWithReminders(): Flow<List<String>>
}

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarm WHERE deleted_at IS NULL ORDER BY time_min")
    fun observeAll(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarm WHERE deleted_at IS NULL")
    suspend fun all(): List<AlarmEntity>

    @Query("UPDATE alarm SET enabled = 0, updated_at = :now WHERE id = :id AND days_mask = 0")
    suspend fun disableIfOneShot(id: String, now: Long)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM note WHERE deleted_at IS NULL ORDER BY pinned DESC, updated_at DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM note WHERE id = :id")
    fun observe(id: String): Flow<NoteEntity?>

    @Query("SELECT * FROM note_link WHERE deleted_at IS NULL AND (note_id = :id OR target_id = :id)")
    fun observeLinks(id: String): Flow<List<NoteLinkEntity>>

    @Query("SELECT * FROM note_link WHERE note_id = :noteId AND target_id = :targetId LIMIT 1")
    suspend fun findLink(noteId: String, targetId: String): NoteLinkEntity?

    @Query("SELECT * FROM note WHERE deleted_at IS NULL AND (title LIKE '%' || :q || '%' OR body LIKE '%' || :q || '%') LIMIT 50")
    suspend fun search(q: String): List<NoteEntity>

    @Query("SELECT * FROM note WHERE deleted_at IS NULL")
    suspend fun all(): List<NoteEntity>
}

@Dao
interface DiaryDao {
    @Query("SELECT * FROM diary_entry WHERE deleted_at IS NULL ORDER BY entry_date DESC, created_at DESC")
    fun observeAll(): Flow<List<DiaryEntryEntity>>

    @Query("SELECT * FROM diary_entry WHERE deleted_at IS NULL")
    suspend fun all(): List<DiaryEntryEntity>

    @Query("SELECT * FROM diary_keyring WHERE deleted_at IS NULL LIMIT 1")
    fun observeKeyring(): Flow<DiaryKeyringEntity?>

    @Query("SELECT * FROM diary_keyring WHERE deleted_at IS NULL LIMIT 1")
    suspend fun keyring(): DiaryKeyringEntity?
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings_synced WHERE deleted_at IS NULL LIMIT 1")
    fun observe(): Flow<SettingsSyncedEntity?>

    @Query("SELECT * FROM settings_synced WHERE deleted_at IS NULL LIMIT 1")
    suspend fun get(): SettingsSyncedEntity?
}

@Dao
interface ScheduledAlarmDao {
    @Query("SELECT * FROM scheduled_alarm")
    suspend fun all(): List<ScheduledAlarmEntity>

    @Query("SELECT * FROM scheduled_alarm WHERE `key` = :key")
    suspend fun get(key: String): ScheduledAlarmEntity?

    @Upsert
    suspend fun upsert(row: ScheduledAlarmEntity)

    @Query("DELETE FROM scheduled_alarm WHERE `key` = :key")
    suspend fun delete(key: String)

    @Query("DELETE FROM scheduled_alarm")
    suspend fun deleteAll()
}
