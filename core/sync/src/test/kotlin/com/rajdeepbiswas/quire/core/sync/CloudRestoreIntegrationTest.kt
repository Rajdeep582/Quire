package com.rajdeepbiswas.quire.core.sync

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.database.QuireDatabase
import com.rajdeepbiswas.quire.core.database.entity.AlarmEntity
import com.rajdeepbiswas.quire.core.database.entity.DiaryEntryEntity
import com.rajdeepbiswas.quire.core.database.entity.EventEntity
import com.rajdeepbiswas.quire.core.database.entity.EventOverrideEntity
import com.rajdeepbiswas.quire.core.database.entity.NoteEntity
import com.rajdeepbiswas.quire.core.database.entity.NoteLinkEntity
import com.rajdeepbiswas.quire.core.database.entity.ReminderEntity
import com.rajdeepbiswas.quire.core.database.entity.SettingsSyncedEntity
import com.rajdeepbiswas.quire.core.database.entity.SubtaskEntity
import com.rajdeepbiswas.quire.core.database.entity.SyncRow
import com.rajdeepbiswas.quire.core.database.entity.TagEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskListEntity
import com.rajdeepbiswas.quire.core.database.entity.TaskTagEntity
import com.rajdeepbiswas.quire.core.sync.adapter.AlarmSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.DiaryEntrySyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.DiaryKeyringSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.EventOverrideSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.EventSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.NoteLinkSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.NoteSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.ReminderSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.SettingsSyncedSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.SubtaskSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TagSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskListSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskSyncAdapter
import com.rajdeepbiswas.quire.core.sync.adapter.TaskTagSyncAdapter
import com.rajdeepbiswas.quire.core.testing.FakeClock
import com.rajdeepbiswas.quire.core.testing.inMemoryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.UUID

/**
 * The owner's durability requirement (2026-12-09): everything a user creates must come back intact
 * after uninstall / sign-out / reinstall. Runs the app's real sync stack (Room + adapters + engine)
 * against the real `sync_push` / `sync_pull` SQL on a local Postgres. Skipped when that database
 * is not running (`KEEP=1 bash backend/supabase/tests/run_local.sh`).
 */
@RunWith(RobolectricTestRunner::class)
class CloudRestoreIntegrationTest {
    private class Device(val db: QuireDatabase, backend: SyncBackend, name: String, val clock: FakeClock = FakeClock()) {
        val adapters: List<SyncAdapter<*>> = listOf(
            TaskSyncAdapter(db.taskDao()), SubtaskSyncAdapter(db), TaskListSyncAdapter(db), TagSyncAdapter(db), TaskTagSyncAdapter(db),
            EventSyncAdapter(db), EventOverrideSyncAdapter(db), ReminderSyncAdapter(db), AlarmSyncAdapter(db), NoteSyncAdapter(db),
            NoteLinkSyncAdapter(db), DiaryEntrySyncAdapter(db), DiaryKeyringSyncAdapter(db), SettingsSyncedSyncAdapter(db),
        )
        private val hlc = HlcSource(object : DeviceIdProvider { override val value = name }, clock, db.syncMetaDao())
        val writer = LocalWriter(db, hlc, clock) {}
        val engine = SyncEngine(db, SyncRegistry(adapters.toSet()), backend, hlc, clock)

        @Suppress("UNCHECKED_CAST")
        fun <E : SyncRow> adapter(entity: String) = adapters.first { it.entity == entity } as SyncAdapter<E>

        suspend fun <E : SyncRow> save(entity: String, row: E, before: E? = null) = writer.save(adapter(entity), before, row)

        /** Synced columns only (what the user sees), keyed "entity/id". */
        suspend fun snapshot(ids: Map<String, List<String>>): Map<String, JsonObject?> = buildMap {
            for ((entity, list) in ids) {
                val a = adapter<SyncRow>(entity)
                for (id in list) put("$entity/$id", a.load(id)?.let { a.toJson(it) })
            }
        }
    }

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val dbs = mutableListOf<QuireDatabase>()
    private lateinit var cloud: PostgresSyncBackend
    private val userId = UUID.randomUUID().toString()

    private fun id() = UUID.randomUUID().toString()
    private fun newDevice(name: String, backend: SyncBackend = cloud) = Device(inMemoryDatabase(context).also { dbs += it }, backend, name)

    @Before
    fun setUp() {
        assumeTrue("local Postgres not running — see backend/supabase/tests/run_local.sh", PostgresSyncBackend.available())
        cloud = PostgresSyncBackend.newUser(userId)
    }

    @After
    fun tearDown() {
        dbs.forEach { it.close() }
        if (::cloud.isInitialized) { cloud.deleteAccount(); cloud.close() }
    }

    @Test
    fun `reinstall restores every kind of data exactly`() = runBlocking {
        val phone = newDevice("phone")
        val ids = seedEverything(phone)
        phone.engine.syncOnce()
        assertEquals("everything pushed", 0, phone.db.outboxDao().observeCount().first())

        // Uninstall + reinstall = brand-new empty database on a new device id, same account.
        val reinstalled = newDevice("phone-reinstalled")
        reinstalled.engine.syncOnce()

        assertEquals(phone.snapshot(ids), reinstalled.snapshot(ids))
    }

    @Test
    fun `edits and deletions made after a restore flow back to other devices`() = runBlocking {
        val phone = newDevice("phone")
        val ids = seedEverything(phone)
        phone.engine.syncOnce()
        val tablet = newDevice("tablet").also { it.engine.syncOnce() }

        val taskId = ids.getValue("task").first()
        val before = tablet.adapter<TaskEntity>("task").load(taskId)!!
        tablet.clock.advance(60_000)
        tablet.save("task", before.copy(title = "Pay rent (done)", completedAt = 123L), before)
        val noteId = ids.getValue("note").first()
        val note = tablet.adapter<NoteEntity>("note").load(noteId)!!
        tablet.save("note", note.copy(deletedAt = 456L), note)
        tablet.engine.syncOnce()
        phone.engine.syncOnce()

        val onPhone = phone.adapter<TaskEntity>("task").load(taskId)!!
        assertEquals("Pay rent (done)", onPhone.title)
        assertEquals(123L, onPhone.completedAt)
        assertEquals(456L, phone.adapter<NoteEntity>("note").load(noteId)!!.deletedAt)
    }

    @Test
    fun `a large account restores completely across many pull pages`() = runBlocking {
        val phone = newDevice("phone")
        val ids = (1..(SyncEngine.PULL_PAGE * 2 + 37)).map { n ->
            id().also { phone.save("task", TaskEntity(id = it, title = "Task $n", priority = 4, sortOrder = "a$n", createdAt = 1, updatedAt = 1)) }
        }
        phone.engine.syncOnce()
        assertEquals(0, phone.db.outboxDao().observeCount().first())

        val reinstalled = newDevice("reinstalled")
        reinstalled.engine.syncOnce()
        val restored = ids.count { reinstalled.adapter<TaskEntity>("task").load(it) != null }
        assertEquals(ids.size, restored)
    }

    @Test
    fun `changes made offline are kept and uploaded once the network is back`() = runBlocking {
        val flaky = OfflineSwitch(cloud)
        val phone = newDevice("phone", flaky)
        val t = id()
        flaky.offline = true
        phone.save("task", TaskEntity(id = t, title = "Written on a plane", priority = 4, sortOrder = "a", createdAt = 1, updatedAt = 1))
        assertEquals(SyncOutcome.Retry, phone.engine.syncOnce())
        flaky.offline = false
        assertEquals(SyncOutcome.Success, phone.engine.syncOnce())

        val reinstalled = newDevice("reinstalled").also { it.engine.syncOnce() }
        assertEquals("Written on a plane", reinstalled.adapter<TaskEntity>("task").load(t)?.title)
    }

    @Test
    fun `deleting the account leaves nothing to restore`() = runBlocking {
        val phone = newDevice("phone")
        val ids = seedEverything(phone)
        phone.engine.syncOnce()
        cloud.deleteAccount()

        val again = PostgresSyncBackend.newUser(userId) // same id signs up again: must start empty
        val fresh = newDevice("fresh", again)
        fresh.engine.syncOnce()
        ids.forEach { (entity, list) -> list.forEach { assertNull("$entity survived deletion", fresh.adapter<SyncRow>(entity).load(it)) } }
        again.close()
    }

    /** One realistic row of every synced type, as the app writes them. */
    private suspend fun seedEverything(d: Device): Map<String, List<String>> {
        val list = id(); val task = id(); val sub = id(); val tag = id(); val taskTag = id(); val event = id(); val override = id()
        val reminder = id(); val eventReminder = id(); val alarm = id(); val note = id(); val link = id(); val diary = id(); val settings = id()
        d.save("task_list", TaskListEntity(id = list, name = "Home", color = "sage", sortOrder = "a", createdAt = 1, updatedAt = 1))
        d.save("task", TaskEntity(id = task, title = "Pay rent", notes = "by UPI", priority = 1, dueDate = 20431, dueTime = 1080, dueZone = "Asia/Kolkata",
            recurrence = "FREQ=MONTHLY;BYMONTHDAY=5", recurrenceAnchor = 20431, listId = list, sortOrder = "a", deliveryMode = "both", createdAt = 1, updatedAt = 1))
        d.save("subtask", SubtaskEntity(id = sub, taskId = task, title = "Transfer", done = true, sortOrder = "a", createdAt = 1, updatedAt = 1))
        d.save("tag", TagEntity(id = tag, name = "bills", color = "clay", createdAt = 1, updatedAt = 1))
        d.save("task_tag", TaskTagEntity(id = taskTag, taskId = task, tagId = tag, createdAt = 1, updatedAt = 1))
        d.save("event", EventEntity(id = event, title = "Team call", description = "agenda", location = "Office", allDay = false,
            startUtc = 1_796_900_000_000, endUtc = 1_796_903_600_000, zone = "Asia/Kolkata", recurrence = "FREQ=WEEKLY", color = "sky", deliveryMode = "alarm", createdAt = 1, updatedAt = 1))
        d.save("event_override", EventOverrideEntity(id = override, eventId = event, originalStart = 1_797_504_800_000, cancelled = false, title = "Moved call",
            location = "Cafe", startUtc = 1_797_508_400_000, endUtc = 1_797_512_000_000, createdAt = 1, updatedAt = 1))
        d.save("reminder", ReminderEntity(id = reminder, ownerType = "task", ownerId = task, offsetMin = 15, mode = null, createdAt = 1, updatedAt = 1))
        d.save("reminder", ReminderEntity(id = eventReminder, ownerType = "event", ownerId = event, offsetMin = 0, absoluteUtc = null, mode = "both", createdAt = 1, updatedAt = 1))
        d.save("alarm", AlarmEntity(id = alarm, timeMin = 390, daysMask = 31, label = "Wake", soundUri = null, vibrate = true, snoozeMin = 10, enabled = true, skipNextDate = 20432, createdAt = 1, updatedAt = 1))
        d.save("note", NoteEntity(id = note, title = "Shopping", body = """{"blocks":[{"type":"todo","text":"Milk","done":false}]}""", pinned = true, sortOrder = "a", createdAt = 1, updatedAt = 1))
        d.save("note_link", NoteLinkEntity(id = link, noteId = note, targetType = "task", targetId = task, createdAt = 1, updatedAt = 1))
        d.save("diary_entry", DiaryEntryEntity(id = diary, entryDate = 20431, ciphertext = """{"v":1,"title":"Day","body":"Open diary text","font":"ModernSerif","size":18.0,"spacing":1.6,"mood":"calm","words":3}""",
            keyVersion = 0, revision = 1, createdAt = 1, updatedAt = 1))
        d.save("settings_synced", SettingsSyncedEntity(id = settings, defaultReminderOffsets = "[10]", defaultDeliveryMode = "both", weekStart = 1,
            dateFormat = null, timeFormat = "12h", aiCapture = true, aiBrief = false, briefTimeMin = 480, createdAt = 1, updatedAt = 1))
        return mapOf(
            "task_list" to listOf(list), "task" to listOf(task), "subtask" to listOf(sub), "tag" to listOf(tag), "task_tag" to listOf(taskTag),
            "event" to listOf(event), "event_override" to listOf(override), "reminder" to listOf(reminder, eventReminder), "alarm" to listOf(alarm),
            "note" to listOf(note), "note_link" to listOf(link), "diary_entry" to listOf(diary), "settings_synced" to listOf(settings),
        )
    }

    /** Wraps a backend and can simulate losing the network. */
    private class OfflineSwitch(private val inner: SyncBackend) : SyncBackend {
        var offline = false
        override suspend fun push(ops: List<PushOp>) = if (offline) throw java.io.IOException("offline") else inner.push(ops)
        override suspend fun pull(since: Long, limit: Int) = if (offline) throw java.io.IOException("offline") else inner.pull(since, limit)
    }
}
