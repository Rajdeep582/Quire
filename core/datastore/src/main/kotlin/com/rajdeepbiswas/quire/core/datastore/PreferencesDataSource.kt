package com.rajdeepbiswas.quire.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.rajdeepbiswas.quire.core.model.AccentPreference
import com.rajdeepbiswas.quire.core.model.ThemePreference
import com.rajdeepbiswas.quire.core.model.UserPreferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Device-local preferences (theme, accent). Never synced (docs/04-data-model.md §2). */
@Singleton
class PreferencesDataSource @Inject constructor(private val store: DataStore<Preferences>) {
    val preferences: Flow<UserPreferences> = store.data.map { p ->
        UserPreferences(
            theme = p[THEME]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() } ?: ThemePreference.System,
            accent = p[ACCENT]?.let { runCatching { AccentPreference.valueOf(it) }.getOrNull() } ?: AccentPreference.Ink,
            onboarded = p[ONBOARDED] ?: false,
            diaryLockSeconds = p[DIARY_LOCK] ?: 60,
            diaryFont = p[DIARY_FONT] ?: "ModernSerif",
            diaryFontSize = p[DIARY_SIZE] ?: 18f,
            diaryLineSpacing = p[DIARY_SPACING] ?: 1.6f,
            briefDismissedDay = p[BRIEF_DISMISSED] ?: -1,
            recentSearches = p[RECENT]?.split('\u0001')?.filter { it.isNotBlank() } ?: emptyList(),
        )
    }

    suspend fun setTheme(theme: ThemePreference) {
        store.edit { it[THEME] = theme.name }
    }

    suspend fun setAccent(accent: AccentPreference) {
        store.edit { it[ACCENT] = accent.name }
    }

    suspend fun setOnboarded(done: Boolean) { store.edit { it[ONBOARDED] = done } }
    suspend fun setDiaryLockSeconds(seconds: Int) { store.edit { it[DIARY_LOCK] = seconds } }
    suspend fun setDiaryStyle(font: String, size: Float, spacing: Float) {
        store.edit { it[DIARY_FONT] = font; it[DIARY_SIZE] = size; it[DIARY_SPACING] = spacing }
    }
    suspend fun setBriefDismissed(epochDay: Long) { store.edit { it[BRIEF_DISMISSED] = epochDay } }
    suspend fun addRecentSearch(q: String) {
        store.edit { p ->
            val list = (listOf(q) + (p[RECENT]?.split('\u0001') ?: emptyList())).filter { it.isNotBlank() }.distinct().take(8)
            p[RECENT] = list.joinToString("\u0001")
        }
    }
    suspend fun clearRecentSearches() { store.edit { it.remove(RECENT) } }

    suspend fun clear() {
        store.edit { it.clear() }
    }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val ACCENT = stringPreferencesKey("accent")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val DIARY_LOCK = intPreferencesKey("diary_lock_seconds")
        val DIARY_FONT = stringPreferencesKey("diary_font")
        val DIARY_SIZE = floatPreferencesKey("diary_font_size")
        val DIARY_SPACING = floatPreferencesKey("diary_line_spacing")
        val BRIEF_DISMISSED = longPreferencesKey("brief_dismissed_day")
        val RECENT = stringPreferencesKey("recent_searches")
    }
}

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides
    @Singleton
    fun preferences(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("user_preferences") }
}
