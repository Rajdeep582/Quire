package com.rajdeepbiswas.quire.feature.search

import android.content.Context
import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation3.runtime.NavKey
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.DiaryPayload
import com.rajdeepbiswas.quire.core.model.SearchResult
import com.rajdeepbiswas.quire.core.navigation.CaptureKind
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.Navigator
import com.rajdeepbiswas.quire.core.navigation.TopLevel
import com.rajdeepbiswas.quire.core.testing.TestRepos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.io.File
import java.time.Duration
import java.time.LocalDate
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class SearchViewModelTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var repos: TestRepos
    private lateinit var appScope: CoroutineScope
    private lateinit var prefs: PreferencesRepository

    private val fakeNav = object : Navigator {
        override fun navigate(key: NavKey) {}
        override fun switchTo(destination: TopLevel, key: NavKey) {}
        override fun back() {}
        override fun capture(text: String, kind: CaptureKind) {}
    }

    @Before
    fun setUp() {
        repos = TestRepos()
        appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        prefs = testPrefs(ApplicationProvider.getApplicationContext(), appScope)
    }

    @After
    fun tearDown() {
        appScope.cancel()
        repos.close()
    }

    private fun testPrefs(context: Context, scope: CoroutineScope): PreferencesRepository {
        val file = File(context.cacheDir, "search_prefs_${UUID.randomUUID()}.preferences_pb")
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
            if (System.currentTimeMillis() > deadline) throw AssertionError("Timed out waiting for search state")
            pumpMain(50)
            Thread.sleep(15)
        }
    }

    @Test
    fun `SearchViewModel finds tasks and diary entries and stores recent queries`() = runBlocking {
        repos.tasks.create(TaskDraft("Buy coffee beans"))
        repos.diary.save(null, LocalDate.of(2026, 12, 9), DiaryPayload(title = "Cafe", body = "Morning coffee walk"))

        val vm = SearchViewModel(repos.search, repos.diary, prefs)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val sub = scope.launch { vm.state.collect {} }
        try {
            vm.setQuery("coffee")
            pumpMain(300)
            settle { vm.state.value.searched && vm.state.value.results.size == 2 }

            assertTrue(vm.state.value.results.any { it.kind == SearchResult.Kind.Task })
            assertTrue(vm.state.value.results.any { it.kind == SearchResult.Kind.Diary })

            vm.remember()
            settle { vm.state.value.recent == listOf("coffee") }

            vm.clearRecent()
            settle { vm.state.value.recent.isEmpty() }
            assertEquals(emptyList<String>(), vm.state.value.recent)
        } finally {
            sub.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `SearchRoute uses proper pluralization instead of Diarys header`() = runBlocking {
        repos.diary.save(null, LocalDate.of(2026, 12, 9), DiaryPayload(title = "Tea", body = "Green matcha tea"))
        val vm = SearchViewModel(repos.search, repos.diary, prefs)

        compose.setContent {
            QuireTheme {
                CompositionLocalProvider(LocalNavigator provides fakeNav) {
                    SearchRoute(vm)
                }
            }
        }
        vm.setQuery("matcha")
        pumpMain(300)
        settle { vm.state.value.searched && vm.state.value.results.isNotEmpty() }
        compose.waitForIdle()

        compose.onNodeWithText("Diarys", substring = true, ignoreCase = true).assertDoesNotExist()
    }
}
