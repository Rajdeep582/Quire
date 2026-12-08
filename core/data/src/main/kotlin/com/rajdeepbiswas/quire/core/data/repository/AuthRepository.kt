package com.rajdeepbiswas.quire.core.data.repository

import androidx.room3.withWriteTransaction
import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.database.QuireDatabase
import com.rajdeepbiswas.quire.core.model.AuthResult
import com.rajdeepbiswas.quire.core.model.AuthState
import com.rajdeepbiswas.quire.core.network.AuthDataSource
import com.rajdeepbiswas.quire.core.network.BackendConfig
import com.rajdeepbiswas.quire.core.sync.SyncEngine
import com.rajdeepbiswas.quire.core.sync.work.SyncScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SignOutResult {
    data object Done : SignOutResult
    /** Unsynced local changes would be lost; caller must confirm with force = true. */
    data class PendingChanges(val count: Int) : SignOutResult
}

@Singleton
class AuthRepository @Inject constructor(
    private val auth: AuthDataSource,
    private val db: QuireDatabase,
    private val engine: SyncEngine,
    private val scheduler: SyncScheduler,
    private val cleanups: dagger.Lazy<Set<@JvmSuppressWildcards SessionCleanup>>,
    @ApplicationScope private val scope: CoroutineScope,
) : CurrentUser {
    override fun id(): String? = (state.value as? AuthState.SignedIn)?.userId

    val state: StateFlow<AuthState> = auth.state.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, AuthState.Initializing)

    val isBackendConfigured: Boolean get() = BackendConfig.isConfigured
    val backendHasKey: Boolean get() = BackendConfig.hasKey

    /** Stores the Supabase Project URL entered on the sign-in screen (app restart required). */
    fun saveBackendUrl(context: android.content.Context, url: String): Boolean = BackendConfig.saveUrl(context, url)

    /** Starts/stops background sync with the session (call once from Application). */
    fun bindSyncToSession() {
        scope.launch {
            state.collect { s ->
                when (s) {
                    is AuthState.SignedIn -> {
                        scheduler.startPeriodic()
                        scheduler.syncNow()
                    }
                    AuthState.SignedOut -> scheduler.stopAll()
                    AuthState.Initializing -> Unit
                }
            }
        }
    }

    suspend fun signIn(email: String, password: String): AuthResult = auth.signIn(email.trim(), password)

    suspend fun signUp(email: String, password: String): AuthResult = auth.signUp(email.trim(), password)

    suspend fun signOut(force: Boolean): SignOutResult {
        if (!force) {
            engine.syncOnce()
            val pending = engine.status.first().pendingChanges
            if (pending > 0) return SignOutResult.PendingChanges(pending)
        }
        scheduler.stopAll()
        auth.signOut()
        cleanups.get().forEach { runCatching { it.onSignOut() } }
        db.withWriteTransaction {
            db.outboxDao().deleteAll()
            db.taskDao().deleteAll()
            db.syncMetaDao().deleteAll()
            db.scheduledAlarm().deleteAll()
            with(db.syncRows()) {
                clearSubtask(); clearTaskList(); clearTag(); clearTaskTag(); clearEvent(); clearEventOverride()
                clearReminder(); clearAlarm(); clearNote(); clearNoteLink(); clearDiaryEntry(); clearDiaryKeyring()
                clearSettingsSynced()
            }
        }
        return SignOutResult.Done
    }

}
