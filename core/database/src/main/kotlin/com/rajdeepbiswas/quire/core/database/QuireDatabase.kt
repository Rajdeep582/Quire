package com.rajdeepbiswas.quire.core.database

import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.rajdeepbiswas.quire.core.database.dao.OutboxDao
import com.rajdeepbiswas.quire.core.database.dao.SyncMetaDao
import com.rajdeepbiswas.quire.core.database.dao.TaskDao
import com.rajdeepbiswas.quire.core.database.dao.TaskExtrasDao
import com.rajdeepbiswas.quire.core.database.dao.EventDao
import com.rajdeepbiswas.quire.core.database.dao.ReminderDao
import com.rajdeepbiswas.quire.core.database.dao.AlarmDao
import com.rajdeepbiswas.quire.core.database.dao.NoteDao
import com.rajdeepbiswas.quire.core.database.dao.DiaryDao
import com.rajdeepbiswas.quire.core.database.dao.SettingsDao
import com.rajdeepbiswas.quire.core.database.dao.ScheduledAlarmDao
import com.rajdeepbiswas.quire.core.database.dao.SyncRowsDao
import com.rajdeepbiswas.quire.core.database.entity.OutboxEntity
import com.rajdeepbiswas.quire.core.database.entity.SyncMetaEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity
import com.rajdeepbiswas.quire.core.database.entity.SubtaskEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskListEntity
import com.rajdeepbiswas.quire.core.database.entity.TagEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskTagEntity
import com.rajdeepbiswas.quire.core.database.entity.EventEntity
import com.rajdeepbiswas.quire.core.database.entity.EventOverrideEntity
import com.rajdeepbiswas.quire.core.database.entity.ReminderEntity
import com.rajdeepbiswas.quire.core.database.entity.AlarmEntity
import com.rajdeepbiswas.quire.core.database.entity.NoteEntity
import com.rajdeepbiswas.quire.core.database.entity.NoteLinkEntity
import com.rajdeepbiswas.quire.core.database.entity.DiaryEntryEntity
import com.rajdeepbiswas.quire.core.database.entity.DiaryKeyringEntity
import com.rajdeepbiswas.quire.core.database.entity.SettingsSyncedEntity
import com.rajdeepbiswas.quire.core.database.entity.ScheduledAlarmEntity

/**
 * Local source of truth. Version bumps after the first release need a Migration + MigrationTest
 * (docs/04-data-model.md §5).
 */
@Database(
    entities = [
        TaskEntity::class, SubtaskEntity::class, TaskListEntity::class, TagEntity::class, TaskTagEntity::class, EventEntity::class, EventOverrideEntity::class, ReminderEntity::class, AlarmEntity::class, NoteEntity::class, NoteLinkEntity::class, DiaryEntryEntity::class, DiaryKeyringEntity::class, SettingsSyncedEntity::class,
        ScheduledAlarmEntity::class, OutboxEntity::class, SyncMetaEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class QuireDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun outboxDao(): OutboxDao
    abstract fun syncMetaDao(): SyncMetaDao
    abstract fun taskExtras(): TaskExtrasDao
    abstract fun event(): EventDao
    abstract fun reminder(): ReminderDao
    abstract fun alarm(): AlarmDao
    abstract fun note(): NoteDao
    abstract fun diary(): DiaryDao
    abstract fun settings(): SettingsDao
    abstract fun scheduledAlarm(): ScheduledAlarmDao
    abstract fun syncRows(): SyncRowsDao

    companion object {
        const val NAME = "quire.db"
    }
}
