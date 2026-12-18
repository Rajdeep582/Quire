package com.rajdeepbiswas.quire.feature.auth

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class SignInViewModelTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var repos: TestRepos
    private lateinit var appScope: CoroutineScope
    private lateinit var authRepo: AuthRepository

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
        authRepo = AuthRepository(
            AuthDataSource(TestRepos.offlineSupabase),
            repos.db,
            SyncEngine(repos.db, SyncRegistry(emptySet()), FakeSyncBackend(), repos.hlc, repos.clock),
            SyncScheduler(context),
            { emptySet() },
            appScope,
            context,
        )
    }

    @After
    fun tearDown() {
        appScope.cancel()
        repos.close()
    }

    private fun pumpMain(ms: Long = 25) {
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    }

    private fun settle(cond: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!cond()) {
            if (System.currentTimeMillis() > deadline) throw AssertionError("Timed out waiting for auth state")
            pumpMain(25)
            Thread.sleep(10)
        }
    }

    @Test
    fun `submit validates email and minimum 8 character password before calling backend`() {
        val vm = SignInViewModel(authRepo)
        vm.onEmail("not-an-email")
        vm.onPassword("12345")
        vm.submit()

        assertEquals(R.string.auth_error_invalid_email, vm.state.value.emailError)
        assertEquals(R.string.auth_error_short_password, vm.state.value.passwordError)
        assertFalse(vm.state.value.loading)

        vm.onEmail("user@example.com")
        assertNull(vm.state.value.emailError)
        vm.onPassword("validpass1")
        assertNull(vm.state.value.passwordError)
    }

    @Test
    fun `toggleMode switches between sign in and sign up and clears errors`() {
        val vm = SignInViewModel(authRepo)
        assertFalse(vm.state.value.signUp)
        vm.toggleMode()
        assertTrue(vm.state.value.signUp)
        assertNull(vm.state.value.formError)
    }

    @Test
    fun `valid credentials with unreachable backend surfaces failure instead of hanging in loading`() {
        val vm = SignInViewModel(authRepo)
        vm.onEmail("user@example.com")
        vm.onPassword("password123")
        vm.submit()

        settle { !vm.state.value.loading && vm.state.value.formError != null }
        assertNotNull(vm.state.value.formError)
    }

    @Test
    fun `saveProjectUrl validates url format`() {
        val vm = SignInViewModel(authRepo)
        assertFalse(vm.saveProjectUrl(context, "http://insecure.example.com"))
    }
}
