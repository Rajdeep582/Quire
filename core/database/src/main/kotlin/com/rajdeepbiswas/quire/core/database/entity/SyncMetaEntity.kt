package com.rajdeepbiswas.quire.core.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** Single-row sync cursor and status. */
@Entity(tableName = "sync_meta")
data class SyncMetaEntity(
    @PrimaryKey val id: Int = 0,
    val cursor: Long = 0,
    /** Bumped when the set of synced entities changes → forces a full re-pull. */
    @ColumnInfo(name = "registry_version") val registryVersion: Int = 0,
    @ColumnInfo(name = "last_success_at") val lastSuccessAt: Long? = null,
    @ColumnInfo(name = "last_error") val lastError: String? = null,
    /** Last HLC this device issued or observed. */
    @ColumnInfo(name = "last_hlc") val lastHlc: String? = null,
)
