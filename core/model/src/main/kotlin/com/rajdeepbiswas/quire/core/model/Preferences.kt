package com.rajdeepbiswas.quire.core.model

/** Device-local appearance settings (docs/04-data-model.md: never synced). */
enum class ThemePreference { Light, Dark, System }

enum class AccentPreference { Ink, Sage, Stone }

data class UserPreferences(
    val theme: ThemePreference = ThemePreference.System,
    val accent: AccentPreference = AccentPreference.Ink,
)
