package com.rajdeepbiswas.quire.core.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Local task row (docs/04-data-model.md §2). Serial names match the cloud columns so the sync layer
 * can diff and merge rows field-by-field as JSON.
 */
@Serializable
@Entity(
    tableName = "task",
    indices = [Index("due_date", "due_time"), Index("completed_at"), Index("list_id"), Index("deleted_at")],
)
data class TaskEntity(
    @PrimaryKey @SerialName("id") val id: String,
    @SerialName("title") val title: String = "",
    @SerialName("notes") val notes: String? = null,
    @SerialName("priority") val priority: Int = 4,
    @ColumnInfo(name = "due_date") @SerialName("due_date") val dueDate: Int? = null,
    @ColumnInfo(name = "due_time") @SerialName("due_time") val dueTime: Int? = null,
    @ColumnInfo(name = "due_zone") @SerialName("due_zone") val dueZone: String? = null,
    @ColumnInfo(name = "completed_at") @SerialName("completed_at") val completedAt: Long? = null,
    @SerialName("recurrence") val recurrence: String? = null,
    @ColumnInfo(name = "recurrence_anchor") @SerialName("recurrence_anchor") val recurrenceAnchor: Int? = null,
    @ColumnInfo(name = "list_id") @SerialName("list_id") val listId: String? = null,
    @ColumnInfo(name = "sort_order") @SerialName("sort_order") val sortOrder: String = "",
    @ColumnInfo(name = "delivery_mode") @SerialName("delivery_mode") val deliveryMode: String? = null,
    @ColumnInfo(name = "created_at") @SerialName("created_at") override val createdAt: Long = 0,
    @ColumnInfo(name = "updated_at") @SerialName("updated_at") override val updatedAt: Long = 0,
    @ColumnInfo(name = "deleted_at") @SerialName("deleted_at") override val deletedAt: Long? = null,
    @SerialName("version") override val version: Int = 1,
    @ColumnInfo(name = "device_id") @SerialName("device_id") override val deviceId: String = "",
    @ColumnInfo(name = "field_clock") @Transient override val fieldClock: String = "{}",
    @ColumnInfo(name = "server_seq") @Transient override val serverSeq: Long = 0,
    @ColumnInfo(name = "sync_state") @Transient override val syncState: String = SyncRow.SYNCED,
) : SyncRow
