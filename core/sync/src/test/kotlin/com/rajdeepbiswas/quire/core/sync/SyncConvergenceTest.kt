package com.rajdeepbiswas.quire.core.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.database.QuireDatabase
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity
import com.rajdeepbiswas.quire.core.sync.adapter.TaskSyncAdapter
import com.rajdeepbiswas.quire.core.testing.FakeClock
import com.rajdeepbiswas.quire.core.testing.FakeSyncBackend
import com.rajdeepbiswas.quire.core.testing.inMemoryDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.random.Random

/**
 * Two simulated devices sharing one fake cloud (docs/04-sync.md §10). Seeded random interleavings
 * of offline edits must converge with no lost completion or deletion.
 */
@RunWith(RobolectricTestRunner::class)
class SyncConvergenceTest {
    private class Device(val db: QuireDatabase, val clock: FakeClock, backend: FakeSyncBackend, name: String) {
        val adapter = TaskSyncAdapter(db.taskDao())
        private val hlc = HlcSource(object : DeviceIdProvider { override val value = name }, clock, db.syncMetaDao())
        val writer = LocalWriter(db, hlc, clock) {}
        val engine = SyncEngine(db, SyncRegistry(setOf(adapter)), backend, hlc, clock)
    }

    private lateinit var cloud: FakeSyncBackend
    private lateinit var a: Device
    private lateinit var b: Device

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        cloud = FakeSyncBackend()
        a = Device(inMemoryDatabase(context), FakeClock(), cloud, "devA")
        b = Device(inMemoryDatabase(context), FakeClock(millis = FakeClock().millis + 7), cloud, "devB")
    }

    @After
    fun tearDown() {
        a.db.close()
        b.db.close()
    }

    @Test
    fun `create on A appears on B`() = runBlocking {
        a.writer.save(a.adapter, null, TaskEntity(id = "t1", title = "Buy milk", createdAt = 1, updatedAt = 1))
        a.engine.syncOnce()
        b.engine.syncOnce()
        assertEquals("Buy milk", b.db.taskDao().get("t1")?.title)
    }

    @Test
    fun `concurrent offline edits to different fields both survive`() = runBlocking {
        a.writer.save(a.adapter, null, TaskEntity(id = "t1", title = "Draft", createdAt = 1, updatedAt = 1))
        a.engine.syncOnce(); b.engine.syncOnce()

        val onA = a.db.taskDao().get("t1")!!
        a.clock.advance(1_000)
        a.writer.save(a.adapter, onA, onA.copy(title = "Final title"))
        val onB = b.db.taskDao().get("t1")!!
        b.clock.advance(2_000)
        b.writer.save(b.adapter, onB, onB.copy(completedAt = 42))

        a.engine.syncOnce(); b.engine.syncOnce(); a.engine.syncOnce()
        for (d in listOf(a, b)) {
            val t = d.db.taskDao().get("t1")!!
            assertEquals("Final title", t.title)
            assertEquals(42L, t.completedAt)
        }
    }

    @Test
    fun `local pending edit is not overwritten by an older server value`() = runBlocking {
        a.writer.save(a.adapter, null, TaskEntity(id = "t1", title = "One", createdAt = 1, updatedAt = 1))
        a.engine.syncOnce(); b.engine.syncOnce()
        val onB = b.db.taskDao().get("t1")!!
        b.clock.advance(5_000)
        b.writer.save(b.adapter, onB, onB.copy(title = "B newer"))
        val onA = a.db.taskDao().get("t1")!!
        a.clock.advance(1_000)
        a.writer.save(a.adapter, onA, onA.copy(title = "A older"))
        a.engine.syncOnce()
        cloud.offline = true
        b.engine.syncOnce() // fails offline: B keeps its edit locally
        cloud.offline = false
        b.engine.syncOnce()
        a.engine.syncOnce()
        assertEquals("B newer", a.db.taskDao().get("t1")?.title)
        assertEquals("B newer", b.db.taskDao().get("t1")?.title)
    }

    @Test
    fun `random interleavings converge`() = runBlocking {
        repeat(25) { seed ->
            val rnd = Random(seed)
            setUp()
            val ids = (1..4).map { "t$it" }
            ids.forEach { a.writer.save(a.adapter, null, TaskEntity(id = it, title = it, createdAt = 1, updatedAt = 1)) }
            a.engine.syncOnce(); b.engine.syncOnce()
            repeat(40) {
                val d = if (rnd.nextBoolean()) a else b
                d.clock.advance(rnd.nextLong(1, 500))
                when (rnd.nextInt(5)) {
                    0 -> d.engine.syncOnce()
                    1 -> cloud.offline = !cloud.offline
                    else -> {
                        val id = ids[rnd.nextInt(ids.size)]
                        val cur = d.db.taskDao().get(id)!!
                        val next = when (rnd.nextInt(3)) {
                            0 -> cur.copy(title = "s$seed-$it")
                            1 -> cur.copy(completedAt = if (cur.completedAt == null) d.clock.millis else null)
                            else -> cur.copy(priority = rnd.nextInt(1, 5))
                        }
                        d.writer.save(d.adapter, cur, next)
                    }
                }
            }
            cloud.offline = false
            repeat(2) { a.engine.syncOnce(); b.engine.syncOnce() }
            ids.forEach { id ->
                val x = a.db.taskDao().get(id)!!
                val y = b.db.taskDao().get(id)!!
                assertEquals("seed $seed $id title", x.title, y.title)
                assertEquals("seed $seed $id completed", x.completedAt, y.completedAt)
                assertEquals("seed $seed $id priority", x.priority, y.priority)
                assertEquals("seed $seed $id cloud title", cloud.valueOf(id, "title"), x.title)
            }
            assertNull(a.db.outboxDao().oldest(1).firstOrNull())
            assertNotNull(a.db.syncMetaDao().get())
            tearDown()
        }
        setUp()
    }
}
