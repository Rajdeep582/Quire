package com.rajdeepbiswas.quire.feature.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.data.repository.AiRepository
import com.rajdeepbiswas.quire.core.data.repository.EventDraft
import com.rajdeepbiswas.quire.core.data.repository.EventRepository
import com.rajdeepbiswas.quire.core.data.repository.NoteRepository
import com.rajdeepbiswas.quire.core.data.repository.SearchRepository
import com.rajdeepbiswas.quire.core.data.repository.SettingsRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskDraft
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.domain.QuickCaptureParser
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.NoteBlock
import com.rajdeepbiswas.quire.core.model.SearchResult
import com.rajdeepbiswas.quire.core.model.TaskList
import com.rajdeepbiswas.quire.core.model.TaskPriority
import com.rajdeepbiswas.quire.core.navigation.CreateKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class CreateType(val label: String) { Task("Task"), Event("Event"), Note("Note") }

/** Fields the user set by hand; natural-language parsing never overwrites them. */
enum class Field { Date, Time, End, Repeat, Reminders, Priority, List }

data class CreateForm(
    val type: CreateType = CreateType.Task,
    val title: String = "",
    val details: String = "",
    // Schedule
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val endDate: LocalDate? = null,
    val endTime: LocalTime? = null,
    val allDay: Boolean = false,
    val repeat: String? = null,
    // Reminders
    val reminders: List<Int> = emptyList(),
    val delivery: DeliveryMode = DeliveryMode.Notification,
    // Task
    val priority: TaskPriority = TaskPriority.None,
    val listId: String? = null,
    val listName: String? = null,
    val subtasks: List<String> = emptyList(),
    // Event
    val location: String = "",
    val color: String? = null,
    // Note
    val pinned: Boolean = false,
    val checklist: Boolean = false,
    val links: List<SearchResult> = emptyList(),
    val touched: Set<Field> = emptySet(),
)

data class CreateUiState(
    val form: CreateForm = CreateForm(),
    val parsedTitle: String? = null,
    val detected: Boolean = false,
    val aiUsed: Boolean = false,
    val error: String? = null,
    val saving: Boolean = false,
    val saved: CreateType? = null,
    val savedId: String? = null,
    val linkResults: List<SearchResult> = emptyList(),
    val today: LocalDate = LocalDate.ofEpochDay(0L),
)

@HiltViewModel(assistedFactory = CreateViewModel.Factory::class)
class CreateViewModel @AssistedInject constructor(
    @Assisted private val key: CreateKey,
    private val tasks: TaskRepository,
    private val events: EventRepository,
    private val notes: NoteRepository,
    private val settings: SettingsRepository,
    private val search: SearchRepository,
    private val ai: AiRepository,
    private val clock: Clock,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(key: CreateKey): CreateViewModel
    }

    private val _state = MutableStateFlow(CreateUiState())
    val state: StateFlow<CreateUiState> = _state.asStateFlow()
    val lists: StateFlow<List<TaskList>> = tasks.observeLists().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val aiEnabled: StateFlow<Boolean> = settings.settings.map { it.aiCapture }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        viewModelScope.launch {
            val today = clock.today()
            val defaults = settings.current()
            val type = CreateType.entries.firstOrNull { it.name.equals(key.type, true) } ?: CreateType.Task
            val date = key.epochDay?.let(LocalDate::ofEpochDay)
            val start = key.startMinute?.let { LocalTime.of(it / 60, it % 60) }
            _state.value = CreateUiState(
                today = today,
                form = CreateForm(
                    type = type,
                    date = if (type == CreateType.Event && start == null && (date == null || date == today)) eventSlot(date).toLocalDate() else date,
                    time = start ?: if (type == CreateType.Event) eventSlot(date).toLocalTime() else null,
                    reminders = if (type == CreateType.Event || start != null) defaults.defaultReminderOffsets else emptyList(),
                    delivery = defaults.defaultDeliveryMode,
                ).withEnd(),
            )
            baseDate = _state.value.form.date
            baseTime = _state.value.form.time
            if (key.text.isNotBlank()) setTitle(key.text)
        }
    }

    /** Where the + was tapped (Home = today, a calendar day/slot). Typed dates override it; deleting them falls back to it. */
    private var baseDate: LocalDate? = null
    private var baseTime: LocalTime? = null

    /** Default event start: the next whole hour for today (rolling into tomorrow late at night), 9:00 AM on other days. */
    private fun eventSlot(day: LocalDate?): LocalDateTime {
        val now = clock.localNow()
        val next = now.plusHours(1).withMinute(0).withSecond(0).withNano(0)
        return if (day == null || day == now.toLocalDate()) next else day.atTime(9, 0)
    }

    private fun CreateForm.withEnd(): CreateForm {
        if (type != CreateType.Event) return this
        val d = date ?: return this
        val t = time ?: LocalTime.of(9, 0)
        val start = LocalDateTime.of(d, t)
        val end = if (endDate != null && endTime != null) LocalDateTime.of(endDate, endTime) else null
        return if (end == null || !end.isAfter(start)) start.plusHours(1).let { copy(endDate = it.toLocalDate(), endTime = it.toLocalTime()) } else this
    }

    fun setType(t: CreateType) = edit {
        var f = it.copy(type = t)
        if (t == CreateType.Event && f.time == null && !f.allDay) eventSlot(f.date).let { slot -> f = f.copy(date = if (f.date == null || f.date == _state.value.today) slot.toLocalDate() else f.date, time = slot.toLocalTime()) }
        if (t == CreateType.Event && f.date == null) f = f.copy(date = _state.value.today)
        if (t == CreateType.Event && f.reminders.isEmpty()) f = f.copy(reminders = listOf(10))
        f.withEnd()
    }

    /** Typing in the title fills schedule fields the user hasn't set yet ("tomorrow 5pm", "every monday", "remind 10 min before"). */
    fun setTitle(text: String) {
        val p = if (text.isBlank()) null else QuickCaptureParser.parse(text, _state.value.today)
        _state.update { s ->
            var f = s.form.copy(title = text)
            val hit = p != null && (p.date != null || p.time != null || p.rrule != null || p.reminderOffsetsMin.isNotEmpty() || p.priority != TaskPriority.None || p.list != null)
            if (p != null) {
                if (Field.Date !in f.touched) f = f.copy(date = p.date ?: baseDate)
                if (Field.Time !in f.touched) f = f.copy(time = p.time ?: baseTime)
                if (Field.End !in f.touched && p.endTime != null) f = f.copy(endTime = p.endTime, endDate = p.date ?: f.date)
                if (Field.Repeat !in f.touched && p.rrule != null) f = f.copy(repeat = p.rrule.toString(), date = f.date ?: s.today)
                if (Field.Reminders !in f.touched && p.reminderOffsetsMin.isNotEmpty()) f = f.copy(reminders = p.reminderOffsetsMin)
                if (Field.Priority !in f.touched && p.priority != TaskPriority.None) f = f.copy(priority = p.priority)
                if (Field.List !in f.touched && p.list != null) f = f.copy(listName = p.list, listId = null)
                if (f.type == CreateType.Task && p.kind == QuickCaptureParser.Kind.Event && p.endTime != null) f = f.copy(type = CreateType.Event)
            }
            s.copy(form = f.withEnd(), parsedTitle = p?.title?.takeIf { hit }, detected = hit, error = null)
        }
    }

    fun update(field: Field? = null, change: (CreateForm) -> CreateForm) = edit { f -> change(f).let { if (field != null) it.copy(touched = it.touched + field) else it } }

    private fun edit(change: (CreateForm) -> CreateForm) = _state.update { it.copy(form = change(it.form).withEnd(), error = null) }

    fun searchLinks(q: String) = viewModelScope.launch {
        val r = (if (q.trim().length < 2) search.suggestions() else search.search(q)).filter { it.kind == SearchResult.Kind.Task || it.kind == SearchResult.Kind.Event }
        _state.update { it.copy(linkResults = r.take(20)) }
    }

    /** Let AI read phrasing the built-in parser can't (only when enabled in Settings). */
    fun askAi() = viewModelScope.launch {
        val s = _state.value
        val r = ai.parseCapture(s.form.title, s.today) ?: run { _state.update { it.copy(error = "AI couldn't help with that — set the details below.") }; return@launch }
        _state.update {
            var f = it.form
            r.date?.let { d -> f = f.copy(date = d) }
            r.time?.let { t -> f = f.copy(time = t) }
            r.endTime?.let { t -> f = f.copy(endTime = t, endDate = f.date) }
            r.rrule?.let { rr -> f = f.copy(repeat = rr.toString()) }
            if (r.reminderOffsetsMin.isNotEmpty()) f = f.copy(reminders = r.reminderOffsetsMin)
            if (r.priority != TaskPriority.None) f = f.copy(priority = r.priority)
            r.list?.let { l -> f = f.copy(listName = l, listId = null) }
            if (r.kind == QuickCaptureParser.Kind.Event) f = f.copy(type = CreateType.Event)
            it.copy(form = f.withEnd(), parsedTitle = r.title, detected = true, aiUsed = true)
        }
    }

    fun save() {
        val s = _state.value
        val f = s.form
        val title = (if (s.detected && s.parsedTitle != null) s.parsedTitle else f.title).trim()
        if (title.isBlank()) {
            _state.update { it.copy(error = "Add a title") }
            return
        }
        if (s.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            val zone = clock.zone()
            val id = when (f.type) {
                CreateType.Task -> {
                    val listId = f.listId ?: f.listName?.let { tasks.createList(it) }
                    val date = f.date ?: if (f.time != null || f.repeat != null || f.reminders.isNotEmpty()) s.today else null
                    val id = tasks.create(
                        TaskDraft(
                            title = title, notes = f.details.ifBlank { null }, priority = f.priority, dueDate = date, dueTime = f.time,
                            recurrence = f.repeat, listId = listId, deliveryMode = if (f.reminders.isEmpty()) null else f.delivery,
                            reminderOffsetsMin = f.reminders,
                        ),
                    )
                    f.subtasks.filter { it.isNotBlank() }.forEach { tasks.addSubtask(id, it) }
                    id
                }
                CreateType.Event -> {
                    val date = f.date ?: s.today
                    val draft = if (f.allDay) {
                        EventDraft(title, f.details, f.location, true, startDate = date, endDateExclusive = (f.endDate ?: date).plusDays(1), recurrence = f.repeat, color = f.color)
                    } else {
                        val start = LocalDateTime.of(date, f.time ?: LocalTime.of(9, 0)).atZone(zone)
                        val end = LocalDateTime.of(f.endDate ?: date, f.endTime ?: (f.time ?: LocalTime.of(9, 0)).plusHours(1)).atZone(zone)
                        EventDraft(title, f.details, f.location, false, start = start, end = if (end.isAfter(start)) end else start.plusHours(1), recurrence = f.repeat, color = f.color)
                    }
                    events.create(draft.copy(deliveryMode = if (f.reminders.isEmpty()) null else f.delivery, reminderOffsetsMin = f.reminders))
                }
                CreateType.Note -> {
                    val lines = f.details.lines()
                    val blocks = lines.filterIndexed { i, l -> l.isNotBlank() || i < lines.lastIndex }.map {
                        NoteBlock(Ids.newId(), if (f.checklist && it.isNotBlank()) NoteBlock.Type.Checklist else NoteBlock.Type.Paragraph, it)
                    }.ifEmpty { listOf(NoteBlock(Ids.newId(), if (f.checklist) NoteBlock.Type.Checklist else NoteBlock.Type.Paragraph)) } +
                        f.links.map { NoteBlock(Ids.newId(), NoteBlock.Type.Mention, it.title, ref = (if (it.kind == SearchResult.Kind.Event) "event:" else "task:") + it.id) }
                    val id = notes.create(title = title, blocks = blocks)
                    if (f.pinned) notes.setPinned(id, true)
                    id
                }
            }
            _state.update { it.copy(saving = false, saved = f.type, savedId = id) }
        }
    }
}
