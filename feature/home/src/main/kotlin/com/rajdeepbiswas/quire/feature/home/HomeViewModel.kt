package com.rajdeepbiswas.quire.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.data.repository.AiRepository
import com.rajdeepbiswas.quire.core.data.repository.EventRepository
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.data.repository.SettingsRepository
import com.rajdeepbiswas.quire.core.data.repository.SyncRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.domain.DailyBrief
import com.rajdeepbiswas.quire.core.domain.GroupedTasks
import com.rajdeepbiswas.quire.core.domain.TaskGrouping
import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.model.SyncState
import com.rajdeepbiswas.quire.core.model.Task
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val now: ZonedDateTime = Instant.EPOCH.atZone(ZoneId.of("UTC")),
    val grouped: GroupedTasks? = null,
    val todayEvents: List<EventOccurrence> = emptyList(),
    val upcomingEvents: List<EventOccurrence> = emptyList(),
    val markers: Set<LocalDate> = emptySet(),
    val doneToday: Int = 0,
    val brief: String? = null,
    val aiBrief: String? = null,
    val offline: Boolean = false,
) {
    val today: LocalDate get() = now.toLocalDate()
    val next: EventOccurrence? get() = DailyBrief.next(now, todayEvents)
    val isEmpty: Boolean get() = grouped != null && grouped.overdue.isEmpty() && grouped.today.isEmpty() && grouped.upcoming.isEmpty() && todayEvents.isEmpty() && upcomingEvents.isEmpty()
    val totalToday: Int get() = (grouped?.today?.size ?: 0) + doneToday
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val tasks: TaskRepository,
    events: EventRepository,
    private val prefs: PreferencesRepository,
    private val settings: SettingsRepository,
    sync: SyncRepository,
    private val ai: AiRepository,
    private val clock: Clock,
) : ViewModel() {
    /** Ticks every minute so "in N min" and regrouping at midnight stay fresh. */
    private val ticker = flow { while (true) { emit(Instant.ofEpochMilli(clock.nowMillis()).atZone(clock.zone())); delay(60_000) } }
    private val aiText = MutableStateFlow<String?>(null)
    private val settingsFlow get() = settings.settings

    private val day = ticker.map { it.toLocalDate() }.distinctUntilChanged()
    private val occurrences = day.flatMapLatest { d -> events.observeOccurrences(d, d.plusDays(7)) }

    val state: StateFlow<HomeUiState> = combine(
        ticker, tasks.observeTasks(), occurrences,
        combine(prefs.preferences, settings.settings, sync.status, aiText) { p, s, st, a -> listOf(p, s, st, a) },
    ) { now, all, occ, extras ->
        val p = extras[0] as com.rajdeepbiswas.quire.core.model.UserPreferences
        val s = extras[1] as com.rajdeepbiswas.quire.core.model.SyncedSettings
        val st = extras[2] as com.rajdeepbiswas.quire.core.model.SyncStatus
        val grouped = TaskGrouping.group(all, now.toLocalDateTime())
        val today = now.toLocalDate()
        val todayEvents = occ.filter { it.date <= today && it.endDateExclusive > today }
        HomeUiState(
            loading = false,
            now = now,
            grouped = grouped,
            todayEvents = todayEvents,
            upcomingEvents = occ.filter { it.date > today },
            markers = (occ.map { it.date } + all.filter { !it.isDone }.mapNotNull { it.dueDate }).toSet(),
            doneToday = all.count { it.isDone && it.completedAt?.atZone(clock.zone())?.toLocalDate() == today && it.dueDate == today },
            brief = DailyBrief.compose(now, grouped, todayEvents).takeIf { p.briefDismissedDay != today.toEpochDay() },
            aiBrief = (extras[3] as String?)?.takeIf { s.aiBrief },
            offline = st.state == SyncState.Offline,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        HomeUiState(now = Instant.ofEpochMilli(clock.nowMillis()).atZone(clock.zone())),
    )

    init {
        // Optional AI wording of the brief (off by default; docs/04-ai.md). Falls back silently.
        viewModelScope.launch {
            combine(state.map { it.brief to it.loading }, settingsFlow.map { it.aiBrief }) { b, on -> Triple(b.first, b.second, on) }
                .distinctUntilChanged()
                .collect { (brief, loading, on) ->
                    if (!loading && brief != null && on) aiText.value = ai.rewordBrief(brief)
                }
        }
    }

    fun setDone(task: Task, done: Boolean) = viewModelScope.launch { tasks.setDone(task.id, done) }
    fun dismissBrief() = viewModelScope.launch { prefs.setBriefDismissed(state.value.today.toEpochDay()) }
}
