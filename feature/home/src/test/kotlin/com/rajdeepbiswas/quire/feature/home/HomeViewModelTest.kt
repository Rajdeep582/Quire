package com.rajdeepbiswas.quire.feature.home

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.data.repository.EventDraft
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.data.repository.SyncRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import com.rajdeepbiswas.quire.core.sync.SyncEngine
import com.rajdeepbiswas.quire.core.sync.SyncRegistry
import com.rajdeepbiswas.quire.core.sync.work.SyncScheduler
import com.rajdeepbiswas.quire.core.testing.FakeClock
import com.rajdeepbiswas.quire.core.testing.FakeSyncBackend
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("Asia/Kolkata")
    private val clock = FakeClock(LocalDateTime.of(2026, 12, 8, 9, 0).atZone(zone).toInstant().toEpochMilli(), zone)
    private lateinit var repos: TestRepos
    private lateinit var appScope: CoroutineScope
    private lateinit var prefs: PreferencesRepository
    private lateinit var syncRepo: SyncRepository

    private fun ensureWorkManagerInitialized(context: Context) {
        val wmCls = Class.forName("androidx.work.WorkManager")
        val isInit = wmCls.getMethod("isInitialized").invoke(null) as Boolean
        if (!isInit) {
            val builderCls = Class.forName("androidx.work.Configuration\$Builder")
            val cfg = builderCls.getMethod("build").invoke(builderCls.getConstructor().newInstance())
            wmCls.getMethod("initialize", Context::class.java, Class.forName("androidx.work.Configuration"))
                .invoke(null, context, cfg)
        }
    }

    @Before
    fun setUp() {
        ensureWorkManagerInitialized(context)
        repos = TestRepos(clock)
        appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        prefs = testPrefs(context, appScope)
        val engine = SyncEngine(repos.db, SyncRegistry(emptySet()), FakeSyncBackend(), repos.hlc, clock)
        syncRepo = SyncRepository(engine, SyncScheduler(context))
    }

    @After
    fun tearDown() {
        appScope.cancel()
        repos.close()
    }

    private fun testPrefs(context: Context, scope: CoroutineScope): PreferencesRepository {
        val file = File(context.cacheDir, "home_prefs_${UUID.randomUUID()}.preferences_pb")
        val factoryCls = Class.forName("androidx.datastore.preferences.core.PreferenceDataStoreFactory")
        val instance = factoryCls.getField("INSTANCE").get(null)
        val createMethod = factoryCls.methods.first {
            it.name == "create" && it.parameterTypes.size == 4 && it.parameterTypes[3] == kotlin.jvm.functions.Function0::class.java
        }
        val store = createMethod.invoke(instance, null, emptyList<Any>(), scope, { file })
        val dsCls = Class.forName("com.rajdeepbiswas.quire.core.datastore.PreferencesDataSource")
        val ds = dsCls.constructors.single().newInstance(store)
        return PreferencesRepository::class.java.constructors.single().newInstance(ds) as PreferencesRepository
    }

    private fun pumpMain(ms: Long = 20) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun settle(cond: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!cond()) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("Timed out waiting for home state")
            pumpMain(25)
            Thread.sleep(10)
        }
    }

    @Test
    fun `HomeViewModel aggregates today tasks events doneToday and dismisses brief`() = runBlocking {
        val today = LocalDate.of(2026, 12, 8)
        val doneTask = repos.tasks.create(TaskDraft("Water plants", dueDate = today))
        repos.tasks.setDone(doneTask, true)
        repos.tasks.create(TaskDraft("Call bank", dueDate = today))
        repos.events.create(EventDraft("Dentist", start = today.atTime(14, 0).atZone(zone), end = today.atTime(15, 0).atZone(zone)))

        val vm = HomeViewModel(repos.tasks, repos.events, prefs, repos.settings, syncRepo, repos.ai, clock)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            settle { !vm.state.value.loading && vm.state.value.todayEvents.isNotEmpty() }
            assertEquals(1, vm.state.value.doneToday)
            assertEquals(1, vm.state.value.grouped?.today?.size)
            assertEquals("Dentist", vm.state.value.todayEvents.single().title)
            assertNotNull(vm.state.value.brief)

            vm.dismissBrief()
            settle { vm.state.value.brief == null }
        } finally {
            sub.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `HomeUiState next does not treat an already-started in-progress event as upcoming next up`() = runBlocking {
        val today = LocalDate.of(2026, 12, 8)
        repos.events.create(EventDraft("In Progress", start = today.atTime(8, 30).atZone(zone), end = today.atTime(10, 0).atZone(zone)))

        val vm = HomeViewModel(repos.tasks, repos.events, prefs, repos.settings, syncRepo, repos.ai, clock)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            settle { !vm.state.value.loading && vm.state.value.todayEvents.isNotEmpty() }
            assertNull("Already-started event must not be flagged as 'Next up'", vm.state.value.next)
        } finally {
            sub.cancel()
            scope.cancel()
        }
    }
}
