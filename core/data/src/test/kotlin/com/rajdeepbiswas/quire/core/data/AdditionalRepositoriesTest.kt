package com.rajdeepbiswas.quire.core.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.rajdeepbiswas.quire.core.data.repository.AccountRepository
import com.rajdeepbiswas.quire.core.data.repository.AlarmRepository
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
import com.rajdeepbiswas.quire.core.data.repository.CaptureRepository
import com.rajdeepbiswas.quire.core.data.repository.EventDraft
import com.rajdeepbiswas.quire.core.database.entity.EventEntity
import com.rajdeepbiswas.quire.core.model.Alarm
import com.rajdeepbiswas.quire.core.model.EditScope
import com.rajdeepbiswas.quire.core.model.NoteBlock
import com.rajdeepbiswas.quire.core.model.SearchResult
import com.rajdeepbiswas.quire.core.model.TaskPriority
import com.rajdeepbiswas.quire.core.network.AuthDataSource
import com.rajdeepbiswas.quire.core.network.RemoteFunctions
import com.rajdeepbiswas.quire.core.sync.SyncEngine
import com.rajdeepbiswas.quire.core.sync.SyncRegistry
import com.rajdeepbiswas.quire.core.sync.adapter.AlarmSyncAdapter
import com.rajdeepbiswas.quire.core.sync.work.SyncScheduler
import com.rajdeepbiswas.quire.core.testing.FakeClock
import com.rajdeepbiswas.quire.core.testing.FakeSyncBackend
import com.rajdeepbiswas.quire.core.testing.TestRepos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
class AdditionalRepositoriesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repos = TestRepos()
    private val alarms = AlarmRepository(repos.db.alarm(), repos.db.syncRows(), AlarmSyncAdapter(repos.db), repos.writer, repos.clock)
    private val capture = CaptureRepository(repos.tasks, repos.events, repos.notes, repos.settings, repos.clock)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var auth: AuthRepository

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        auth = AuthRepository(
            AuthDataSource(TestRepos.offlineSupabase),
            repos.db,
            SyncEngine(repos.db, SyncRegistry(emptySet()), FakeSyncBackend(), repos.hlc, repos.clock),
            SyncScheduler(context),
            { emptySet() },
            appScope,
            context,
        )
    }

    @After
    fun tearDown() {
        appScope.cancel()
        repos.close()
    }

    @Test
    fun `note create save pin delete and restore round-trip works`() = runBlocking {
        val id = repos.notes.create("Ideas", listOf(NoteBlock("b1", NoteBlock.Type.Paragraph, "First thought")))
        repos.notes.setPinned(id, true)
        repos.notes.save(id, "Ideas 2", listOf(NoteBlock("b1", NoteBlock.Type.Paragraph, "Updated thought")))

        val loaded = repos.notes.observe(id).first()!!
        assertEquals("Ideas 2", loaded.title)
        assertTrue(loaded.pinned)
        assertEquals("Updated thought", loaded.blocks.single().text)

        repos.notes.delete(id)
        assertNull(repos.notes.observe(id).first())

        repos.notes.restore(id)
        assertNotNull(repos.notes.observe(id).first())
    }

    @Test
    fun `deleting a mentioning note removes it from target backlinks`() = runBlocking {
        val taskId = repos.tasks.create(com.rajdeepbiswas.quire.core.data.repository.TaskDraft("Target task"))
        val noteId = repos.notes.create("Meeting", listOf(NoteBlock("b1", NoteBlock.Type.Mention, "Target task", ref = "task:$taskId")))
        assertEquals(listOf(noteId), repos.notes.observeBacklinks(taskId).first())

        repos.notes.delete(noteId)
        assertTrue("Deleted note must not still appear as an active backlink", repos.notes.observeBacklinks(taskId).first().isEmpty())
    }

    @Test
    fun `search finds notes by visible text without matching internal JSON schema keys`() = runBlocking {
        repos.notes.create("Groceries", listOf(NoteBlock("b1", NoteBlock.Type.Paragraph, "Buy organic apples")))

        val textMatch = repos.search.search("organic")
        assertTrue(textMatch.any { it.kind == SearchResult.Kind.Note && it.title == "Groceries" })

        val schemaNoise = repos.search.search("Paragraph")
        assertTrue("Search should inspect note text rather than raw JSON keys like 'Paragraph'", schemaNoise.none { it.kind == SearchResult.Kind.Note })
    }

    @Test
    fun `createTag deduplicates case-insensitively and ignores bare hash`() = runBlocking {
        val t1 = repos.tasks.createTag("Work")
        val t2 = repos.tasks.createTag("#work")
        assertEquals("createTag should match createList case-insensitive dedup", t1, t2)

        repos.tasks.createTag("#")
        assertTrue("Blank/# tag must not be saved", repos.tasks.observeTags().first().none { it.name.isBlank() })
    }

    @Test
    fun `duplicate task copies subtasks and tags in addition to reminders`() = runBlocking {
        val tagId = repos.tasks.createTag("Errands")
        val id = repos.tasks.create(com.rajdeepbiswas.quire.core.data.repository.TaskDraft("Ship package", reminderOffsetsMin = listOf(15)))
        repos.tasks.addSubtask(id, "Tape box")
        repos.tasks.setTag(id, tagId, true)

        val copyId = repos.tasks.duplicate(id)!!
        val copy = repos.tasks.observeDetail(copyId).first()!!
        assertEquals(listOf(15), copy.reminders.mapNotNull { it.offsetMin })
        assertEquals(1, copy.subtasks.size)
        assertEquals(1, copy.tags.size)
    }

    @Test
    fun `capture quick parses priority list date and time into task`() = runBlocking {
        val created = capture.quick("Submit taxes tomorrow 9am #finance p1")!!
        assertEquals(CaptureRepository.Kind.Task, created.kind)
        val task = repos.tasks.observeDetail(created.id).first()!!.task
        assertEquals("Submit taxes", task.title)
        assertEquals(TaskPriority.P1, task.priority)
        assertEquals("finance", task.listName)
        assertEquals(repos.clock.today().plusDays(1), task.dueDate)
        assertEquals(LocalTime.of(9, 0), task.dueTime)
    }

    @Test
    fun `capture save rejects empty parsed title instead of saving temporal modifier as title`() = runBlocking {
        val parsed = capture.parse("tomorrow 6pm")
        assertEquals("", parsed.title)
        val created = capture.save(parsed, CaptureRepository.Kind.Task, "tomorrow 6pm")
        assertNull("Should not create a task titled 'tomorrow 6pm' when parsed title is empty", created)
    }

    @Test
    fun `switching recurring timed event to allDay on EditScope All does not throw or corrupt date`() = runBlocking {
        val day = repos.clock.today().plusDays(1)
        val zone = repos.clock.zone()
        val start = day.atTime(9, 0).atZone(zone)
        val id = repos.events.create(
            EventDraft(title = "Standup", allDay = false, start = start, end = start.plusHours(1), recurrence = "FREQ=DAILY"),
        )
        val occKey = start.plusDays(1).toInstant().toEpochMilli()

        repos.events.update(
            id,
            EventDraft(
                title = "Standup", allDay = true,
                startDate = day.plusDays(1), endDateExclusive = day.plusDays(2),
                recurrence = "FREQ=DAILY",
            ),
            EditScope.All,
            occKey,
        )

        val updated = repos.events.get(id)!!
        assertTrue(updated.allDay)
        assertEquals(day, updated.startDate)
    }

    @Test
    fun `switching recurring timed occurrence to allDay on EditScope This overrides occurrence to allDay`() = runBlocking {
        val day = repos.clock.today().plusDays(1)
        val zone = repos.clock.zone()
        val start = day.atTime(9, 0).atZone(zone)
        val id = repos.events.create(
            EventDraft(title = "Standup", allDay = false, start = start, end = start.plusHours(1), recurrence = "FREQ=DAILY"),
        )
        val occKey = start.toInstant().toEpochMilli()

        repos.events.update(
            id,
            EventDraft(title = "Offsite day", allDay = true, startDate = day, endDateExclusive = day.plusDays(1)),
            EditScope.This,
            occKey,
        )

        val occ = repos.events.occurrences(day, day, zone).single()
        assertEquals("Offsite day", occ.title)
        assertTrue("EventOverrideEntity.allDay should be honoured in occurrences", occ.allDay)
    }

    @Test
    fun `two offline devices overriding the same occurrence produce deterministic override id`() = runBlocking {
        val reposB = TestRepos(FakeClock(repos.clock.millis + 5_000L))
        try {
            val day = repos.clock.today().plusDays(1)
            val zone = repos.clock.zone()
            val start = day.atTime(9, 0).atZone(zone)
            val master = EventEntity(
                id = "ev-shared", title = "Sync Meeting", allDay = false,
                startUtc = start.toInstant().toEpochMilli(), endUtc = start.plusHours(1).toInstant().toEpochMilli(),
                zone = zone.id, recurrence = "FREQ=DAILY", createdAt = 1, updatedAt = 1,
            )
            repos.db.syncRows().upsertEvent(master)
            reposB.db.syncRows().upsertEvent(master)

            val occKey = start.toInstant().toEpochMilli()
            val draft = EventDraft(title = "Moved", start = start.plusHours(2), end = start.plusHours(3))
            repos.events.update("ev-shared", draft, EditScope.This, occKey)
            reposB.events.update("ev-shared", draft, EditScope.This, occKey)

            val ovA = repos.db.event().allOverrides().single()
            val ovB = reposB.db.event().allOverrides().single()
            assertEquals("Override IDs must be deterministic for (eventId, originalStart) to avoid SQL unique constraint 23505 collisions", ovA.id, ovB.id)
        } finally {
            reposB.close()
        }
    }

    @Test
    fun `alarm CRUD and weekly skipNext beyond 8 days works`() = runBlocking {
        val alarmId = alarms.save(Alarm("", LocalTime.of(7, 30), setOf(DayOfWeek.MONDAY), "Gym", null, true, 10, true, null))
        alarms.setEnabled(alarmId, false)
        assertEquals(false, alarms.get(alarmId)?.enabled)
        alarms.setEnabled(alarmId, true)

        val monday = LocalDate.of(2026, 12, 7)
        val afterMon = ZonedDateTime.of(monday, LocalTime.of(8, 0), ZoneId.of("UTC"))
        val nextMon = monday.plusWeeks(1)
        val withSkip = alarms.get(alarmId)!!.copy(skipNextDate = nextMon)

        val expected = ZonedDateTime.of(monday.plusWeeks(2), LocalTime.of(7, 30), ZoneId.of("UTC"))
        assertEquals("AlarmRepository.nextFire must look past 8 days when skipNextDate skips next week's day", expected, AlarmRepository.nextFire(withSkip, afterMon))
    }

    @Test
    fun `account export writes valid JSON and Markdown bundles`() = runBlocking {
        repos.tasks.create(com.rajdeepbiswas.quire.core.data.repository.TaskDraft("Pack bags"))
        repos.notes.create("Checklist", listOf(NoteBlock("b1", NoteBlock.Type.Checklist, "Passport", checked = true)))
        val account = AccountRepository(
            context, repos.db.taskExtras(), repos.db.event(), repos.db.reminder(), repos.db.alarm(), repos.db.note(),
            repos.tasks, repos.diary, RemoteFunctions(TestRepos.offlineSupabase), auth,
        )

        val jsonFile = File(context.cacheDir, "export-test.json")
        val mdFile = File(context.cacheDir, "export-test.md")
        try {
            assertTrue(account.export(Uri.fromFile(jsonFile), AccountRepository.Format.Json, includeDiary = false))
            assertTrue(jsonFile.readText().contains("Pack bags"))

            assertTrue(account.export(Uri.fromFile(mdFile), AccountRepository.Format.Markdown, includeDiary = false))
            val md = mdFile.readText()
            assertTrue(md.contains("# Quire export"))
            assertTrue(md.contains("- [ ] Pack bags"))
            assertTrue(md.contains("- [x] Passport"))
        } finally {
            jsonFile.delete()
            mdFile.delete()
        }
    }
}
