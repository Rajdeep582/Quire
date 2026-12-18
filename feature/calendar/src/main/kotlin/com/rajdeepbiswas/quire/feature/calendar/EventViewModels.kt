package com.rajdeepbiswas.quire.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.data.repository.EventDraft
import com.rajdeepbiswas.quire.core.data.repository.EventRepository
import com.rajdeepbiswas.quire.core.data.repository.NoteRepository
import com.rajdeepbiswas.quire.core.data.repository.SettingsRepository
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.EditScope
import com.rajdeepbiswas.quire.core.model.Event
import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.model.EventOverride
import com.rajdeepbiswas.quire.core.model.Note
import com.rajdeepbiswas.quire.core.model.Reminder
import com.rajdeepbiswas.quire.core.navigation.EventEditorKey
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class EventDetailUiState(
    val loading: Boolean = true,
    val event: Event? = null,
    val occurrence: EventOccurrence? = null,
    val reminders: List<Reminder> = emptyList(),
    val backlinks: List<Note> = emptyList(),
    val viewerZone: ZoneId = ZoneId.of("UTC"),
)

@HiltViewModel(assistedFactory = EventDetailViewModel.Factory::class)
class EventDetailViewModel @AssistedInject constructor(
    @Assisted private val id: String,
    @Assisted private val occurrenceKey: Long?,
    private val events: EventRepository,
    notes: NoteRepository,
    private val clock: Clock,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(id: String, occurrence: Long?): EventDetailViewModel
    }

    val state: StateFlow<EventDetailUiState> = combine(
        events.observeEvent(id),
        events.observeOverrides(id),
        events.observeReminders(id),
        notes.observeBacklinks(id),
        notes.observeAll(),
    ) { e, overrides, rems, links, all ->
        val occ = e?.let { findOccurrence(it, overrides) }
        EventDetailUiState(false, e, occ, rems, all.filter { it.id in links }, viewerZone = clock.zone())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EventDetailUiState())

    private suspend fun findOccurrence(e: Event, overrides: List<EventOverride>): EventOccurrence? {
        val zone = clock.zone()
        val day = when {
            occurrenceKey == null -> e.startDate ?: e.start?.withZoneSameInstant(zone)?.toLocalDate()
            e.allDay -> LocalDate.ofEpochDay(occurrenceKey)
            else -> Instant.ofEpochMilli(occurrenceKey).atZone(zone).toLocalDate()
        } ?: return null
        val ov = occurrenceKey?.let { k -> overrides.firstOrNull { it.originalStart == k } }
        val ovStartDay = ov?.startDate ?: ov?.start?.withZoneSameInstant(zone)?.toLocalDate()
        val ovEndDay = ov?.endDate ?: ov?.end?.withZoneSameInstant(zone)?.toLocalDate()
        val bounds = listOfNotNull(day, ovStartDay, ovEndDay)
        val list = events.occurrences(bounds.min().minusDays(1), bounds.max().plusDays(1)).filter { it.eventId == id }
        return list.firstOrNull { occurrenceKey == null || it.originalStart == occurrenceKey } ?: list.firstOrNull()
    }

    val occurrence: Long? get() = occurrenceKey

    fun delete(scope: EditScope) { appScope.launch { events.delete(id, scope, occurrenceKey) } }
}

data class EventForm(
    val title: String = "",
    val allDay: Boolean = false,
    val startDate: LocalDate = LocalDate.ofEpochDay(0L),
    val startTime: LocalTime = LocalTime.of(9, 0),
    val endDate: LocalDate = LocalDate.ofEpochDay(0L),
    val endTime: LocalTime = LocalTime.of(10, 0),
    val zone: ZoneId = ZoneId.of("UTC"),
    val recurrence: String? = null,
    val reminders: List<Int> = emptyList(),
    val mode: DeliveryMode? = null,
    val location: String = "",
    val color: String? = null,
    val description: String = "",
)

data class EventEditorUiState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val recurringOccurrence: Boolean = false,
    val form: EventForm = EventForm(),
    val error: String? = null,
    val saved: Boolean = false,
    val today: LocalDate = LocalDate.ofEpochDay(0L),
    val viewerZone: ZoneId = ZoneId.of("UTC"),
)

@HiltViewModel(assistedFactory = EventEditorViewModel.Factory::class)
class EventEditorViewModel @AssistedInject constructor(
    @Assisted private val key: EventEditorKey,
    private val events: EventRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(key: EventEditorKey): EventEditorViewModel
    }

    private val _state = MutableStateFlow(EventEditorUiState())
    val state: StateFlow<EventEditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val zone = clock.zone()
            val today = clock.today()
            val existing = key.id?.let { events.get(it) }
            if (existing == null) {
                val day = key.epochDay?.let(LocalDate::ofEpochDay) ?: today
                val start = key.startMinute?.let { LocalTime.of(it / 60, it % 60) }
                    ?: clock.localNow().toLocalTime().plusHours(1).withMinute(0).withSecond(0).withNano(0)
                val end = start.plusHours(1)
                val defaults = settings.current()
                _state.value = EventEditorUiState(
                    loading = false,
                    form = EventForm(
                        startDate = day, startTime = start, endDate = if (end < start) day.plusDays(1) else day, endTime = end, zone = zone,
                        reminders = defaults.defaultReminderOffsets, mode = defaults.defaultDeliveryMode,
                    ),
                    today = today,
                    viewerZone = zone,
                )
                return@launch
            }
            val reminders = events.observeReminders(existing.id).first().mapNotNull { it.offsetMin }
            val occ = key.occurrence
            val ov = if (occ != null && existing.recurrence != null) events.getOverride(existing.id, occ) else null
            val effAllDay = ov?.allDay ?: existing.allDay
            var s = (ov?.start ?: existing.start)?.withZoneSameInstant(zone)
            var e = (ov?.end ?: existing.end)?.withZoneSameInstant(zone)
            var sd = ov?.startDate ?: existing.startDate
            var ed = ov?.endDate ?: existing.endDate
            if (occ != null && existing.recurrence != null) {
                // Edit the chosen occurrence's times; series-level shift is computed by the repository.
                if (ov == null) {
                    if (existing.allDay) {
                        val span = (ed?.toEpochDay() ?: (sd!!.toEpochDay() + 1)) - sd!!.toEpochDay()
                        sd = LocalDate.ofEpochDay(occ); ed = sd.plusDays(span)
                    } else if (s != null) {
                        val len = java.time.Duration.between(s, e ?: s.plusHours(1))
                        s = Instant.ofEpochMilli(occ).atZone(zone); e = s.plus(len)
                    }
                } else if (effAllDay) {
                    if (sd == null) sd = if (existing.allDay) LocalDate.ofEpochDay(occ) else Instant.ofEpochMilli(occ).atZone(zone).toLocalDate()
                    if (ed == null) ed = sd.plusDays(1)
                } else {
                    val len = if (existing.start != null && existing.end != null) java.time.Duration.between(existing.start, existing.end) else java.time.Duration.ofHours(1)
                    if (s == null) s = if (existing.allDay) LocalDate.ofEpochDay(occ).atTime(9, 0).atZone(zone) else Instant.ofEpochMilli(occ).atZone(zone)
                    if (e == null) e = s.plus(len)
                }
            }
            _state.value = EventEditorUiState(
                loading = false, isNew = false, recurringOccurrence = occ != null && existing.recurrence != null,
                form = EventForm(
                    title = ov?.title ?: existing.title, allDay = effAllDay,
                    startDate = sd ?: s!!.toLocalDate(), startTime = s?.toLocalTime() ?: LocalTime.of(9, 0),
                    endDate = if (effAllDay) (ed ?: sd!!.plusDays(1)).minusDays(1) else e?.toLocalDate() ?: s!!.toLocalDate(),
                    endTime = e?.toLocalTime() ?: LocalTime.of(10, 0), zone = s?.zone ?: existing.zone, recurrence = existing.recurrence,
                    reminders = reminders, mode = existing.deliveryMode, location = (ov?.location ?: existing.location).orEmpty(),
                    color = existing.color, description = (ov?.description ?: existing.description).orEmpty(),
                ),
                today = today,
                viewerZone = zone,
            )
        }
    }

    fun update(change: (EventForm) -> EventForm) = _state.update { s ->
        var f = change(s.form)
        // Keep end after start (end auto +1 h when start moves past it).
        val start = LocalDateTime.of(f.startDate, f.startTime)
        val end = LocalDateTime.of(f.endDate, f.endTime)
        if (f.allDay && f.endDate < f.startDate) f = f.copy(endDate = f.startDate)
        if (!f.allDay && !end.isAfter(start)) start.plusHours(1).let { f = f.copy(endDate = it.toLocalDate(), endTime = it.toLocalTime()) }
        s.copy(form = f, error = null)
    }

    fun save(scope: EditScope = EditScope.All) {
        val f = _state.value.form
        if (f.title.isBlank()) {
            _state.update { it.copy(error = "Add a title") }
            return
        }
        val draft = if (f.allDay) {
            EventDraft(f.title, f.description, f.location, true, startDate = f.startDate, endDateExclusive = f.endDate.plusDays(1), recurrence = f.recurrence, color = f.color, deliveryMode = f.mode, reminderOffsetsMin = f.reminders)
        } else {
            EventDraft(
                f.title, f.description, f.location, false, start = LocalDateTime.of(f.startDate, f.startTime).atZone(f.zone),
                end = LocalDateTime.of(f.endDate, f.endTime).atZone(f.zone), recurrence = f.recurrence, color = f.color, deliveryMode = f.mode, reminderOffsetsMin = f.reminders,
            )
        }
        viewModelScope.launch {
            val id = key.id
            if (id == null) events.create(draft) else events.update(id, draft, scope, key.occurrence)
            _state.update { it.copy(saved = true) }
        }
    }
}
