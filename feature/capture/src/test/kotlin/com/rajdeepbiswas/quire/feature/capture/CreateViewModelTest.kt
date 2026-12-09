package com.rajdeepbiswas.quire.feature.capture

import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.NoteBlock
import com.rajdeepbiswas.quire.core.model.SearchResult
import com.rajdeepbiswas.quire.core.model.TaskPriority
import com.rajdeepbiswas.quire.core.navigation.CreateKey
import com.rajdeepbiswas.quire.core.testing.FakeClock
import com.rajdeepbiswas.quire.core.testing.TestRepos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** The Create screen's logic: what the tiles show and what Save writes (owner requests 2026-12-08/09). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CreateViewModelTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    /** Tue 8 Dec 2026, 14:20 local. */
    private val clock = FakeClock(LocalDateTime.of(2026, 12, 8, 14, 20).atZone(zone).toInstant().toEpochMilli(), zone)
    private val today = LocalDate.of(2026, 12, 8)
    private lateinit var repos: TestRepos

    @Before fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()); repos = TestRepos(clock) }
    @After fun tearDown() { repos.close(); Dispatchers.resetMain() }

    private suspend fun vm(key: CreateKey): CreateViewModel {
        val vm = CreateViewModel(key, repos.tasks, repos.events, repos.notes, repos.settings, repos.search, repos.ai, clock)
        settle { vm.state.value.today == today }
        return vm
    }

    /** Repositories write on Room's IO threads: wait (briefly) for the condition. */
    private suspend fun settle(cond: () -> Boolean) = withContext(Dispatchers.Default) { withTimeout(5_000) { while (!cond()) delay(10) } }

    private suspend fun saved(vm: CreateViewModel): String {
        vm.save()
        settle { vm.state.value.savedId != null }
        return vm.state.value.savedId!!
    }

    @Test
    fun `typed words fill the tiles and Save writes a complete task`() = runBlocking {
        val vm = vm(CreateKey("task", epochDay = today.toEpochDay()))
        vm.setTitle("Pay rent tomorrow 6pm remind 15 min before")
        vm.update(Field.Reminders) { it.copy(delivery = DeliveryMode.Both) }
        vm.update { it.copy(subtasks = listOf("Transfer", "Screenshot")) }
        vm.update(Field.List) { it.copy(listName = "Bills") }

        val f = vm.state.value.form
        assertEquals("Pay rent", vm.state.value.parsedTitle)
        assertEquals(today.plusDays(1), f.date)
        assertEquals(LocalTime.of(18, 0), f.time)
        assertEquals(listOf(15), f.reminders)

        val id = saved(vm)
        val detail = repos.tasks.observeDetail(id).first()!!
        assertEquals("Pay rent", detail.task.title)
        assertEquals(today.plusDays(1), detail.task.dueDate)
        assertEquals(LocalTime.of(18, 0), detail.task.dueTime)
        assertEquals(DeliveryMode.Both, detail.task.deliveryMode)
        assertEquals(listOf(15), detail.reminders.map { it.offsetMin })
        assertEquals(listOf("Transfer", "Screenshot"), detail.subtasks.map { it.title })
        assertEquals("Bills", detail.list?.name)
    }

    @Test
    fun `where the plus was tapped is the default and comes back when a typed date is removed`() = runBlocking {
        val vm = vm(CreateKey("task", epochDay = today.toEpochDay()))
        assertEquals(today, vm.state.value.form.date)
        vm.setTitle("Call mom tomorrow")
        assertEquals(today.plusDays(1), vm.state.value.form.date)
        vm.setTitle("Call mom")
        assertEquals(today, vm.state.value.form.date)
    }

    @Test
    fun `a value set by hand is never overwritten by typing`() = runBlocking {
        val vm = vm(CreateKey("task"))
        vm.update(Field.Date) { it.copy(date = today.plusDays(5)) }
        vm.update(Field.Priority) { it.copy(priority = TaskPriority.P3) }
        vm.setTitle("Gym tomorrow p1")
        assertEquals(today.plusDays(5), vm.state.value.form.date)
        assertEquals(TaskPriority.P3, vm.state.value.form.priority)
    }

    @Test
    fun `an empty title is refused and nothing is saved`() = runBlocking {
        val vm = vm(CreateKey("task"))
        vm.save()
        assertEquals("Add a title", vm.state.value.error)
        assertNull(vm.state.value.savedId)
        assertTrue(repos.tasks.observeTasks().first().isEmpty())
    }

    @Test
    fun `a task with only a reminder lands on today so the reminder can fire`() = runBlocking {
        val vm = vm(CreateKey("task"))
        vm.setTitle("Water plants")
        vm.update(Field.Reminders) { it.copy(reminders = listOf(0)) }
        val task = repos.tasks.get(saved(vm))!!
        assertEquals(today, task.dueDate)
    }

    @Test
    fun `new event starts at the next whole hour and lasts one hour`() = runBlocking {
        val f = vm(CreateKey("event")).state.value.form
        assertEquals(today, f.date)
        assertEquals(LocalTime.of(15, 0), f.time)
        assertEquals(today, f.endDate)
        assertEquals(LocalTime.of(16, 0), f.endTime)
    }

    @Test
    fun `late at night the default event rolls into tomorrow instead of a past midnight`() = runBlocking {
        clock.millis = LocalDateTime.of(2026, 12, 8, 23, 52).atZone(zone).toInstant().toEpochMilli()
        val f = vm(CreateKey("event", epochDay = today.toEpochDay())).state.value.form
        assertEquals(today.plusDays(1), f.date)
        assertEquals(LocalTime.MIDNIGHT, f.time)
    }

    @Test
    fun `a calendar slot keeps its day and time and Save writes the event with reminders`() = runBlocking {
        val day = today.plusDays(3)
        val vm = vm(CreateKey("event", epochDay = day.toEpochDay(), startMinute = 17 * 60 + 30))
        vm.setTitle("Dinner with Sam")
        vm.update { it.copy(location = "Cafe", color = "plum") }
        vm.update(Field.Reminders) { it.copy(reminders = listOf(30), delivery = DeliveryMode.Alarm) }
        val event = repos.events.get(saved(vm))!!
        assertEquals(day.atTime(17, 30).atZone(zone), event.start)
        assertEquals(day.atTime(18, 30).atZone(zone), event.end)
        assertEquals("Cafe", event.location)
        assertEquals("plum", event.color)
        assertEquals(DeliveryMode.Alarm, event.deliveryMode)
        assertEquals(listOf(30), repos.events.observeReminders(event.id).first().map { it.offsetMin })
    }

    @Test
    fun `end before start is pushed after the start`() = runBlocking {
        val vm = vm(CreateKey("event"))
        vm.update(Field.End) { it.copy(endDate = today, endTime = LocalTime.of(10, 0)) }
        val f = vm.state.value.form
        assertTrue(LocalDateTime.of(f.endDate, f.endTime).isAfter(LocalDateTime.of(f.date, f.time)))
    }

    @Test
    fun `all-day event covers its days`() = runBlocking {
        val vm = vm(CreateKey("event"))
        vm.setTitle("Trip")
        vm.update { it.copy(allDay = true, date = today, endDate = today.plusDays(2)) }
        val e = repos.events.get(saved(vm))!!
        assertTrue(e.allDay)
        assertEquals(today, e.startDate)
        assertEquals(today.plusDays(3), e.endDate) // exclusive
    }

    @Test
    fun `note keeps lines as checklist items, a link and the pin`() = runBlocking {
        val taskId = repos.tasks.create(com.rajdeepbiswas.quire.core.data.repository.TaskDraft(title = "Pay rent"))
        val vm = vm(CreateKey("note"))
        vm.setTitle("Shopping")
        vm.update { it.copy(details = "Milk\nEggs", checklist = true, pinned = true, links = listOf(SearchResult(SearchResult.Kind.Task, taskId, "Pay rent", null))) }
        val note = repos.notes.observe(saved(vm)).first()!!
        assertEquals("Shopping", note.title)
        assertTrue(note.pinned)
        assertEquals(listOf("Milk", "Eggs"), note.blocks.filter { it.type == NoteBlock.Type.Checklist }.map { it.text })
        val mention = note.blocks.single { it.type == NoteBlock.Type.Mention }
        assertEquals("task:$taskId", mention.ref)
        assertNotNull(repos.notes.observeBacklinks(taskId).first().singleOrNull())
    }

    @Test
    fun `switching to event fills a start time and a reminder`() = runBlocking {
        val vm = vm(CreateKey("task"))
        vm.setType(CreateType.Event)
        val f = vm.state.value.form
        assertNotNull(f.date); assertNotNull(f.time); assertNotNull(f.endTime)
        assertTrue(f.reminders.isNotEmpty())
    }
}
