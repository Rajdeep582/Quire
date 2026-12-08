package com.rajdeepbiswas.quire.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/** Route keys (docs/02-flows.md §2). Features navigate only through these — never to each other's code. */
@Serializable data object HomeKey : NavKey
@Serializable data class TasksKey(val filter: String? = null) : NavKey
@Serializable data class TaskDetailKey(val id: String) : NavKey
@Serializable data class CalendarKey(val epochDay: Long? = null) : NavKey
@Serializable data class EventDetailKey(val id: String, val occurrence: Long? = null) : NavKey

/** New event when [id] is null (optionally at [epochDay] / [startMinute]); edit otherwise. */
@Serializable data class EventEditorKey(
    val id: String? = null,
    val epochDay: Long? = null,
    val startMinute: Int? = null,
    val occurrence: Long? = null,
) : NavKey

/**
 * Full "New …" screen with type tabs and every option (docs/03-screens.md §15, revised 2026-12-08).
 * [type] = task | event | note; [epochDay]/[startMinute] prefill the schedule; [text] prefills the title.
 */
@Serializable data class CreateKey(
    val type: String = "task",
    val epochDay: Long? = null,
    val startMinute: Int? = null,
    val text: String = "",
) : NavKey

@Serializable data object NotesKey : NavKey
@Serializable data class NoteEditorKey(val id: String) : NavKey
@Serializable data object DiaryKey : NavKey
@Serializable data class DiaryEntryKey(val id: String? = null, val epochDay: Long? = null, val edit: Boolean = true) : NavKey
@Serializable data object AlarmsKey : NavKey
@Serializable data class AlarmEditorKey(val id: String? = null) : NavKey
@Serializable data object SearchKey : NavKey
@Serializable data object SettingsKey : NavKey
@Serializable data object ReliabilityKey : NavKey

/** Bottom-bar destinations (Home and Diary are mandatory entries, brief §3.G). */
enum class TopLevel(val root: NavKey) {
    Home(HomeKey), Tasks(TasksKey()), Calendar(CalendarKey()), Notes(NotesKey), Diary(DiaryKey)
}

/** Parses an in-app target ("task:<id>", "event:<id>", "alarms", "home"…) from notifications/shortcuts. */
fun parseTarget(target: String): Pair<TopLevel, NavKey>? {
    val (kind, id) = target.split(":", limit = 2).let { it[0] to it.getOrNull(1) }
    return when (kind) {
        "home" -> TopLevel.Home to HomeKey
        "task" -> id?.let { TopLevel.Tasks to TaskDetailKey(it) }
        "tasks" -> TopLevel.Tasks to TasksKey(id)
        "event" -> id?.let { TopLevel.Calendar to EventDetailKey(it) }
        "calendar" -> TopLevel.Calendar to CalendarKey(id?.toLongOrNull())
        "note" -> id?.let { TopLevel.Notes to NoteEditorKey(it) }
        "notes" -> TopLevel.Notes to NotesKey
        "diary" -> TopLevel.Diary to DiaryKey
        "alarm", "alarms" -> TopLevel.Home to AlarmsKey
        "search" -> TopLevel.Home to SearchKey
        "settings" -> TopLevel.Home to SettingsKey
        "reliability" -> TopLevel.Home to ReliabilityKey
        else -> null
    }
}
