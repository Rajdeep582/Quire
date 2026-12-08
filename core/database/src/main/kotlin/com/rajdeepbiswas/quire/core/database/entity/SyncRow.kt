package com.rajdeepbiswas.quire.core.database.entity

/** Columns every synced table carries (docs/04-data-model.md §1). */
interface SyncRow {
    val createdAt: Long
    val updatedAt: Long
    val deletedAt: Long?
    val version: Int
    val deviceId: String
    /** JSON map field → HLC string. */
    val fieldClock: String
    val serverSeq: Long
    val syncState: String

    companion object {
        const val SYNCED = "synced"
        const val PENDING = "pending"
        const val CONFLICT = "conflict"
    }
}
