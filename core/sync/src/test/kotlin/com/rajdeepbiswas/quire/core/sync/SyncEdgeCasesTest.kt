package com.rajdeepbiswas.quire.core.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.database.QuireDatabase
import com.rajdeepbiswas.quire.core.database.entity.DiaryEntryEntity
import com.rajdeepbiswas.quire.core.database.entity.DiaryKeyringEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity
import com.rajdeepbiswas.quire.core.sync.adapter.DiaryEntrySyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.DiaryKeyringSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskSyncAdapter
import com.rajdeepbiswas.quire.core.testing.FakeClock
import com.rajdeepbiswas.quire.core.testing.FakeSyncBackend
import com.rajdeepbiswas.quire.core.testing.inMemoryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SyncEdgeCasesTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    private fun device(clock: FakeClock, backend: SyncBackend, name: String): Triple<QuireDatabase, LocalWriter, SyncEngine> {
        val db = inMemoryDatabase(context)
        val hlc = HlcSource(object : DeviceIdProvider { override val value = name }, clock, db.syncMetaDao())
        val writer = LocalWriter(db, hlc, clock) {}
        val registry = SyncRegistry(
            setOf(
                TaskSyncAdapter(db.taskDao()),
                DiaryEntrySyncAdapter(db),
                DiaryKeyringSyncAdapter(db),
            ),
        )
        return Triple(db, writer, SyncEngine(db, registry, backend, hlc, clock))
    }

    @Test
    fun `diary offline edits coalesce into single outbox op preserving baseRevision`() = runBlocking {
        val cloud = FakeSyncBackend()
        val clock = FakeClock()
        val (db, writer, engine) = device(clock, cloud, "devA")
        try {
            val diary = DiaryEntrySyncAdapter(db)
            val v1 = DiaryEntryEntity(id = "d1", entryDate = 20261209, ciphertext = "first", keyVersion = 0, revision = 1, createdAt = 1, updatedAt = 1)
            writer.save(diary, null, v1)
            engine.syncOnce()
            assertEquals(0, db.outboxDao().observeCount().first())

            val stored = db.syncRows().getDiaryEntry("d1")!!
            clock.advance(1_000)
            val v2 = stored.copy(ciphertext = "second", updatedAt = clock.nowMillis())
            writer.save(diary, stored, v2)
            clock.advance(1_000)
            val v3 = v2.copy(ciphertext = "third", updatedAt = clock.nowMillis())
            writer.save(diary, v2, v3)

            val ops = db.outboxDao().opsFor("diary_entry", "d1")
            assertEquals(1, ops.size)
            assertEquals(1, ops.single().baseRevision)
            assertTrue(ops.single().fields.contains("third"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `diary revision conflict preserves both server winner and conflict copy`() = runBlocking {
        val baseTime = FakeClock().millis
        val revisionCloud = object : SyncBackend {
            var seq = 0L
            val rows = linkedMapOf<String, JsonObject>()
            override suspend fun push(ops: List<PushOp>): List<PushResult> = ops.map { op ->
                val existing = rows[op.id]
                val currentRev = existing?.get("revision")?.jsonPrimitive?.intOrNull ?: 0
                if (existing != null && op.baseRevision != null && op.baseRevision != currentRev && op.conflictId != null) {
                    seq += 1
                    val conflictMap = (existing + op.fields).toMutableMap()
                    conflictMap["id"] = JsonPrimitive(op.conflictId)
                    conflictMap["revision"] = JsonPrimitive(1)
                    conflictMap["conflict_of"] = JsonPrimitive(op.id)
                    conflictMap["server_seq"] = JsonPrimitive(seq)
                    conflictMap["field_clock"] = op.clocks
                    rows[op.conflictId] = JsonObject(conflictMap)
                    PushResult(op.opId, PushStatus.Conflict, seq)
                } else {
                    seq += 1
                    val nextRev = currentRev + 1
                    val merged = ((existing ?: emptyMap()) + op.fields).toMutableMap()
                    merged["id"] = JsonPrimitive(op.id)
                    merged["revision"] = JsonPrimitive(nextRev)
                    merged["conflict_of"] = merged["conflict_of"] ?: kotlinx.serialization.json.JsonNull
                    merged["server_seq"] = JsonPrimitive(seq)
                    merged["field_clock"] = op.clocks
                    rows[op.id] = JsonObject(merged)
                    PushResult(op.opId, PushStatus.Applied, seq)
                }
            }

            override suspend fun pull(since: Long, limit: Int): List<PulledRow> =
                rows.values.filter { (it["server_seq"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0) > since }
                    .sortedBy { it["server_seq"]?.jsonPrimitive?.content?.toLong() }
                    .take(limit)
                    .map { PulledRow("diary_entry", it) }
        }

        val (dbA, writerA, engineA) = device(FakeClock(baseTime), revisionCloud, "devA")
        val (dbB, writerB, engineB) = device(FakeClock(baseTime + 100), revisionCloud, "devB")
        try {
            val dA = DiaryEntrySyncAdapter(dbA)
            val dB = DiaryEntrySyncAdapter(dbB)

            writerA.save(dA, null, DiaryEntryEntity(id = "d1", entryDate = 20261209, ciphertext = "v1", keyVersion = 0, revision = 1, createdAt = 1, updatedAt = 1))
            engineA.syncOnce()
            engineB.syncOnce()

            // A updates and pushes first -> server moves to revision 2
            val rowA = dbA.syncRows().getDiaryEntry("d1")!!
            writerA.save(dA, rowA, rowA.copy(ciphertext = "from A", updatedAt = baseTime + 500))
            engineA.syncOnce()

            // B edits offline based on revision 1 -> push conflicts -> server creates conflict copy
            val rowB = dbB.syncRows().getDiaryEntry("d1")!!
            writerB.save(dB, rowB, rowB.copy(ciphertext = "from B", updatedAt = baseTime + 900))
            engineB.syncOnce()

            val allOnB = dbB.diary().all()
            assertEquals(2, allOnB.size)
            val winner = dbB.syncRows().getDiaryEntry("d1")!!
            val conflict = allOnB.first { it.id != "d1" }
            assertEquals("from A", winner.ciphertext)
            assertEquals("from B", conflict.ciphertext)
            assertEquals("d1", conflict.conflictOf)
        } finally {
            dbA.close()
            dbB.close()
        }
    }

    @Test
    fun `delete wins and newer restore survives across two offline devices`() = runBlocking {
        val cloud = FakeSyncBackend()
        val clockA = FakeClock()
        val clockB = FakeClock(clockA.millis + 5)
        val (dbA, writerA, engineA) = device(clockA, cloud, "devA")
        val (dbB, writerB, engineB) = device(clockB, cloud, "devB")
        try {
            val tA = TaskSyncAdapter(dbA.taskDao())
            val tB = TaskSyncAdapter(dbB.taskDao())
            writerA.save(tA, null, TaskEntity(id = "t1", title = "Synced", createdAt = 1, updatedAt = 1))
            engineA.syncOnce()
            engineB.syncOnce()

            // A deletes at t+1s
            clockA.advance(1_000)
            val onA = dbA.taskDao().get("t1")!!
            writerA.save(tA, onA, onA.copy(deletedAt = clockA.nowMillis(), updatedAt = clockA.nowMillis()))

            // B deletes then restores later at t+3s
            clockB.advance(2_000)
            val onB1 = dbB.taskDao().get("t1")!!
            val delB = onB1.copy(deletedAt = clockB.nowMillis(), updatedAt = clockB.nowMillis())
            writerB.save(tB, onB1, delB)
            clockB.advance(1_000)
            writerB.save(tB, delB, delB.copy(deletedAt = null, updatedAt = clockB.nowMillis()))

            engineA.syncOnce(); engineB.syncOnce(); engineA.syncOnce()
            assertNull(dbA.taskDao().get("t1")?.deletedAt)
            assertNull(dbB.taskDao().get("t1")?.deletedAt)
        } finally {
            dbA.close()
            dbB.close()
        }
    }

    @Test
    fun `clock skew op at head of outbox does not permanently block valid operations beyond PUSH_BATCH`() = runBlocking {
        val serverTime = 1_700_000_000_000L
        val cloud = FakeSyncBackend(serverNowMillis = { serverTime })
        // Device clock is 1 hour ahead (> 5 min clock skew allowance).
        val clock = FakeClock(serverTime + 3_600_000L)
        val (db, writer, engine) = device(clock, cloud, "devSkew")
        try {
            val adapter = TaskSyncAdapter(db.taskDao())
            repeat(SyncEngine.PUSH_BATCH) { idx ->
                writer.save(adapter, null, TaskEntity(id = "skew-$idx", title = "Skew $idx", createdAt = clock.nowMillis(), updatedAt = clock.nowMillis()))
            }

            // Now user fixes the device clock and creates a valid task while still having queued skewed ops.
            clock.millis = serverTime
            writer.save(adapter, null, TaskEntity(id = "valid-after-skew", title = "Valid Task", createdAt = serverTime, updatedAt = serverTime))

            engine.syncOnce()

            // Bug: OutboxDao.oldest(200) keeps selecting the 200 skewed rows forever without skipping failed rows,
            // so `valid-after-skew` never reaches the cloud.
            assertEquals("Valid Task", cloud.valueOf("valid-after-skew", "title"))
        } finally {
            db.close()
        }
    }

    @Test
    fun `permanent clock skew op is not endlessly re-pushed on every subsequent syncOnce`() = runBlocking {
        val serverTime = 1_700_000_000_000L
        val pushedOps = mutableListOf<String>()
        val countingCloud = object : SyncBackend {
            val inner = FakeSyncBackend(serverNowMillis = { serverTime })
            override suspend fun push(ops: List<PushOp>): List<PushResult> {
                pushedOps += ops.map { it.id }
                return inner.push(ops)
            }

            override suspend fun pull(since: Long, limit: Int): List<PulledRow> = inner.pull(since, limit)
        }
        val clock = FakeClock(serverTime + 3_600_000L)
        val (db, writer, engine) = device(clock, countingCloud, "devSkew")
        try {
            val adapter = TaskSyncAdapter(db.taskDao())
            writer.save(adapter, null, TaskEntity(id = "bad-skew", title = "Future", createdAt = clock.nowMillis(), updatedAt = clock.nowMillis()))

            engine.syncOnce()
            engine.syncOnce()
            engine.syncOnce()

            // Expected: once flagged as clock_skew without retryable resolution, SyncEngine does not infinitely re-push it on every sync.
            assertEquals(1, pushedOps.count { it == "bad-skew" })
        } finally {
            db.close()
        }
    }

    @Test
    fun `diary_keyring server conflict is not silently discarded from outbox`() = runBlocking {
        val conflictCloud = object : SyncBackend {
            override suspend fun push(ops: List<PushOp>): List<PushResult> =
                ops.map { PushResult(it.opId, PushStatus.Conflict, null) }

            override suspend fun pull(since: Long, limit: Int): List<PulledRow> = emptyList()
        }
        val clock = FakeClock()
        val (db, writer, engine) = device(clock, conflictCloud, "devA")
        try {
            val adapter = DiaryKeyringSyncAdapter(db)
            writer.save(adapter, null, DiaryKeyringEntity(id = "k1", keyVersion = 1, revision = 1, createdAt = 1, updatedAt = 1))
            val outcome = engine.syncOnce()

            // DiaryKeyring has no conflict-copy mechanism on server; Conflict status shouldn't silently delete the outbox op and report Success.
            assertTrue(outcome != SyncOutcome.Success || db.outboxDao().observeCount().first() > 0)
        } finally {
            db.close()
        }
    }
}
