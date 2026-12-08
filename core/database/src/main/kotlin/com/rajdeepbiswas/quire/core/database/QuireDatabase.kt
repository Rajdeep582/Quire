package com.rajdeepbiswas.quire.core.database

import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.rajdeepbiswas.quire.core.database.dao.OutboxDao
import com.rajdeepbiswas.quire.core.database.dao.SyncMetaDao
import com.rajdeepbiswas.quire.core.database.dao.TaskDao
import com.rajdeepbiswas.quire.core.database.entity.OutboxEntity
import com.rajdeepbiswas.quire.core.database.entity.SyncMetaEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity

/**
 * Local source of truth. Version bumps need a Migration + MigrationTest (docs/04-data-model.md §5).
 * Entities for events, reminders, alarms, notes and diary arrive with their Phase 6 slices.
 */
@Database(
    entities = [TaskEntity::class, OutboxEntity::class, SyncMetaEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class QuireDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun outboxDao(): OutboxDao
    abstract fun syncMetaDao(): SyncMetaDao

    companion object {
        const val NAME = "quire.db"
    }
}
