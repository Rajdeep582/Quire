package com.rajdeepbiswas.quire.core.sync.remote

import com.rajdeepbiswas.quire.core.sync.PulledRow
import com.rajdeepbiswas.quire.core.sync.PushOp
import com.rajdeepbiswas.quire.core.sync.PushResult
import com.rajdeepbiswas.quire.core.sync.PushStatus
import com.rajdeepbiswas.quire.core.sync.SyncAuthException
import com.rajdeepbiswas.quire.core.sync.SyncBackend
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import javax.inject.Inject

/** Calls the `sync_push` / `sync_pull` RPCs (backend/supabase/migrations). */
class SupabaseSyncBackend @Inject constructor(private val client: SupabaseClient) : SyncBackend {

    override suspend fun push(ops: List<PushOp>): List<PushResult> {
        requireSession()
        val payload = buildJsonObject {
            put(
                "ops",
                buildJsonArray {
                    ops.forEach { op ->
                        add(
                            buildJsonObject {
                                put("op_id", op.opId)
                                put("entity", op.entity)
                                put("id", op.id)
                                put("fields", op.fields)
                                put("clocks", op.clocks)
                                op.baseRevision?.let { put("base_revision", it) }
                                op.conflictId?.let { put("conflict_id", it) }
                            },
                        )
                    }
                },
            )
        }
        val result = try {
            client.postgrest.rpc("sync_push", payload).decodeAs<JsonArray>()
        } catch (e: RestException) {
            if (e.statusCode == 401 || e.statusCode == 403) throw SyncAuthException("Unauthorized (${e.statusCode})")
            throw e
        }
        return result.map { element ->
            val o = element.jsonObject
            PushResult(
                opId = o["op_id"]!!.jsonPrimitive.content,
                status = when (o["status"]?.jsonPrimitive?.contentOrNull) {
                    "applied" -> PushStatus.Applied
                    "duplicate" -> PushStatus.Duplicate
                    "conflict" -> PushStatus.Conflict
                    else -> PushStatus.ClockSkew
                },
                serverSeq = o["server_seq"]?.jsonPrimitive?.longOrNull,
            )
        }
    }

    override suspend fun pull(since: Long, limit: Int): List<PulledRow> {
        requireSession()
        val result = try {
            client.postgrest.rpc(
                "sync_pull",
                buildJsonObject {
                    put("since", since)
                    put("max_rows", limit)
                },
            ).decodeAs<JsonArray>()
        } catch (e: RestException) {
            if (e.statusCode == 401 || e.statusCode == 403) throw SyncAuthException("Unauthorized (${e.statusCode})")
            throw e
        }
        return result.map {
            val o = it.jsonObject
            PulledRow(o["entity"]!!.jsonPrimitive.content, o["row"] as JsonObject)
        }
    }

    private fun requireSession() {
        if (client.auth.currentSessionOrNull() == null) throw SyncAuthException("No session")
    }
}
