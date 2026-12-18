package com.rajdeepbiswas.quire.feature.alarms

import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation3.runtime.NavKey
import com.rajdeepbiswas.quire.core.data.repository.AlarmRepository
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.Alarm
import com.rajdeepbiswas.quire.core.navigation.CaptureKind
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.Navigator
import com.rajdeepbiswas.quire.core.navigation.TopLevel
import com.rajdeepbiswas.quire.core.sync.adapter.AlarmSyncAdapter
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class AlarmsViewModelTest {
    @get:Rule
    val compose = createComposeRule()

    private val zone = ZoneId.of("Asia/Kolkata")
    private val clock = FakeClock(LocalDateTime.of(2026, 12, 8, 9, 0).atZone(zone).toInstant().toEpochMilli(), zone)
    private lateinit var repos: TestRepos
    private lateinit var alarmRepo: AlarmRepository

    private val fakeNav = object : Navigator {
        override fun navigate(key: NavKey) {}
        override fun switchTo(destination: TopLevel, key: NavKey) {}
        override fun back() {}
        override fun capture(text: String, kind: CaptureKind) {}
    }

    @Before
    fun setUp() {
        repos = TestRepos(clock)
        alarmRepo = AlarmRepository(repos.db.alarm(), repos.db.syncRows(), AlarmSyncAdapter(repos.db), repos.writer, clock)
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
    fun `AlarmEditorViewModel creates edits and deletes alarms`() = runBlocking {
        val editor = AlarmEditorViewModel(null, alarmRepo)
        settle { !editor.state.value.loading }

        editor.update { it.copy(time = LocalTime.of(6, 30), label = "Run", days = setOf(DayOfWeek.MONDAY)) }
        editor.save()
        settle { editor.state.value.done }

        val created = alarmRepo.all().single()
        assertEquals("Run", created.label)
        assertTrue(created.enabled)

        val editorExisting = AlarmEditorViewModel(created.id, alarmRepo)
        settle { !editorExisting.state.value.loading }
        editorExisting.delete()
        settle { editorExisting.state.value.done }
        assertNull(alarmRepo.get(created.id))
    }

    @Test
    fun `AlarmsViewModel toggles skipNext delete and restore`() = runBlocking {
        val id = alarmRepo.save(Alarm("", LocalTime.of(7, 0), DayOfWeek.entries.toSet(), "Daily", null, true, 10, true, null))
        val vm = AlarmsViewModel(alarmRepo, clock)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            settle { !vm.state.value.loading && vm.state.value.alarms.size == 1 }
            val alarm = vm.state.value.alarms.single()

            vm.skipNext(alarm)
            settle { vm.state.value.alarms.single().skipNextDate != null }
            assertEquals(LocalDate.of(2026, 12, 9), vm.state.value.alarms.single().skipNextDate)

            vm.setEnabled(alarm, false)
            settle { !vm.state.value.alarms.single().enabled }

            vm.delete(vm.state.value.alarms.single())
            settle { vm.state.value.alarms.isEmpty() }

            vm.restore(id)
            settle { vm.state.value.alarms.size == 1 }
        } finally {
            sub.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `AlarmsRoute ignores expired skipNextDate from the past`() = runBlocking {
        val yesterday = LocalDate.of(2026, 12, 7)
        alarmRepo.save(Alarm("", LocalTime.of(7, 0), DayOfWeek.entries.toSet(), "Wake", null, true, 10, true, yesterday))
        val vm = AlarmsViewModel(alarmRepo, clock)

        compose.setContent {
            QuireTheme {
                CompositionLocalProvider(LocalNavigator provides fakeNav) {
                    AlarmsRoute(vm)
                }
            }
        }
        settle { !vm.state.value.loading && vm.state.value.alarms.isNotEmpty() }
        compose.waitForIdle()

        compose.onNodeWithText("Undo skip").assertDoesNotExist()
    }
}
