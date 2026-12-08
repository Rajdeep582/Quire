package com.rajdeepbiswas.quire.core.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** Local-only ledger of what is registered with AlarmManager (docs/04-reminders.md §3). Never synced. */
@Entity(tableName = "scheduled_alarm")
data class ScheduledAlarmEntity(
    @PrimaryKey val key: String,
    @ColumnInfo(name = "request_code") val requestCode: Int,
    /** task_reminder | event_reminder | alarm | snooze | brief */
    val kind: String,
    @ColumnInfo(name = "owner_id") val ownerId: String,
    @ColumnInfo(name = "fire_at") val fireAt: Long,
    /** notification | alarm */
    val mode: String,
    val title: String = "",
    val body: String = "",
)
