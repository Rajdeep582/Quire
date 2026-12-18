package com.rajdeepbiswas.quire.feature.capture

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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CreateViewModelEdgeCasesTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val clock = FakeClock(LocalDateTime.of(2026, 12, 8, 14, 20).atZone(zone).toInstant().toEpochMilli(), zone)
    private lateinit var repos: TestRepos

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repos = TestRepos(clock)
    }

    @After
    fun tearDown() {
        repos.close()
        Dispatchers.resetMain()
    }

    private suspend fun settle(cond: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(5_000) { while (!cond()) delay(10) }
    }

    @Test
    fun `saving input containing only temporal tokens does not save temporal phrase as task title`() = runBlocking {
        val vm = CreateViewModel(com.rajdeepbiswas.quire.core.navigation.CreateKey(), repos.tasks, repos.events, repos.notes, repos.settings, repos.search, repos.ai, clock)
        settle { !vm.state.value.saving && vm.state.value.today == clock.today() }

        vm.setTitle("tomorrow 6pm")
        vm.save()
        delay(250)

        assertNull("Input with empty parsedTitle should require a title rather than saving 'tomorrow 6pm'", vm.state.value.savedId)
        assertTrue(repos.tasks.observeTasks().first().isEmpty())
    }
}
