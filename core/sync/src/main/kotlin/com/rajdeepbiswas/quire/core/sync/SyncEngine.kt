package com.rajdeepbiswas.quire.core.sync

import androidx.room3.withWriteTransaction
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.QLog
import com.rajdeepbiswas.quire.core.database.QuireDatabase
import com.rajdeepbiswas.quire.core.database.entity.SyncMetaEntity
import com.rajdeepbiswas.quire.core.model.SyncState
import com.rajdeepbiswas.quire.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

enum class SyncOutcome { Success, NotSignedIn, Retry }

/** Push outbox → pull since cursor (docs/04-sync.md §4–5). Safe to call concurrently (serialized). */
@Singleton
class SyncEngine @Inject constructor(
    private val db: QuireDatabase,
    private val registry: SyncRegistry,
    private val backend: SyncBackend,
    private val hlcSource: HlcSource,
    private val clock: Clock,
) {
    private val mutex = Mutex()
    private val state = MutableStateFlow(SyncState.Idle)

    val status: Flow<SyncStatus> = combine(state, db.outboxDao().observeCount(), db.syncMetaDao().observe()) { s, pending, meta ->
        SyncStatus(state = s, pendingChanges = pending, lastSuccessAtMillis = meta?.lastSuccessAt, lastError = meta?.lastError)
    }

    suspend fun syncOnce(): SyncOutcome = mutex.withLock {
        state.value = SyncState.Syncing
        try {
            val pushError = push()
            pull()
            if (pushError != null) {
                updateMeta { it.copy(lastError = pushError) }
                state.value = SyncState.Error
                SyncOutcome.Retry
            } else {
                updateMeta { it.copy(lastSuccessAt = clock.nowMillis(), lastError = null) }
                state.value = SyncState.Idle
                SyncOutcome.Success
            }
        } catch (e: SyncAuthException) {
            state.value = SyncState.Idle
            SyncOutcome.NotSignedIn
        } catch (e: IOException) {
            QLog.w(TAG, "sync offline", e)
            state.value = SyncState.Offline
            SyncOutcome.Retry
        } catch (e: Exception) {
            QLog.e(TAG, "sync failed", e)
            updateMeta { it.copy(lastError = e::class.simpleName ?: "error") }
            state.value = SyncState.Error
            SyncOutcome.Retry
        }
    }

    suspend fun resetClock() = hlcSource.reset()

    private suspend fun push(): String? {
        var permanentError: String? = null
        while (true) {
            val batch = db.outboxDao().oldest(PUSH_BATCH)
            if (batch.isEmpty()) return permanentError
            val byOpId = batch.associateBy { it.opId }
            val results = backend.push(
                batch.map {
                    PushOp(
                        opId = it.opId,
                        entity = it.entity,
                        id = it.entityId,
                        fields = SyncJson.parseToJsonElement(it.fields).jsonObject,
                        clocks = SyncJson.parseToJsonElement(it.clocks).jsonObject,
                        baseRevision = it.baseRevision,
                        // Conflicted diary copies take the op id as their new row id (idempotent on retry).
                        conflictId = if (it.entity == "diary_entry") it.opId else null,
                    )
                },
            )
            val skewed = results.filter { it.status == PushStatus.ClockSkew }.map { it.opId }
            val failedConflicts = results.filter {
                it.status == PushStatus.Conflict && byOpId[it.opId]?.entity != "diary_entry"
            }.map { it.opId }
            val parked = (skewed + failedConflicts).toSet()
            val done = results.filter { it.opId !in parked }.map { it.opId }
            if (done.isNotEmpty()) db.outboxDao().delete(done)
            if (skewed.isNotEmpty()) {
                db.outboxDao().markFailed(skewed, "clock_skew")
                hlcSource.resetOnSkew()
                permanentError = "clock_skew"
            }
            if (failedConflicts.isNotEmpty()) {
                db.outboxDao().markFailed(failedConflicts, "conflict")
                permanentError = "conflict"
            }
            if (batch.size < PUSH_BATCH) return permanentError
        }
    }

    private suspend fun pull() {
        val hlc = hlcSource.get()
        val meta = db.syncMetaDao().get() ?: SyncMetaEntity()
        var cursor = if (meta.registryVersion == SyncRegistry.VERSION) meta.cursor else 0L
        while (true) {
            val rows = backend.pull(cursor, PULL_PAGE)
            if (rows.isEmpty()) return
            db.withWriteTransaction {
                for (row in rows) {
                    val adapter = registry[row.entity] ?: continue
                    val rid = row.row["id"]?.jsonPrimitive?.content
                    val pending = adapter.revisioned && rid != null && db.outboxDao().pendingFor(row.entity, rid) > 0
                    adapter.applyRemote(row.row, hlc, pending)
                    cursor = maxOf(cursor, row.row.serverSeq())
                }
                val current = db.syncMetaDao().get() ?: SyncMetaEntity()
                db.syncMetaDao().upsert(
                    current.copy(cursor = cursor, registryVersion = SyncRegistry.VERSION, lastHlc = hlc.current().toString()),
                )
            }
            if (rows.size < PULL_PAGE) return
        }
    }

    private suspend fun updateMeta(change: (SyncMetaEntity) -> SyncMetaEntity) {
        db.withWriteTransaction {
            db.syncMetaDao().upsert(change(db.syncMetaDao().get() ?: SyncMetaEntity()))
        }
    }

    private fun JsonObject.serverSeq(): Long = this["server_seq"]?.jsonPrimitive?.longOrNull ?: 0

    companion object {
        private const val TAG = "SyncEngine"
        const val PUSH_BATCH = 200
        const val PULL_PAGE = 500
    }
}
