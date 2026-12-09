package com.rajdeepbiswas.quire.core.model

/** Device-local appearance settings (docs/04-data-model.md: never synced). */
enum class ThemePreference { Light, Dark, System }

enum class AccentPreference { Ink, Sage, Stone }

data class UserPreferences(
    val theme: ThemePreference = ThemePreference.System,
    val accent: AccentPreference = AccentPreference.Ink,
    val onboarded: Boolean = false,
    /** Diary auto-lock after backgrounding, seconds (0 = immediately). */
    val diaryLockSeconds: Int = 60,
    val diaryFont: String = "ModernSerif",
    val diaryFontSize: Float = 18f,
    val diaryLineSpacing: Float = 1.6f,
    /** Epoch day the Home daily-brief card was dismissed. */
    val briefDismissedDay: Long = -1,
    val recentSearches: List<String> = emptyList(),
)
