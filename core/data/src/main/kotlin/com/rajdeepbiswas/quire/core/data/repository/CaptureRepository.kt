package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.domain.QuickCaptureParser
import com.rajdeepbiswas.quire.core.model.NoteBlock
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject

/** Turns one line of natural language into a task, event or note (docs/02-flows.md §3.2). */
class CaptureRepository @Inject constructor(
    private val tasks: TaskRepository,
    private val events: EventRepository,
    private val notes: NoteRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    enum class Kind { Task, Event, Note }

    data class Created(val kind: Kind, val id: String)

    fun today(): LocalDate = LocalDate.now(clock.zone())

    fun parse(text: String): QuickCaptureParser.Result = QuickCaptureParser.parse(text, today())

    suspend fun save(parsed: QuickCaptureParser.Result, kind: Kind, rawText: String): Created? {
        val title = parsed.title.ifBlank { rawText.trim() }
        if (title.isBlank()) return null
        val defaults = settings.current()
        return when (kind) {
            Kind.Note -> Created(Kind.Note, notes.create(title = title, blocks = emptyList<NoteBlock>()))
            Kind.Event -> {
                val zone = clock.zone()
                val date = parsed.date ?: today()
                val draft = if (parsed.time == null) {
                    EventDraft(title = title, allDay = true, startDate = date, endDateExclusive = date.plusDays(1), recurrence = parsed.rrule?.toString())
                } else {
                    val start = LocalDateTime.of(date, parsed.time).atZone(zone)
                    val end = parsed.endTime?.let { LocalDateTime.of(date, it).atZone(zone) }?.takeIf { it.isAfter(start) } ?: start.plusHours(1)
                    EventDraft(title = title, start = start, end = end, recurrence = parsed.rrule?.toString())
                }
                val offsets = parsed.reminderOffsetsMin.ifEmpty { defaults.defaultReminderOffsets }
                Created(Kind.Event, events.create(draft.copy(reminderOffsetsMin = offsets)))
            }
            Kind.Task -> {
                val listId = parsed.list?.let { tasks.createList(it) }
                val offsets = parsed.reminderOffsetsMin.ifEmpty { if (parsed.time != null) defaults.defaultReminderOffsets else emptyList() }
                val date = parsed.date ?: if (parsed.rrule != null) today() else null
                Created(
                    Kind.Task,
                    tasks.create(
                        TaskDraft(
                            title = title, priority = parsed.priority, dueDate = date, dueTime = parsed.time,
                            recurrence = parsed.rrule?.toString(), listId = listId, reminderOffsetsMin = offsets,
                        ),
                    ),
                )
            }
        }
    }

    /** Parse + save with the parser's own kind. */
    suspend fun quick(text: String): Created? {
        val p = parse(text)
        return save(p, if (p.kind == QuickCaptureParser.Kind.Event) Kind.Event else Kind.Task, text)
    }
}
