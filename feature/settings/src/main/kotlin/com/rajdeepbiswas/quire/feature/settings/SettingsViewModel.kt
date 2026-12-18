package com.rajdeepbiswas.quire.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.data.repository.AccountRepository
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
import com.rajdeepbiswas.quire.core.data.repository.DiaryLockState
import com.rajdeepbiswas.quire.core.data.repository.DiaryRepository
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.data.repository.SettingsRepository
import com.rajdeepbiswas.quire.core.data.repository.SignOutResult
import com.rajdeepbiswas.quire.core.data.repository.SyncRepository
import com.rajdeepbiswas.quire.core.model.AccentPreference
import com.rajdeepbiswas.quire.core.model.AuthState
import com.rajdeepbiswas.quire.core.model.SyncStatus
import com.rajdeepbiswas.quire.core.model.SyncedSettings
import com.rajdeepbiswas.quire.core.model.ThemePreference
import com.rajdeepbiswas.quire.core.model.UserPreferences
import com.rajdeepbiswas.quire.core.notifications.ReliabilityChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val synced: SyncedSettings = SyncedSettings(),
    val email: String? = null,
    val sync: SyncStatus = SyncStatus(),
    val nowMillis: Long = 0,
    val signingOut: Boolean = false,
    val pendingSignOut: Int? = null,
    val diaryUnlocked: Boolean = false,
    val message: String? = null,
    val deleting: Boolean = false,
    val reliabilityIssues: Int = 0,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: PreferencesRepository,
    private val settings: SettingsRepository,
    private val auth: AuthRepository,
    private val sync: SyncRepository,
    private val account: AccountRepository,
    private val diary: DiaryRepository,
    private val reliability: ReliabilityChecker,
    private val clock: Clock,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {
    private val local = MutableStateFlow(SettingsUiState())

    val state: StateFlow<SettingsUiState> = combine(
        combine(prefs.preferences, settings.settings) { p, s -> p to s }, auth.state, sync.status, diary.lockState, local,
    ) { (p, s), a, st, lock, l ->
        l.copy(preferences = p, synced = s, email = (a as? AuthState.SignedIn)?.email, sync = st, nowMillis = clock.nowMillis(), diaryUnlocked = lock == DiaryLockState.Unlocked)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun refreshReliability() = local.update { it.copy(reliabilityIssues = reliability.run().count { c -> !c.ok }) }
    fun setTheme(theme: ThemePreference) = viewModelScope.launch { prefs.setTheme(theme) }
    fun setAccent(accent: AccentPreference) = viewModelScope.launch { prefs.setAccent(accent) }
    fun updateSynced(change: (SyncedSettings) -> SyncedSettings) = viewModelScope.launch { settings.update(change) }
    fun syncNow() = sync.syncNow()
    fun clearMessage() = local.update { it.copy(message = null) }

    fun export(uri: Uri, format: AccountRepository.Format, includeDiary: Boolean) = viewModelScope.launch {
        val ok = account.export(uri, format, includeDiary)
        local.update { it.copy(message = if (ok) "Export saved" else "Export failed") }
    }

    fun deleteAccount() {
        local.update { it.copy(deleting = true) }
        appScope.launch {
            val r = account.deleteAccount()
            local.update { it.copy(deleting = false, message = if (r == AccountRepository.DeleteResult.Failed) "Couldn't delete the account. Check your connection and try again." else null) }
        }
    }

    fun signOut(force: Boolean = false) = viewModelScope.launch {
        local.update { it.copy(signingOut = true, pendingSignOut = null) }
        when (val r = auth.signOut(force)) {
            SignOutResult.Done -> local.update { it.copy(signingOut = false) }
            is SignOutResult.PendingChanges -> local.update { it.copy(signingOut = false, pendingSignOut = r.count) }
        }
    }

    fun dismissSignOut() = local.update { it.copy(pendingSignOut = null) }
}

@HiltViewModel
class ReliabilityViewModel @Inject constructor(private val checker: ReliabilityChecker) : ViewModel() {
    private val _checks = MutableStateFlow<List<ReliabilityChecker.Check>>(emptyList())
    val checks: StateFlow<List<ReliabilityChecker.Check>> = _checks
    fun refresh() { _checks.value = checker.run() }
}
