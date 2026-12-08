package com.rajdeepbiswas.quire.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.data.repository.SignOutResult
import com.rajdeepbiswas.quire.core.data.repository.SyncRepository
import com.rajdeepbiswas.quire.core.model.AccentPreference
import com.rajdeepbiswas.quire.core.model.AuthState
import com.rajdeepbiswas.quire.core.model.SyncStatus
import com.rajdeepbiswas.quire.core.model.ThemePreference
import com.rajdeepbiswas.quire.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val email: String? = null,
    val sync: SyncStatus = SyncStatus(),
    val nowMillis: Long = 0,
    val signingOut: Boolean = false,
    val pendingSignOut: Int? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: PreferencesRepository,
    private val auth: AuthRepository,
    private val sync: SyncRepository,
    private val clock: Clock,
) : ViewModel() {
    private val local = MutableStateFlow(SettingsUiState())

    val state: StateFlow<SettingsUiState> = combine(prefs.preferences, auth.state, sync.status, local) { p, a, s, l ->
        l.copy(preferences = p, email = (a as? AuthState.SignedIn)?.email, sync = s, nowMillis = clock.nowMillis())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setTheme(theme: ThemePreference) = viewModelScope.launch { prefs.setTheme(theme) }
    fun setAccent(accent: AccentPreference) = viewModelScope.launch { prefs.setAccent(accent) }
    fun syncNow() = sync.syncNow()

    fun signOut(force: Boolean = false) = viewModelScope.launch {
        local.value = local.value.copy(signingOut = true, pendingSignOut = null)
        when (val r = auth.signOut(force)) {
            SignOutResult.Done -> local.value = local.value.copy(signingOut = false)
            is SignOutResult.PendingChanges -> local.value = local.value.copy(signingOut = false, pendingSignOut = r.count)
        }
    }

    fun dismissSignOut() {
        local.value = local.value.copy(pendingSignOut = null)
    }
}
