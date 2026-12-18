package com.rajdeepbiswas.quire.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.data.repository.EventRepository
import com.rajdeepbiswas.quire.core.data.repository.SettingsRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.model.Task
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

enum class CalendarView { Month, Week, Day }

data class CalendarUiState(
    val view: CalendarView = CalendarView.Month,
    val selected: LocalDate = LocalDate.ofEpochDay(0L),
    val today: LocalDate = LocalDate.ofEpochDay(0L),
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    val occurrences: List<EventOccurrence> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val loading: Boolean = true,
    val nowTime: java.time.LocalTime = java.time.LocalTime.MIDNIGHT,
) {
    val month: YearMonth get() = YearMonth.from(selected)
    val weekDays: List<LocalDate> get() = selected.with(TemporalAdjusters.previousOrSame(weekStart)).let { s -> (0L..6L).map { s.plusDays(it) } }
    val markers: Set<LocalDate> get() = (occurrences.flatMap { o -> generateSequence(o.date) { it.plusDays(1) }.takeWhile { it < o.endDateExclusive }.take(31).toList() } + tasks.mapNotNull { it.dueDate }).toSet()
    fun eventsOn(day: LocalDate) = occurrences.filter { it.date <= day && it.endDateExclusive > day }
    fun tasksOn(day: LocalDate) = tasks.filter { it.dueDate == day }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val events: EventRepository,
    private val tasks: TaskRepository,
    settings: SettingsRepository,
    private val clock: Clock,
) : ViewModel() {
    private val ui = MutableStateFlow(
        CalendarUiState(
            selected = clock.today(),
            today = clock.today(),
            nowTime = clock.localNow().toLocalTime(),
        ),
    )
    private var appliedInitialEpochDay: Long? = null

    /** Range loaded = the visible month grid (± a week) so month/week/day all render from one query. */
    private val range = ui.map { s -> s.month.atDay(1).minusDays(7) to s.month.atEndOfMonth().plusDays(7) }

    val state: StateFlow<CalendarUiState> = combine(
        ui,
        range.flatMapLatest { (from, to) -> events.observeOccurrences(from, to) },
        tasks.observeTasks(),
        settings.settings,
    ) { u, occ, all, s ->
        u.copy(
            occurrences = occ,
            tasks = all.filter { it.dueDate != null && !it.isDone },
            weekStart = s.weekStart,
            today = clock.today(),
            nowTime = clock.localNow().toLocalTime(),
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ui.value)

    fun applyInitialDayIfNeeded(epochDay: Long?) {
        if (epochDay == null || appliedInitialEpochDay == epochDay) return
        appliedInitialEpochDay = epochDay
        select(LocalDate.ofEpochDay(epochDay))
        setView(CalendarView.Day)
    }

    fun select(date: LocalDate) = ui.update { it.copy(selected = date) }
    fun setView(v: CalendarView) = ui.update { it.copy(view = v) }
    fun today() = ui.update { it.copy(selected = clock.today()) }

    fun shift(forward: Boolean) = ui.update {
        val n = if (forward) 1L else -1L
        it.copy(
            selected = when (it.view) {
                CalendarView.Month -> it.selected.plusMonths(n)
                CalendarView.Week -> it.selected.plusWeeks(n)
                CalendarView.Day -> it.selected.plusDays(n)
            },
        )
    }

    fun setTaskDone(id: String) = viewModelScope.launch { tasks.setDone(id, true) }
}
