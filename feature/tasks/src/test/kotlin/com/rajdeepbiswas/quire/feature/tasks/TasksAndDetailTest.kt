package com.rajdeepbiswas.quire.feature.tasks

import android.os.Looper
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import com.rajdeepbiswas.quire.core.data.repository.CaptureRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.domain.TaskGroup
import com.rajdeepbiswas.quire.core.model.TaskPriority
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
import org.junit.Assert.assertNull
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
class TasksAndDetailTest {
    @get:Rule
    val compose = createComposeRule()

    private val zone = ZoneId.of("Asia/Kolkata")
    private val clock = FakeClock(LocalDateTime.of(2026, 12, 8, 14, 0).atZone(zone).toInstant().toEpochMilli(), zone)
    private lateinit var repos: TestRepos
    private lateinit var capture: CaptureRepository

    @Before
    fun setUp() {
        repos = TestRepos(clock)
        capture = CaptureRepository(repos.tasks, repos.events, repos.notes, repos.settings, clock)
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
    fun `Today filter quickAdd defaults due date to today`() = runBlocking {
        val vm = TasksViewModel(repos.tasks, capture, clock)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            settle { !vm.state.value.loading }
            vm.setFilter(TaskFilter.Today)
            vm.quickAdd("Buy stamps")
            settle { vm.state.value.sections.isNotEmpty() }

            val todaySection = vm.state.value.sections.first { it.first == TaskGroup.Today }
            assertEquals("Buy stamps", todaySection.second.single().title)
            assertEquals(LocalDate.of(2026, 12, 8), todaySection.second.single().dueDate)
        } finally {
            sub.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `setDone rolls recurring task to next occurrence and emits effect`() = runBlocking {
        val today = clock.today()
        val id = repos.tasks.create(TaskDraft("Standup", dueDate = today, recurrence = "FREQ=DAILY"))
        val vm = TasksViewModel(repos.tasks, capture, clock)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val effectDeferred = mutableListOf<TasksEffect>()
        val sub = scope.launch { vm.state.collect {} }
        val effJob = scope.launch { vm.effects.collect { effectDeferred += it } }
        try {
            settle { !vm.state.value.loading }
            vm.setDone(id, true)
            settle { effectDeferred.isNotEmpty() }

            val effect = effectDeferred.single() as TasksEffect.Completed
            assertEquals(today.plusDays(1), effect.rolledTo)
            assertEquals(today.plusDays(1), repos.tasks.get(id)?.dueDate)
        } finally {
            effJob.cancel()
            sub.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `Priority sort places scheduled task ahead of unscheduled task of same priority`() = runBlocking {
        val idDated = repos.tasks.create(TaskDraft("Dated task", priority = TaskPriority.P1, dueDate = clock.today()))
        val idUndated = repos.tasks.create(TaskDraft("Undated task", priority = TaskPriority.P1, dueDate = null))
        repos.tasks.setDone(idDated, true)
        repos.tasks.setDone(idUndated, true)

        val vm = TasksViewModel(repos.tasks, capture, clock)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            vm.setFilter(TaskFilter.Completed)
            vm.setSort(TaskSort.Priority)
            settle { vm.state.value.sections.any { it.first == TaskGroup.Completed && it.second.size == 2 } }

            val ordered = vm.state.value.sections.first { it.first == TaskGroup.Completed }.second
            assertEquals("Scheduled P1 task should sort before unscheduled P1 task", idDated, ordered.first().id)
        } finally {
            sub.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `TaskDetailViewModel rename persists when ViewModel clears immediately on Back navigation`() = runBlocking {
        val id = repos.tasks.create(TaskDraft("Old title"))
        val store = ViewModelStore()
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = TaskDetailViewModel(id, repos.tasks, repos.notes, clock, appScope)
        store.put("td", vm)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        settle { vm.state.value.detail?.task?.id == id }

        vm.rename("New title")
        sub.cancel()
        scope.cancel()
        store.clear()

        pumpMain(50)
        Thread.sleep(150)
        pumpMain(50)
        assertEquals("New title", repos.tasks.get(id)?.title)
    }

    @Test
    fun `TaskDetailViewModel delete persists when ViewModel clears immediately on confirm Back`() = runBlocking {
        val id = repos.tasks.create(TaskDraft("To remove"))
        val store = ViewModelStore()
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val vm = TaskDetailViewModel(id, repos.tasks, repos.notes, clock, appScope)
        store.put("td", vm)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        settle { vm.state.value.detail?.task?.id == id }

        vm.delete()
        sub.cancel()
        scope.cancel()
        store.clear()

        pumpMain(50)
        Thread.sleep(150)
        pumpMain(50)
        assertNull("Task deletion must not be cancelled when navigator.back() clears ViewModel", repos.tasks.get(id))
    }

    @Test
    fun `EditableText dispose does not fire spurious commit using stale captured initial value`() {
        var committed: String? = null
        var value by mutableStateOf("Initial A")
        var visible by mutableStateOf(true)
        compose.setContent {
            QuireTheme {
                if (visible) {
                    EditableText(value, { committed = it }, MaterialTheme.typography.bodyLarge, "Title")
                }
            }
        }
        compose.waitForIdle()
        value = "Updated B"
        compose.waitForIdle()
        visible = false
        compose.waitForIdle()
        assertNull("Unedited EditableText should not emit onCommit on dispose after external update", committed)
    }
}
