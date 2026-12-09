package com.rajdeepbiswas.quire.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
import com.rajdeepbiswas.quire.core.data.repository.SessionCleanup
import com.rajdeepbiswas.quire.core.data.repository.SignOutResult
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import com.rajdeepbiswas.quire.core.network.AuthDataSource
import com.rajdeepbiswas.quire.core.sync.SyncEngine
import com.rajdeepbiswas.quire.core.sync.SyncRegistry
import com.rajdeepbiswas.quire.core.sync.work.SyncScheduler
import com.rajdeepbiswas.quire.core.testing.FakeSyncBackend
import com.rajdeepbiswas.quire.core.testing.TestRepos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.atomic.AtomicInteger

/** Sign-out must always finish: wipe the phone's copy and run every cleanup (alarms, diary). */
@RunWith(RobolectricTestRunner::class)
class AuthRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repos = TestRepos()
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val cleanups = AtomicInteger()
    private lateinit var auth: AuthRepository

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        auth = AuthRepository(
            AuthDataSource(TestRepos.offlineSupabase), repos.db,
            SyncEngine(repos.db, SyncRegistry(emptySet()), FakeSyncBackend(), repos.hlc, repos.clock),
            SyncScheduler(context), { setOf(SessionCleanup { cleanups.incrementAndGet() }) }, appScope, context,
        )
    }

    @After fun tearDown() { appScope.cancel(); repos.close() }

    @Test
    fun `sign-out wipes local data and runs cleanups`() = runBlocking {
        repos.tasks.create(TaskDraft(title = "Private"))
        assertEquals(SignOutResult.Done, auth.signOut(force = true))
        assertTrue(repos.tasks.observeTasks().first().isEmpty())
        assertEquals(1, cleanups.get())
    }

    @Test
    fun `sign-out still completes when the screen that started it closes immediately`() = runBlocking {
        repos.tasks.create(TaskDraft(title = "Private"))
        val screen = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        screen.launch { auth.signOut(force = true) }
        delay(5)
        screen.cancel() // UI swaps to sign-in → ViewModel cleared
        withTimeout(5_000) { while (repos.tasks.observeTasks().first().isNotEmpty() || cleanups.get() == 0) delay(20) }
        assertEquals(1, cleanups.get())
    }
}
