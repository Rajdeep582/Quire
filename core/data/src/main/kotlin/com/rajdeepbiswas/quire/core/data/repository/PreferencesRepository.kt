package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.datastore.PreferencesDataSource
import com.rajdeepbiswas.quire.core.model.AccentPreference
import com.rajdeepbiswas.quire.core.model.ThemePreference
import com.rajdeepbiswas.quire.core.model.UserPreferences
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class PreferencesRepository @Inject constructor(private val source: PreferencesDataSource) {
    val preferences: Flow<UserPreferences> = source.preferences
    suspend fun setTheme(theme: ThemePreference) = source.setTheme(theme)
    suspend fun setAccent(accent: AccentPreference) = source.setAccent(accent)
    suspend fun setOnboarded(done: Boolean) = source.setOnboarded(done)
    suspend fun setDiaryLockSeconds(seconds: Int) = source.setDiaryLockSeconds(seconds)
    suspend fun setDiaryStyle(font: String, size: Float, spacing: Float) = source.setDiaryStyle(font, size, spacing)
    suspend fun setBriefDismissed(epochDay: Long) = source.setBriefDismissed(epochDay)
    suspend fun addRecentSearch(q: String) = source.addRecentSearch(q)
    suspend fun clearRecentSearches() = source.clearRecentSearches()
    suspend fun clearDeviceSettings() = source.clear()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PreferencesCleanupModule {
    @Binds @IntoSet abstract fun cleanup(impl: PreferencesCleanup): SessionCleanup
}

class PreferencesCleanup @Inject constructor(private val prefs: PreferencesRepository) : SessionCleanup {
    override suspend fun onSignOut() {
        prefs.clearDeviceSettings()
    }
}
