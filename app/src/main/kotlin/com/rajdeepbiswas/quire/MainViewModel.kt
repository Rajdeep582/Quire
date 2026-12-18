package com.rajdeepbiswas.quire

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.data.repository.SettingsRepository
import com.rajdeepbiswas.quire.core.model.AuthState
import com.rajdeepbiswas.quire.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** What an external entry point asked for: a deep-link target, shared text, or a capture shortcut. */
sealed interface Launch {
    data class Open(val target: String) : Launch
    data class Capture(val text: String, val kind: String) : Launch
}

@HiltViewModel
class MainViewModel @Inject constructor(
    prefs: PreferencesRepository,
    auth: AuthRepository,
    settings: SettingsRepository,
) : ViewModel() {
    val preferences: StateFlow<UserPreferences?> =
        prefs.preferences.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val auth: StateFlow<AuthState> = auth.state
    val awaitingCloudSetup: StateFlow<Boolean> = combine(
        prefs.preferences, auth.state, auth.syncReadyForUser, settings.hasSettings,
    ) { p, a, readyUser, hasSettings ->
        if (a is AuthState.SignedIn && !p.onboarded) {
            when {
                readyUser != a.userId -> true
                hasSettings || auth.hasSyncedHistory() -> {
                    prefs.setOnboarded(true)
                    true
                }
                else -> false
            }
        } else {
            false
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Pending launch request; consumed by the app shell once signed in. */
    val launch = MutableStateFlow<Launch?>(null)
}
