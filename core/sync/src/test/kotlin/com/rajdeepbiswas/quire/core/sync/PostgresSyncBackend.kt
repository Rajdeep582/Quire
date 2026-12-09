package com.rajdeepbiswas.quire.core.sync

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.sql.Connection
import java.util.Properties

/**
 * Test-only [SyncBackend] that calls the real `sync_push` / `sync_pull` SQL on a local Postgres,
 * as a signed-in user (same JSON the Supabase RPC client sends). Prepared by
 * `KEEP=1 bash backend/supabase/tests/run_local.sh`.
 */
class PostgresSyncBackend(private val userId: String) : SyncBackend {
    private val conn: Connection = connect()

    override suspend fun push(ops: List<PushOp>): List<PushResult> {
        val payload = buildJsonArray {
            ops.forEach { op ->
                add(
                    buildJsonObject {
                        put("op_id", op.opId); put("entity", op.entity); put("id", op.id)
                        put("fields", op.fields); put("clocks", op.clocks)
                        op.baseRevision?.let { put("base_revision", it) }
                        op.conflictId?.let { put("conflict_id", it) }
                    },
                )
            }
        }
        return call("select public.sync_push(?::jsonb)", payload.toString()).map { e ->
            val o = e.jsonObject
            PushResult(
                o["op_id"]!!.jsonPrimitive.content,
                when (o["status"]?.jsonPrimitive?.contentOrNull) {
                    "applied" -> PushStatus.Applied
                    "duplicate" -> PushStatus.Duplicate
                    "conflict" -> PushStatus.Conflict
                    else -> PushStatus.ClockSkew
                },
                o["server_seq"]?.jsonPrimitive?.longOrNull,
            )
        }
    }

    override suspend fun pull(since: Long, limit: Int): List<PulledRow> =
        call("select public.sync_pull($since, $limit)").map { PulledRow(it.jsonObject["entity"]!!.jsonPrimitive.content, it.jsonObject["row"] as JsonObject) }

    /** Deletes the auth user (what the delete-account Edge Function does). */
    fun deleteAccount() = admin { it.prepareStatement("delete from auth.users where id = ?::uuid").use { s -> s.setString(1, userId); s.executeUpdate() } }

    fun close() = conn.close()

    private fun call(sql: String, arg: String? = null): JsonArray = synchronized(conn) {
        conn.createStatement().use {
            it.execute("set role authenticated")
            it.execute("select set_config('request.jwt.claim.sub', '$userId', false)")
        }
        val json = conn.prepareStatement(sql).use { st ->
            arg?.let { st.setString(1, it) }
            st.executeQuery().use { rs -> rs.next(); rs.getString(1) }
        }
        conn.createStatement().use { it.execute("reset role") }
        SyncJson.parseToJsonElement(json) as JsonArray
    }

    companion object {
        private const val URL = "jdbc:postgresql://127.0.0.1:54329/quire_it"

        fun available(): Boolean = runCatching { connect().close() }.isSuccess

        /** A fresh signed-up user (row in the stub auth.users). */
        fun newUser(id: String): PostgresSyncBackend {
            admin { it.prepareStatement("insert into auth.users(id) values (?::uuid) on conflict do nothing").use { s -> s.setString(1, id); s.executeUpdate() } }
            return PostgresSyncBackend(id)
        }

        private fun <T> admin(block: (Connection) -> T): T = connect().use(block)

        private fun connect(): Connection =
            org.postgresql.Driver().connect(URL, Properties().apply { setProperty("user", "postgres"); setProperty("connectTimeout", "2") })
                ?: error("no connection")
    }
}
