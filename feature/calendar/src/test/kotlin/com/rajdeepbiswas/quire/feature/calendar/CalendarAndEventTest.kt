package com.rajdeepbiswas.quire.feature.calendar

import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation3.runtime.NavKey
import com.rajdeepbiswas.quire.core.data.repository.EventDraft
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.EditScope
import com.rajdeepbiswas.quire.core.navigation.CaptureKind
import com.rajdeepbiswas.quire.core.navigation.EventEditorKey
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.Navigator
import com.rajdeepbiswas.quire.core.navigation.TopLevel
import com.rajdeepbiswas.quire.core.testing.FakeClock
import com.rajdeepbiswas.quire.core.testing.TestRepos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class CalendarAndEventTest {
    @get:Rule
    val compose = createComposeRule()

    private val fakeNav = object : Navigator {
        override fun navigate(key: NavKey) {}
        override fun switchTo(destination: TopLevel, key: NavKey) {}
        override fun back() {}
        override fun capture(text: String, kind: CaptureKind) {}
    }

    private val zone = ZoneId.of("Asia/Kolkata")
    private val clock = FakeClock(LocalDateTime.of(2026, 12, 8, 9, 0).atZone(zone).toInstant().toEpochMilli(), zone)
    private lateinit var repos: TestRepos

    @Before
    fun setUp() {
        repos = TestRepos(clock)
    }

    @After
    fun tearDown() {
        repos.close()
    }

    private fun pumpMain(ms: Long = 20) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun settle(cond: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!cond()) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("Timed out waiting for state")
            pumpMain(25)
            Thread.sleep(10)
        }
    }

    @Test
    fun `CalendarViewModel switches views shifts range and marks tasks done`() = runBlocking {
        val today = LocalDate.of(2026, 12, 8)
        val tid = repos.tasks.create(TaskDraft("Pay invoice", dueDate = today))
        repos.events.create(EventDraft("Review", start = today.atTime(11, 0).atZone(zone), end = today.atTime(12, 0).atZone(zone)))

        val vm = CalendarViewModel(repos.events, repos.tasks, repos.settings, clock)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            settle { !vm.state.value.loading && vm.state.value.occurrences.isNotEmpty() }
            assertEquals(1, vm.state.value.eventsOn(today).size)
            assertEquals(1, vm.state.value.tasksOn(today).size)

            vm.setView(CalendarView.Week)
            vm.shift(forward = true)
            settle { vm.state.value.selected == today.plusWeeks(1) }

            vm.setTaskDone(tid)
            settle { vm.state.value.tasks.isEmpty() }
            assertTrue(repos.tasks.get(tid)!!.isDone)
        } finally {
            sub.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `EventDetailViewModel re-emits when single occurrence override updates`() = runBlocking {
        val day = LocalDate.of(2026, 12, 10)
        val start = day.atTime(9, 0).atZone(zone)
        val occKey = start.toInstant().toEpochMilli()
        val id = repos.events.create(EventDraft("Standup", start = start, end = start.plusHours(1), recurrence = "FREQ=DAILY"))

        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = EventDetailViewModel(id, occKey, repos.events, repos.notes, clock, appScope)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            settle { !vm.state.value.loading && vm.state.value.occurrence != null }
            assertEquals("Standup", vm.state.value.occurrence?.title)

            repos.events.update(id, EventDraft("VIP Standup", start = start.plusHours(1), end = start.plusHours(2)), EditScope.This, occKey)
            settle { vm.state.value.occurrence?.title == "VIP Standup" }

            assertEquals("EventDetailViewModel must observe override updates dynamically", "VIP Standup", vm.state.value.occurrence?.title)
        } finally {
            sub.cancel()
            scope.cancel()
            appScope.cancel()
        }
    }

    @Test
    fun `EventDetailViewModel locates occurrence moved more than 1 day by override`() = runBlocking {
        val day = LocalDate.of(2026, 12, 10)
        val start = day.atTime(9, 0).atZone(zone)
        val occKey = start.toInstant().toEpochMilli()
        val id = repos.events.create(EventDraft("Weekly Sync", start = start, end = start.plusHours(1), recurrence = "FREQ=WEEKLY"))

        val movedStart = day.plusDays(4).atTime(15, 0).atZone(zone)
        repos.events.update(id, EventDraft("Weekly Sync (Moved)", start = movedStart, end = movedStart.plusHours(1)), EditScope.This, occKey)

        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = EventDetailViewModel(id, occKey, repos.events, repos.notes, clock, appScope)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            settle { !vm.state.value.loading && vm.state.value.event != null }
            assertNotNull("Moved occurrence beyond +-1 day must still be found", vm.state.value.occurrence)
            assertEquals(day.plusDays(4), vm.state.value.occurrence?.date)
        } finally {
            sub.cancel()
            scope.cancel()
            appScope.cancel()
        }
    }

    @Test
    fun `EventEditorViewModel loads existing EditScope This override details instead of master event`() = runBlocking {
        val day = LocalDate.of(2026, 12, 10)
        val start = day.atTime(9, 0).atZone(zone)
        val occKey = start.toInstant().toEpochMilli()
        val id = repos.events.create(EventDraft("Master Title", start = start, end = start.plusHours(1), recurrence = "FREQ=DAILY"))

        repos.events.update(id, EventDraft("Overridden Title", description = "Custom desc", location = "Room B", start = start.plusHours(2), end = start.plusHours(3)), EditScope.This, occKey)

        val vm = EventEditorViewModel(EventEditorKey(id = id, occurrence = occKey), repos.events, repos.settings, clock)
        settle { !vm.state.value.loading }

        assertEquals("Overridden Title", vm.state.value.form.title)
        assertEquals("Room B", vm.state.value.form.location)
    }

    @Test
    fun `CalendarRoute preserves user selected Week view when re-composed on Back with epochDay`() {
        val vm = CalendarViewModel(repos.events, repos.tasks, repos.settings, clock)
        var visible by mutableStateOf(true)
        val epochDay = LocalDate.of(2026, 12, 8).toEpochDay()
        compose.setContent {
            QuireTheme {
                CompositionLocalProvider(LocalNavigator provides fakeNav) {
                    if (visible) CalendarRoute(epochDay = epochDay, viewModel = vm)
                }
            }
        }
        compose.waitForIdle()
        vm.setView(CalendarView.Week)
        compose.waitForIdle()
        assertEquals(CalendarView.Week, vm.state.value.view)

        visible = false
        compose.waitForIdle()
        visible = true
        compose.waitForIdle()

        assertEquals("Returning Back to CalendarRoute should preserve Week view instead of resetting to Day", CalendarView.Week, vm.state.value.view)
    }
}
