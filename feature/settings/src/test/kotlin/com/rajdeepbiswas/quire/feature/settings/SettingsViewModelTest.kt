package com.rajdeepbiswas.quire.feature.settings

import android.content.Context
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.data.repository.AccountRepository
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.data.repository.SyncRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import com.rajdeepbiswas.quire.core.model.AccentPreference
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.ThemePreference
import com.rajdeepbiswas.quire.core.network.AuthDataSource
import com.rajdeepbiswas.quire.core.network.RemoteFunctions
import com.rajdeepbiswas.quire.core.notifications.ReliabilityChecker
import com.rajdeepbiswas.quire.core.sync.SyncEngine
import com.rajdeepbiswas.quire.core.sync.SyncRegistry
import com.rajdeepbiswas.quire.core.sync.work.SyncScheduler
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.io.File
import java.time.DayOfWeek
import java.time.Duration
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var repos: TestRepos
    private lateinit var appScope: CoroutineScope
    private lateinit var prefs: PreferencesRepository
    private lateinit var syncRepo: SyncRepository
    private lateinit var backend: FakeSyncBackend
    private lateinit var authRepo: AuthRepository
    private lateinit var accountRepo: AccountRepository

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
        repos = TestRepos()
        appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        prefs = testPrefs(context, appScope)
        backend = FakeSyncBackend()
        val engine = SyncEngine(repos.db, SyncRegistry(emptySet()), backend, repos.hlc, repos.clock)
        val scheduler = SyncScheduler(context)
        syncRepo = SyncRepository(engine, scheduler)
        authRepo = AuthRepository(
            AuthDataSource(TestRepos.offlineSupabase), repos.db, engine, scheduler, { emptySet() }, appScope, context,
        )
        accountRepo = AccountRepository(
            context, repos.db.taskExtras(), repos.db.event(), repos.db.reminder(), repos.db.alarm(), repos.db.note(),
            repos.tasks, repos.diary, RemoteFunctions(TestRepos.offlineSupabase), authRepo,
        )
    }

    @After
    fun tearDown() {
        appScope.cancel()
        repos.close()
    }

    private fun testPrefs(context: Context, scope: CoroutineScope): PreferencesRepository {
        val file = File(context.cacheDir, "settings_prefs_${UUID.randomUUID()}.preferences_pb")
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

    private fun pumpMain(ms: Long = 25) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun settle(cond: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!cond()) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("Timed out waiting for settings state")
            pumpMain(25)
            Thread.sleep(10)
        }
    }

    @Test
    fun `SettingsViewModel updates theme accent and synced preferences`() = runBlocking {
        val vm = SettingsViewModel(prefs, repos.settings, authRepo, syncRepo, accountRepo, repos.diary, ReliabilityChecker(context), repos.clock, appScope)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            vm.setTheme(ThemePreference.Dark)
            vm.setAccent(AccentPreference.Sage)
            vm.updateSynced { it.copy(weekStart = DayOfWeek.SUNDAY, defaultDeliveryMode = DeliveryMode.Alarm) }

            settle {
                vm.state.value.preferences.theme == ThemePreference.Dark &&
                    vm.state.value.preferences.accent == AccentPreference.Sage &&
                    vm.state.value.synced.weekStart == DayOfWeek.SUNDAY
            }
            assertEquals(DeliveryMode.Alarm, vm.state.value.synced.defaultDeliveryMode)
        } finally {
            sub.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `signOut without force surfaces pending change count when outbox has unsynced writes`() = runBlocking {
        backend.offline = true
        repos.tasks.create(TaskDraft("Offline draft"))
        val vm = SettingsViewModel(prefs, repos.settings, authRepo, syncRepo, accountRepo, repos.diary, ReliabilityChecker(context), repos.clock, appScope)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            vm.signOut(force = false)
            settle { !vm.state.value.signingOut && vm.state.value.pendingSignOut != null }
            assertTrue(vm.state.value.pendingSignOut!! > 0)

            vm.dismissSignOut()
            assertEquals(null, vm.state.value.pendingSignOut)
        } finally {
            sub.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `export and deleteAccount surface feedback messages cleanly`() = runBlocking {
        repos.tasks.create(TaskDraft("Export item"))
        val vm = SettingsViewModel(prefs, repos.settings, authRepo, syncRepo, accountRepo, repos.diary, ReliabilityChecker(context), repos.clock, appScope)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        val file = File(context.cacheDir, "settings-export.json")
        try {
            vm.export(Uri.fromFile(file), AccountRepository.Format.Json, includeDiary = false)
            settle { vm.state.value.message == "Export saved" }
            vm.clearMessage()

            vm.deleteAccount()
            settle { !vm.state.value.deleting && vm.state.value.message != null }
            assertFalse(vm.state.value.deleting)
            assertNotNull(vm.state.value.message)
        } finally {
            sub.cancel()
            scope.cancel()
            file.delete()
        }
    }
}
