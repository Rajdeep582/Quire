package com.rajdeepbiswas.quire.core.data.repository

import kotlinx.coroutines.async
import androidx.core.content.edit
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context,
) : CurrentUser {
    private val session = context.getSharedPreferences("quire_session", android.content.Context.MODE_PRIVATE)

    override fun id(): String? = (state.value as? AuthState.SignedIn)?.userId

    val state: StateFlow<AuthState> = auth.state.distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, AuthState.Initializing)

    private val _syncReadyForUser = MutableStateFlow<String?>(null)
    val syncReadyForUser: StateFlow<String?> = _syncReadyForUser.asStateFlow()

    val isBackendConfigured: Boolean get() = BackendConfig.isConfigured
    val backendHasKey: Boolean get() = BackendConfig.hasKey

    suspend fun hasSyncedHistory(): Boolean = (db.syncMetaDao().get()?.cursor ?: 0L) > 0L

    /** Stores the Supabase Project URL entered on the sign-in screen (app restart required). */
    fun saveBackendUrl(context: android.content.Context, url: String): Boolean = BackendConfig.saveUrl(context, url)

    /** Starts/stops background sync with the session (call once from Application). */
    fun bindSyncToSession() {
        scope.launch {
            state.collect { s ->
                when (s) {
                    is AuthState.SignedIn -> {
                        ensureOwner(s.userId)
                        if ((db.syncMetaDao().get()?.cursor ?: 0L) == 0L) {
                            engine.syncOnce()
                        }
                        _syncReadyForUser.value = s.userId
                        scheduler.startPeriodic()
                        scheduler.syncNow()
                    }
                    AuthState.SignedOut -> {
                        _syncReadyForUser.value = null
                        scheduler.stopAll()
                    }
                    AuthState.Initializing -> Unit
                }
            }
        }
    }

    fun syncOnForeground() {
        scope.launch {
            val s = state.value
            if (s is AuthState.SignedIn && _syncReadyForUser.value == s.userId) {
                engine.syncOnce()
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
        // Runs to completion on the app scope: the moment auth flips, the UI swaps to the sign-in
        // screen and the caller's ViewModel scope is cancelled — a half-finished sign-out used to
        // leave alarms scheduled or local rows behind. Local cleanup first, auth last.
        scope.async {
            scheduler.stopAll()
            cleanups.get().forEach { runCatching { it.onSignOut() } }
            wipeLocal()
            session.edit(commit = true) { remove(OWNER) }
            auth.signOut()
        }.await()
        return SignOutResult.Done
    }

    /**
     * The local database only ever holds one account's rows. If a different account signs in
     * (or rows survived an interrupted sign-out), clear them before the first sync so nothing
     * from the previous account is shown or pushed to the new one.
     */
    private suspend fun ensureOwner(userId: String) {
        val owner = session.getString(OWNER, null)
        if (owner == userId) return
        val unsynced = runCatching { db.outboxDao().observeCount().first() }.getOrDefault(0)
        if (owner != null || unsynced == 0) {
            cleanups.get().forEach { runCatching { it.onSignOut() } }
            scheduler.stopAll()
            wipeLocal()
        }
        session.edit(commit = true) { putString(OWNER, userId) } // before the first sync
    }

    private suspend fun wipeLocal() {
        engine.resetClock()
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
    }

    private companion object { const val OWNER = "owner" }

}
