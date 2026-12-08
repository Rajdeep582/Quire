package com.rajdeepbiswas.quire.core.sync

import androidx.room3.withWriteTransaction
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.database.QuireDatabase
import com.rajdeepbiswas.quire.core.database.entity.OutboxEntity
import com.rajdeepbiswas.quire.core.database.entity.SyncMetaEntity
import com.rajdeepbiswas.quire.core.database.entity.SyncRow
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import javax.inject.Inject

/**
 * The only way repositories write synced rows: row change + outbox op + HLC stamp in one transaction
 * (docs/04-sync.md §1.1). Then a debounced sync is requested.
 */
class LocalWriter @Inject constructor(
    private val db: QuireDatabase,
    private val hlcSource: HlcSource,
    private val clock: Clock,
    private val trigger: SyncTrigger,
) {
    suspend fun <E : SyncRow> save(adapter: SyncAdapter<E>, before: E?, after: E) {
        val hlc = hlcSource.get()
        val wrote = db.withWriteTransaction {
            var changed = adapter.changedFields(before, after)
            if (changed.isEmpty()) return@withWriteTransaction false
            var baseRevision: Int? = null
            if (adapter.revisioned) {
                // Coalesce pending ops for this row so they share the last server revision.
                val pending = db.outboxDao().opsFor(adapter.entity, adapter.idOf(after))
                baseRevision = pending.firstOrNull()?.baseRevision ?: before?.let(adapter::revisionOf)
                val merged = pending.fold(JsonObject(emptyMap())) { acc, op -> JsonObject(acc + SyncJson.parseToJsonElement(op.fields).jsonObject) }
                changed = JsonObject(merged + changed)
                if (pending.isNotEmpty()) db.outboxDao().delete(pending.map { it.opId })
            }
            val stamp = hlc.next().toString()
            val clocks = JsonObject(changed.mapValues { JsonPrimitive(stamp) })
            val previous = before?.fieldClock?.let { SyncJson.parseToJsonElement(it).jsonObject } ?: JsonObject(emptyMap())
            val fieldClock = SyncJson.encodeToString(JsonObject.serializer(), JsonObject(previous + clocks))
            adapter.store(adapter.withMeta(after, fieldClock, before?.serverSeq ?: 0, SyncRow.PENDING))
            db.outboxDao().insert(
                OutboxEntity(
                    opId = Ids.newId(clock.nowMillis()),
                    entity = adapter.entity,
                    entityId = adapter.idOf(after),
                    fields = SyncJson.encodeToString(JsonObject.serializer(), changed),
                    clocks = SyncJson.encodeToString(JsonObject.serializer(), clocks),
                    createdAt = clock.nowMillis(),
                    baseRevision = baseRevision,
                ),
            )
            val meta = db.syncMetaDao().get() ?: SyncMetaEntity()
            db.syncMetaDao().upsert(meta.copy(lastHlc = stamp))
            true
        }
        if (wrote) trigger.requestSync()
    }
}
