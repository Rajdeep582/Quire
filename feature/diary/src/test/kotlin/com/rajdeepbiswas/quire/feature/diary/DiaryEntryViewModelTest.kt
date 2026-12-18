package com.rajdeepbiswas.quire.feature.diary

import android.content.Context
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.model.DiaryPayload
import com.rajdeepbiswas.quire.core.navigation.DiaryEntryKey
import com.rajdeepbiswas.quire.core.testing.FakeClock
import com.rajdeepbiswas.quire.core.testing.TestRepos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DiaryEntryViewModelTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val clock = FakeClock(LocalDateTime.of(2026, 12, 9, 9, 0).atZone(zone).toInstant().toEpochMilli(), zone)
    private lateinit var repos: TestRepos
    private lateinit var appScope: CoroutineScope
    private lateinit var prefs: PreferencesRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repos = TestRepos(clock)
        appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        prefs = testPrefs(ApplicationProvider.getApplicationContext(), appScope)
    }

    @After
    fun tearDown() {
        appScope.cancel()
        repos.close()
        Dispatchers.resetMain()
    }

    private fun testPrefs(context: Context, scope: CoroutineScope): PreferencesRepository {
        val file = File(context.cacheDir, "diary_prefs_${UUID.randomUUID()}.preferences_pb")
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

    private suspend fun settle(cond: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(5_000) { while (!cond()) delay(10) }
    }

    @Test
    fun `DiaryViewModel lists and filters entries by month`() = runBlocking {
        repos.diary.save(null, LocalDate.of(2026, 12, 9), DiaryPayload(title = "Dec", body = "cold morning"))
        repos.diary.save(null, LocalDate.of(2026, 11, 2), DiaryPayload(title = "Nov", body = "autumn"))

        val vm = DiaryViewModel(repos.diary, prefs, clock)
        val sub = launch(Dispatchers.Unconfined) { vm.state.collect {} }
        try {
            settle { vm.state.value.entries.size == 2 }
            assertEquals(2, vm.state.value.months.size)
            vm.setMonth(java.time.YearMonth.of(2026, 11))
            settle { vm.state.value.visible.size == 1 }
            assertEquals("Nov", vm.state.value.visible.single().title)
        } finally {
            sub.cancel()
        }
    }

    @Test
    fun `DiaryEntryViewModel done saves entry cleanly`() = runBlocking {
        val vm = DiaryEntryViewModel(DiaryEntryKey(id = null, epochDay = LocalDate.of(2026, 12, 9).toEpochDay(), edit = true), repos.diary, prefs, clock, appScope)
        settle { !vm.state.value.loading }
        vm.update { it.copy(title = "Today", body = "Finished tests") }
        vm.done()
        settle { !vm.state.value.editing && vm.state.value.id != null }

        val saved = repos.diary.entries.first().single()
        assertEquals("Today", saved.title)
        assertTrue(saved.words >= 2)
    }

    @Test
    fun `DiaryEntryViewModel saveNow followed by immediate onCleared creates at most one entry`() = runBlocking {
        val store = ViewModelStore()
        val vm = DiaryEntryViewModel(DiaryEntryKey(id = null, epochDay = LocalDate.of(2026, 12, 9).toEpochDay(), edit = true), repos.diary, prefs, clock, appScope)
        store.put("de", vm)
        settle { !vm.state.value.loading }

        vm.update { it.copy(title = "Quick note", body = "Race test body") }
        // Mirrors DiaryEntryScreen Back icon: viewModel.saveNow(); navigator.back()
        vm.saveNow()
        store.clear()

        delay(400)
        assertEquals("Racy saveNow() + onCleared() must create exactly 1 entry, not duplicates", 1, repos.diary.entries.first().size)
    }
}
