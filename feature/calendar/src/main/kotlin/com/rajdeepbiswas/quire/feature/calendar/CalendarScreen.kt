package com.rajdeepbiswas.quire.feature.calendar

import com.rajdeepbiswas.quire.core.ui.AccountButton
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.EventCard
import com.rajdeepbiswas.quire.core.designsystem.component.MonthGrid
import com.rajdeepbiswas.quire.core.designsystem.component.MonthHeader
import com.rajdeepbiswas.quire.core.designsystem.component.QuickCaptureButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSegmentedControl
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.TaskMeta
import com.rajdeepbiswas.quire.core.designsystem.component.TaskRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.navigation.EventDetailKey
import com.rajdeepbiswas.quire.core.navigation.CreateKey
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.TaskDetailKey
import com.rajdeepbiswas.quire.core.ui.Format
import com.rajdeepbiswas.quire.core.ui.toUi
import java.time.format.DateTimeFormatter

internal fun EventOccurrence.timeLabel(): String = if (allDay) {
    if (endDateExclusive.minusDays(1) > date) "All day · until ${Format.day(endDateExclusive.minusDays(1), date)}" else "All day"
} else {
    "${start?.toLocalTime()?.let(Format::time)} – ${end?.toLocalTime()?.let(Format::time)}"
}

@Composable
fun CalendarRoute(epochDay: Long?, viewModel: CalendarViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    LaunchedEffect(epochDay) {
        if (epochDay != null) {
            viewModel.select(java.time.LocalDate.ofEpochDay(epochDay))
            viewModel.setView(CalendarView.Day)
        }
    }
    val openEvent: (EventOccurrence) -> Unit = { navigator.navigate(EventDetailKey(it.eventId, it.originalStart.takeIf { _ -> it.recurring })) }
    Box(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
        Column(Modifier.fillMaxSize()) {
            QuireTopBar(
                stringResource(R.string.calendar_title),
                subtitle = when (state.view) {
                    CalendarView.Day -> Format.fullDate(state.selected)
                    CalendarView.Week -> state.weekDays.first().format(DateTimeFormatter.ofPattern("d MMM")) + " – " + state.weekDays.last().format(DateTimeFormatter.ofPattern("d MMM yyyy"))
                    CalendarView.Month -> null
                },
                large = true,
                actions = {
                    if (state.selected != state.today) QuireButton("Today", viewModel::today, variant = ButtonVariant.Ghost)
                    if (state.view != CalendarView.Month) {
                        QuireIconButton(QuireIcons.ChevronLeft, "Previous", { viewModel.shift(false) })
                        QuireIconButton(QuireIcons.ChevronRight, "Next", { viewModel.shift(true) })
                    }
                    AccountButton()
                },
            )
            QuireSegmentedControl(
                CalendarView.entries.map { it.name }, state.view.ordinal, { viewModel.setView(CalendarView.entries[it]) },
                Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp),
            )
            val swipe = Modifier.pointerInput(state.view) {
                var total = 0f
                detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = { if (kotlin.math.abs(total) > 120) viewModel.shift(total < 0) }) { _, d -> total += d }
            }
            when (state.view) {
                CalendarView.Month -> LazyColumn(Modifier.fillMaxSize().then(swipe)) {
                    item {
                        MonthHeader(state.month, { viewModel.shift(false) }, { viewModel.shift(true) }, Modifier.padding(horizontal = 12.dp))
                        MonthGrid(state.month, state.today, state.selected, viewModel::select, Modifier.padding(horizontal = 12.dp), weekStart = state.weekStart, markers = state.markers)
                        SectionHeader(Format.day(state.selected, state.today) + " · " + state.selected.format(DateTimeFormatter.ofPattern("d MMMM")))
                    }
                    dayAgenda(state, openEvent, { navigator.navigate(TaskDetailKey(it)) }, viewModel::setTaskDone)
                    item { Spacer(Modifier.height(96.dp)) }
                }
                CalendarView.Week -> TimeGrid(
                    state.weekDays, state.today, state, openEvent, { navigator.navigate(TaskDetailKey(it.id)) },
                    { d, m -> navigator.navigate(CreateKey("event", epochDay = d.toEpochDay(), startMinute = m)) },
                    { viewModel.select(it); viewModel.setView(CalendarView.Day) }, Modifier.fillMaxSize().then(swipe),
                )
                CalendarView.Day -> TimeGrid(
                    listOf(state.selected), state.today, state, openEvent, { navigator.navigate(TaskDetailKey(it.id)) },
                    { d, m -> navigator.navigate(CreateKey("event", epochDay = d.toEpochDay(), startMinute = m)) },
                    {}, Modifier.fillMaxSize().then(swipe),
                )
            }
        }
        QuickCaptureButton(
            { navigator.navigate(CreateKey("event", epochDay = state.selected.toEpochDay())) },
            Modifier.align(Alignment.BottomEnd).padding(20.dp),
            description = "New event, task or note",
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.dayAgenda(
    state: CalendarUiState,
    onEvent: (EventOccurrence) -> Unit,
    onTask: (String) -> Unit,
    onDone: (String) -> Unit,
) {
    val events = state.eventsOn(state.selected)
    val tasks = state.tasksOn(state.selected).sortedWith(compareBy(nullsFirst()) { it.dueTime })
    if (events.isEmpty() && tasks.isEmpty()) {
        item { Text("No plans", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp)) }
        return
    }
    items(events, key = { "e${it.eventId}${it.originalStart}" }) { o ->
        EventCard(
            o.title, o.timeLabel(), { onEvent(o) },
            Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp),
            location = o.location, railColor = eventColor(o.color), repeats = o.recurring,
        )
    }
    items(tasks, key = { "t${it.id}" }) { t ->
        TaskRow(t.title, t.isDone, { if (it) onDone(t.id) }, { onTask(t.id) }, priority = t.priority.toUi(), meta = TaskMeta(timeLabel = t.dueTime?.let(Format::time) ?: "Any time", repeats = t.recurrence != null))
    }
}

