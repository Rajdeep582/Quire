package com.rajdeepbiswas.quire.core.testing

import com.rajdeepbiswas.quire.core.sync.PulledRow
import com.rajdeepbiswas.quire.core.sync.PushOp
import com.rajdeepbiswas.quire.core.sync.PushResult
import com.rajdeepbiswas.quire.core.sync.PushStatus
import com.rajdeepbiswas.quire.core.sync.SyncBackend
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

/**
 * In-memory Kotlin twin of `sync_push`/`sync_pull` (same field-LWW rules, same gap-free sequence).
 * Contract-tested against the real SQL in backend/supabase/tests. One instance = one user's cloud.
 */
class FakeSyncBackend(private val serverNowMillis: () -> Long = { Long.MAX_VALUE / 4 }) : SyncBackend {
    private data class Row(val entity: String, val values: Map<String, Any?>, val clocks: Map<String, String>, val seq: Long)

    private val rows = linkedMapOf<String, Row>()
    private val applied = mutableSetOf<String>()
    private var seq = 0L

    /** When true every call throws IOException (simulated network partition). */
    var offline = false

    private val lock = Mutex()

    override suspend fun push(ops: List<PushOp>): List<PushResult> = lock.withLock {
        if (offline) throw IOException("offline")
        ops.map { op ->
            if (op.opId in applied) return@map PushResult(op.opId, PushStatus.Duplicate, null)
            val clocks = op.clocks.mapValues { it.value.jsonPrimitive.content }
            if (clocks.values.any { it.take(16).toLong() > serverNowMillis() + 300_000 }) {
                return@map PushResult(op.opId, PushStatus.ClockSkew, null)
            }
            val fields = op.fields.filterKeys { it !in setOf("id", "user_id", "server_seq", "field_clock") }
            val existing = rows[op.id]
            val values: MutableMap<String, Any?>
            val merged: MutableMap<String, String>
            if (existing == null) {
                values = fields.toMutableMap()
                merged = clocks.toMutableMap()
            } else {
                values = existing.values.toMutableMap()
                merged = existing.clocks.toMutableMap()
                for ((k, v) in fields) {
                    val c = clocks[k] ?: continue
                    val prev = merged[k]
                    if (prev == null || c > prev) {
                        values[k] = v
                        merged[k] = c
                    }
                }
            }
            seq += 1
            rows[op.id] = Row(op.entity, values, merged, seq)
            applied += op.opId
            PushResult(op.opId, PushStatus.Applied, seq)
        }
    }

    override suspend fun pull(since: Long, limit: Int): List<PulledRow> = lock.withLock {
        if (offline) throw IOException("offline")
        rows.entries.filter { it.value.seq > since }.sortedBy { it.value.seq }.take(limit).map { (id, r) ->
            @Suppress("UNCHECKED_CAST")
            val json = (r.values as Map<String, kotlinx.serialization.json.JsonElement>) +
                mapOf(
                    "id" to JsonPrimitive(id),
                    "server_seq" to JsonPrimitive(r.seq),
                    "field_clock" to JsonObject(r.clocks.mapValues { JsonPrimitive(it.value) }),
                )
            PulledRow(r.entity, JsonObject(json))
        }
    }

    fun valueOf(id: String, field: String): String? =
        (rows[id]?.values?.get(field) as? kotlinx.serialization.json.JsonElement)?.let { (it as? JsonPrimitive)?.contentOrNull }

    val lastSeq: Long get() = seq
}
