package com.rajdeepbiswas.quire.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Route keys (docs/02-flows.md §2). Features navigate only through these — never to each other's code. */
@Serializable data object HomeKey : NavKey
@Serializable data object TasksKey : NavKey
@Serializable data class CalendarKey(val epochDay: Long? = null) : NavKey
@Serializable data object NotesKey : NavKey
@Serializable data object DiaryKey : NavKey
@Serializable data object SettingsKey : NavKey

/** Bottom-bar destinations (Home and Diary are mandatory entries, brief §3.G). */
enum class TopLevel(val root: NavKey) {
    Home(HomeKey), Tasks(TasksKey), Calendar(CalendarKey()), Notes(NotesKey), Diary(DiaryKey)
}
