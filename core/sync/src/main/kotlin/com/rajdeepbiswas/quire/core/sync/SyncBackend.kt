package com.rajdeepbiswas.quire.core.sync

import kotlinx.serialization.json.JsonObject

/** Server contract (backend/supabase/migrations: sync_push / sync_pull). Fake in core:testing. */
interface SyncBackend {
    suspend fun push(ops: List<PushOp>): List<PushResult>
    suspend fun pull(since: Long, limit: Int): List<PulledRow>
}

data class PushOp(
    val opId: String,
    val entity: String,
    val id: String,
    val fields: JsonObject,
    val clocks: JsonObject,
    val baseRevision: Int? = null,
    val conflictId: String? = null,
)

data class PushResult(val opId: String, val status: PushStatus, val serverSeq: Long?)

enum class PushStatus { Applied, Duplicate, Conflict, ClockSkew }

data class PulledRow(val entity: String, val row: JsonObject)

class SyncAuthException(message: String) : Exception(message)
