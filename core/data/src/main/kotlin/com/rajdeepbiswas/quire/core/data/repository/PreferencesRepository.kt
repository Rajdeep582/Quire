package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.datastore.PreferencesDataSource
import com.rajdeepbiswas.quire.core.model.AccentPreference
import com.rajdeepbiswas.quire.core.model.ThemePreference
import com.rajdeepbiswas.quire.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class PreferencesRepository @Inject constructor(private val source: PreferencesDataSource) {
    val preferences: Flow<UserPreferences> = source.preferences
    suspend fun setTheme(theme: ThemePreference) = source.setTheme(theme)
    suspend fun setAccent(accent: AccentPreference) = source.setAccent(accent)
}
