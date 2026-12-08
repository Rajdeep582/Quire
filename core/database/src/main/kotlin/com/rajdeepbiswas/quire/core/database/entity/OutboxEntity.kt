package com.rajdeepbiswas.quire.core.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/** Durable pending operation (docs/04-sync.md §4). Written in the same transaction as the row change. */
@Entity(tableName = "outbox", indices = [Index("created_at"), Index("entity", "entity_id")])
data class OutboxEntity(
    @PrimaryKey @ColumnInfo(name = "op_id") val opId: String,
    val entity: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    /** JSON object of changed fields. */
    val fields: String,
    /** JSON object field → HLC. */
    val clocks: String,
    @ColumnInfo(name = "base_revision") val baseRevision: Int? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    val attempts: Int = 0,
    @ColumnInfo(name = "last_error") val lastError: String? = null,
)
