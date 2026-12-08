package com.rajdeepbiswas.quire.core.sync

import com.rajdeepbiswas.quire.core.database.entity.SyncRow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Bridges one Room entity to the generic sync engine. Rows are handled as JSON with cloud column
 * names, so diffing and field-level merging are generic (docs/04-sync.md §7).
 */
abstract class SyncAdapter<E : SyncRow>(
    val entity: String,
    private val serializer: KSerializer<E>,
) {
    abstract suspend fun load(id: String): E?
    abstract suspend fun store(row: E)

    /** Returns a copy of [row] carrying the given sync metadata. */
    abstract fun withMeta(row: E, fieldClock: String, serverSeq: Long, syncState: String): E
    abstract fun idOf(row: E): String

    /**
     * Opaque, revision-checked rows (diary): never field-merged. Local edits carry the last server
     * revision; on conflict the server keeps a conflicted copy (docs/04-sync.md §7).
     */
    open val revisioned: Boolean = false
    open fun revisionOf(row: E): Int? = null

    fun toJson(row: E): JsonObject = SyncJson.encodeToJsonElement(serializer, row).jsonObject
    fun fromJson(json: JsonObject): E = SyncJson.decodeFromJsonElement(serializer, json)

    /** Fields whose values differ between [before] and [after] (all fields when [before] is null). */
    fun changedFields(before: E?, after: E): JsonObject {
        val a = toJson(after)
        if (before == null) return JsonObject(a - "id")
        val b = toJson(before)
        return JsonObject(a.filter { (k, v) -> k != "id" && b[k] != v })
    }

    /**
     * Applies a server row. A local field wins only if its clock is newer than the server's clock
     * for that field (i.e. a local edit still waiting in the outbox).
     */
    suspend fun applyRemote(remote: JsonObject, hlc: HlcGenerator, hasPendingOps: Boolean = false) {
        val id = remote["id"]?.jsonPrimitive?.contentOrNull ?: return
        val remoteClocks = remote["field_clock"] as? JsonObject ?: JsonObject(emptyMap())
        val serverSeq = remote["server_seq"]?.jsonPrimitive?.longOrNull ?: 0
        remoteClocks.values.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            .maxOrNull()?.let { hlc.receive(Hlc.parse(it)) }

        val local = load(id)
        val remoteValues = JsonObject(remote - "field_clock" - "server_seq")
        if (revisioned) {
            if (local != null && hasPendingOps) return
            store(withMeta(fromJson(remoteValues), SyncJson.encodeToString(JsonObject.serializer(), remoteClocks), serverSeq, SyncRow.SYNCED))
            return
        }
        if (local == null) {
            val decoded = fromJson(remoteValues)
            store(withMeta(decoded, SyncJson.encodeToString(JsonObject.serializer(), remoteClocks), serverSeq, SyncRow.SYNCED))
            return
        }
        val localJson = toJson(local)
        val localClocks = SyncJson.parseToJsonElement(local.fieldClock).jsonObject
        val merged = localJson.toMutableMap()
        val mergedClocks = localClocks.toMutableMap()
        var localStillNewer = false
        for ((field, value) in remoteValues) {
            if (field !in localJson) continue
            val rc = remoteClocks[field]?.jsonPrimitive?.contentOrNull
            val lc = localClocks[field]?.jsonPrimitive?.contentOrNull
            if (lc != null && (rc == null || lc > rc)) {
                localStillNewer = true
            } else {
                merged[field] = value
                if (rc != null) mergedClocks[field] = JsonPrimitive(rc)
            }
        }
        val state = if (localStillNewer) SyncRow.PENDING else SyncRow.SYNCED
        store(withMeta(fromJson(JsonObject(merged)), SyncJson.encodeToString(JsonObject.serializer(), JsonObject(mergedClocks)), serverSeq, state))
    }
}

val SyncJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = true
    encodeDefaults = true
}

