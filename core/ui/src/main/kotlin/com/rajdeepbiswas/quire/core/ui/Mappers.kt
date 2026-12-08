package com.rajdeepbiswas.quire.core.ui

import com.rajdeepbiswas.quire.core.designsystem.component.Priority
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireAccent
import com.rajdeepbiswas.quire.core.designsystem.theme.ThemeMode
import com.rajdeepbiswas.quire.core.model.AccentPreference
import com.rajdeepbiswas.quire.core.model.TaskPriority
import com.rajdeepbiswas.quire.core.model.ThemePreference

fun ThemePreference.toThemeMode(): ThemeMode = when (this) {
    ThemePreference.Light -> ThemeMode.Light
    ThemePreference.Dark -> ThemeMode.Dark
    ThemePreference.System -> ThemeMode.System
}

fun AccentPreference.toAccent(): QuireAccent = when (this) {
    AccentPreference.Ink -> QuireAccent.Ink
    AccentPreference.Sage -> QuireAccent.Sage
    AccentPreference.Stone -> QuireAccent.Stone
}

fun TaskPriority.toUi(): Priority = when (this) {
    TaskPriority.P1 -> Priority.P1
    TaskPriority.P2 -> Priority.P2
    TaskPriority.P3 -> Priority.P3
    TaskPriority.None -> Priority.None
}
