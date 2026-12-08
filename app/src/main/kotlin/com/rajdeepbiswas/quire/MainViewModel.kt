package com.rajdeepbiswas.quire

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.model.AuthState
import com.rajdeepbiswas.quire.core.model.UserPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(prefs: PreferencesRepository, auth: AuthRepository) : ViewModel() {
    val preferences: StateFlow<UserPreferences?> =
        prefs.preferences.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val auth: StateFlow<AuthState> = auth.state
}
