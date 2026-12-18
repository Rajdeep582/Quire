package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.database.dao.EventDao
import com.rajdeepbiswas.quire.core.database.dao.NoteDao
import com.rajdeepbiswas.quire.core.database.dao.TaskExtrasDao
import com.rajdeepbiswas.quire.core.model.SearchResult
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

/**
 * Global search over tasks, events and notes (LIKE on indexed local rows — small personal datasets).
 * Diary entries are searched separately, only while the diary is unlocked (they are encrypted at rest).
 */
class SearchRepository @Inject constructor(
    private val tasks: TaskExtrasDao,
    private val events: EventDao,
    private val notes: NoteDao,
) {
    /** Open tasks (soonest first) and upcoming events — suggestions when nothing is typed yet. */
    suspend fun suggestions(limit: Int = 12): List<SearchResult> {
        val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        val t = tasks.allTasks().filter { it.completedAt == null }.sortedWith(compareBy(nullsLast()) { it.dueDate })
            .map { SearchResult(SearchResult.Kind.Task, it.id, it.title, it.dueDate?.toDate()?.format(fmt)) }
        val e = events.all().map { it.toModel() }.map { SearchResult(SearchResult.Kind.Event, it.id, it.title, (it.startDate ?: it.start?.toLocalDate())?.format(fmt)) }
        return (t + e).take(limit)
    }

    suspend fun search(query: String): List<SearchResult> {
        val q = query.trim().replace("%", "").replace("_", "")
        if (q.length < 2) return emptyList()
        val fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        val t = tasks.searchTasks(q).map { SearchResult(SearchResult.Kind.Task, it.id, it.title, it.dueDate?.toDate()?.format(fmt)) }
        val e = events.search(q).map { ev ->
            val m = ev.toModel()
            SearchResult(SearchResult.Kind.Event, ev.id, ev.title, (m.startDate ?: m.start?.toLocalDate())?.format(fmt))
        }
        val n = notes.search(q).mapNotNull { note ->
            val blocks = parseNoteBody(note.body).blocks
            val matchesVisibleText = note.title.contains(q, ignoreCase = true) || blocks.any { it.text.contains(q, ignoreCase = true) }
            if (!matchesVisibleText) return@mapNotNull null
            val preview = blocks.firstOrNull { it.text.isNotBlank() }?.text
            SearchResult(SearchResult.Kind.Note, note.id, note.title.ifBlank { preview ?: "Untitled" }, preview?.take(80))
        }
        return (t + e + n).sortedByDescending { it.title.startsWith(q, ignoreCase = true) }
    }
}
