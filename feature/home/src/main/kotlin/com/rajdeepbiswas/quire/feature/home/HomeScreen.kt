package com.rajdeepbiswas.quire.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.EventCard
import com.rajdeepbiswas.quire.core.designsystem.component.QuickCaptureButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireCard
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SkeletonTaskRow
import com.rajdeepbiswas.quire.core.designsystem.component.TaskMeta
import com.rajdeepbiswas.quire.core.designsystem.component.TaskRow
import com.rajdeepbiswas.quire.core.designsystem.component.TimelineItem
import com.rajdeepbiswas.quire.core.designsystem.component.WeekStrip
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.model.Task
import com.rajdeepbiswas.quire.core.navigation.AlarmsKey
import com.rajdeepbiswas.quire.core.navigation.CalendarKey
import com.rajdeepbiswas.quire.core.navigation.EventDetailKey
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.Navigator
import com.rajdeepbiswas.quire.core.navigation.SearchKey
import com.rajdeepbiswas.quire.core.navigation.SettingsKey
import com.rajdeepbiswas.quire.core.navigation.TaskDetailKey
import com.rajdeepbiswas.quire.core.navigation.TasksKey
import com.rajdeepbiswas.quire.core.navigation.TopLevel
import com.rajdeepbiswas.quire.core.ui.Format
import com.rajdeepbiswas.quire.core.ui.toUi
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun EventOccurrence.range(): String =
    if (allDay) "All day" else "${start?.toLocalTime()?.let(Format::time)} – ${end?.toLocalTime()?.let(Format::time)}"

@Composable
fun HomeRoute(viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val greeting = when (state.now.hour) {
        in 5..11 -> stringResource(R.string.home_greeting_morning)
        in 12..16 -> stringResource(R.string.home_greeting_afternoon)
        else -> stringResource(R.string.home_greeting_evening)
    }
    Box(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                QuireTopBar(
                    title = state.now.format(DateTimeFormatter.ofPattern("EEE, d MMM")),
                    subtitle = greeting + if (state.offline) " · Offline — changes saved on this phone" else "",
                    large = true,
                    actions = {
                        QuireIconButton(QuireIcons.Search, "Search", { navigator.navigate(SearchKey) })
                        QuireIconButton(QuireIcons.Alarm, "Alarms", { navigator.navigate(AlarmsKey) })
                        QuireIconButton(QuireIcons.Account, stringResource(R.string.home_account), { navigator.navigate(SettingsKey) })
                    },
                )
                val start = state.today.minusDays(3)
                WeekStrip(
                    days = (0L..6L).map { start.plusDays(it) }, today = state.today, selected = state.today,
                    onSelect = { navigator.switchTo(TopLevel.Calendar, CalendarKey(it.toEpochDay())) },
                    markers = state.markers, modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
            if (state.loading) {
                item { repeat(3) { SkeletonTaskRow() } }
                return@LazyColumn
            }
            item { SummaryRow(state, navigator) }
            (state.aiBrief ?: state.brief)?.let { text ->
                item {
                    QuireCard(Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(if (state.aiBrief != null) "DAILY BRIEF · AI" else "DAILY BRIEF", style = QuireTheme.typography.overline, color = QuireTheme.colors.textTertiary)
                                Text(text, style = QuireTheme.typography.reading, color = QuireTheme.colors.textPrimary)
                            }
                            QuireIconButton(QuireIcons.Close, "Dismiss for today", viewModel::dismissBrief)
                        }
                    }
                }
            }
            if (state.isEmpty) {
                item {
                    EmptyState(
                        QuireIcons.Sun, stringResource(R.string.home_empty_title), stringResource(R.string.home_empty_body),
                        actionLabel = stringResource(R.string.home_empty_action), onAction = { navigator.capture() },
                    )
                }
            } else {
                agenda(state, navigator, viewModel)
            }
            allTasksLink(navigator, state.grouped?.let { it.overdue.size + it.today.size + it.upcoming.size + it.later.size + it.unscheduled.size } ?: 0)
            val unscheduled = state.grouped?.unscheduled?.size ?: 0
            if (unscheduled > 0) {
                item {
                    QuireCard(
                        Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 12.dp),
                        onClick = { navigator.switchTo(TopLevel.Tasks, TasksKey("unscheduled")) },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuireIconImage(QuireIcons.Inbox, null, tint = QuireTheme.colors.textSecondary)
                            Text("Needs a date · $unscheduled", style = QuireTheme.typography.titleSmall, color = QuireTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                            QuireIconImage(QuireIcons.ChevronRight, null, tint = QuireTheme.colors.textTertiary)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
        QuickCaptureButton({ navigator.capture() }, Modifier.align(Alignment.BottomEnd).padding(20.dp), description = "Create task, event or note")
    }
}

@Composable
private fun SummaryRow(state: HomeUiState, navigator: Navigator) {
    Row(Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        QuireCard(Modifier.weight(1f), onClick = { navigator.switchTo(TopLevel.Tasks, TasksKey("today")) }) {
            Text("TODAY", style = QuireTheme.typography.overline, color = QuireTheme.colors.textTertiary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 6.dp)) {
                val total = state.totalToday
                CircularProgressIndicator(
                    progress = { if (total == 0) 0f else state.doneToday / total.toFloat() }, modifier = Modifier.size(28.dp),
                    color = QuireTheme.colors.accent, trackColor = QuireTheme.colors.surface3, strokeWidth = 3.dp,
                )
                Text(if (total == 0) "No tasks" else "${state.doneToday} of $total done", style = QuireTheme.typography.titleSmall, color = QuireTheme.colors.textPrimary)
            }
        }
        val next = state.next
        QuireCard(Modifier.weight(1f), onClick = next?.let { n -> { navigator.navigate(EventDetailKey(n.eventId, n.originalStart.takeIf { n.recurring })) } }) {
            Text("NEXT", style = QuireTheme.typography.overline, color = QuireTheme.colors.textTertiary)
            val text = when {
                next == null -> "Free for the rest of the day"
                else -> {
                    val mins = Duration.between(state.now, next.start).toMinutes()
                    if (mins < 60) "${next.title} in $mins min" else "${next.title} at ${next.start!!.toLocalTime().let(Format::time)}"
                }
            }
            Text(text, style = QuireTheme.typography.titleSmall, color = QuireTheme.colors.textPrimary, maxLines = 2, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

private fun LazyListScope.agenda(state: HomeUiState, navigator: Navigator, vm: HomeViewModel) {
    val g = state.grouped ?: return
    val openTask: (Task) -> Unit = { navigator.navigate(TaskDetailKey(it.id)) }
    val openEvent: (EventOccurrence) -> Unit = { navigator.navigate(EventDetailKey(it.eventId, it.originalStart.takeIf { _ -> it.recurring })) }
    if (g.overdue.isNotEmpty()) {
        item(key = "overdue-h") {
            var open by rememberSaveable { mutableStateOf(true) }
            Column {
                SectionHeader("Overdue", count = g.overdue.size, tone = QuireTheme.colors.overdue, expanded = open, onToggle = { open = !open })
                if (open) g.overdue.forEach { t -> HomeTask(t, state.today, true, openTask) { vm.setDone(t, it) } }
            }
        }
    }
    item(key = "today-h") { SectionHeader("Today", count = (g.today.size + state.todayEvents.size).takeIf { it > 0 }) }
    val anytime = g.today.filter { it.dueTime == null }
    val allDayEvents = state.todayEvents.filter { it.allDay }
    if (anytime.isNotEmpty() || allDayEvents.isNotEmpty()) {
        item(key = "anytime") {
            TimelineItem("Anytime") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allDayEvents.forEach { e -> EventCard(e.title, e.range(), { openEvent(e) }, location = e.location, repeats = e.recurring) }
                    anytime.forEach { t -> HomeTask(t, state.today, false, openTask) { vm.setDone(t, it) } }
                }
            }
        }
    }
    val timed = (g.today.filter { it.dueTime != null }.map { it.dueTime!!.toSecondOfDay() to (it as Any) } +
        state.todayEvents.filter { !it.allDay }.map { (if (it.date < state.today) 0 else it.start!!.toLocalTime().toSecondOfDay()) to (it as Any) })
        .sortedBy { it.first }
    val nowSec = state.now.toLocalTime().toSecondOfDay()
    items(timed, key = { (_, x) -> if (x is Task) "tt${x.id}" else (x as EventOccurrence).let { "te${it.eventId}${it.originalStart}" } }) { (sec, x) ->
        TimelineItem(Format.time(java.time.LocalTime.ofSecondOfDay(sec.toLong())), isNow = sec <= nowSec && (x as? EventOccurrence)?.end?.toLocalTime()?.toSecondOfDay()?.let { it > nowSec } == true) {
            when (x) {
                is Task -> HomeTask(x, state.today, false, openTask) { vm.setDone(x, it) }
                is EventOccurrence -> EventCard(x.title, x.range(), { openEvent(x) }, location = x.location, repeats = x.recurring, emphasized = x == state.next)
            }
        }
    }
    if (g.today.isEmpty() && state.todayEvents.isEmpty()) {
        item { Text("Nothing else today.", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp)) }
    }
    // Coming up: only what's due soon (tomorrow and the day after); everything else lives in Tasks / Calendar.
    val horizon = state.today.plusDays(2)
    val byDay = (g.upcoming.filter { it.dueDate!! <= horizon }.map { it.dueDate!! to (it as Any) } +
        state.upcomingEvents.filter { it.date <= horizon }.map { it.date to (it as Any) }).groupBy({ it.first }, { it.second }).toSortedMap()
    if (byDay.isNotEmpty()) {
        item(key = "up-h") { SectionHeader("Coming up") }
        byDay.forEach { (day, list) ->
            item(key = "up-$day") {
                Column(Modifier.padding(bottom = 6.dp)) {
                    Text(Format.day(day, state.today), style = QuireTheme.typography.labelLarge, color = QuireTheme.colors.textSecondary, modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp))
                    list.take(3).forEach { x ->
                        when (x) {
                            is Task -> HomeTask(x, state.today, false, openTask) { vm.setDone(x, it) }
                            is EventOccurrence -> EventCard(x.title, x.range(), { openEvent(x) }, Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 3.dp), location = x.location, repeats = x.recurring)
                        }
                    }
                    if (list.size > 3) {
                        Text(
                            "+${list.size - 3} more", style = QuireTheme.typography.labelMedium, color = QuireTheme.colors.accent,
                            modifier = Modifier.clickable { navigator.switchTo(TopLevel.Calendar, CalendarKey(day.toEpochDay())) }
                                .padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.allTasksLink(navigator: Navigator, count: Int) {
    item(key = "all-tasks") {
        Row(
            Modifier.fillMaxWidth().clickable { navigator.switchTo(TopLevel.Tasks) }.padding(horizontal = QuireTheme.spacing.screen, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("All tasks" + if (count > 0) " · $count open" else "", style = QuireTheme.typography.labelLarge, color = QuireTheme.colors.accent, modifier = Modifier.weight(1f))
            QuireIconImage(QuireIcons.ChevronRight, null, tint = QuireTheme.colors.accent)
        }
    }
}

@Composable
private fun HomeTask(t: Task, today: LocalDate, overdue: Boolean, onOpen: (Task) -> Unit, onDone: (Boolean) -> Unit) {
    TaskRow(
        t.title, t.isDone, onDone, { onOpen(t) }, priority = t.priority.toUi(), overdue = overdue,
        meta = TaskMeta(
            timeLabel = if (overdue) Format.due(t.dueDate, t.dueTime, today) else t.dueTime?.let(Format::time),
            listName = t.listName, repeats = t.recurrence != null, hasReminder = t.hasReminder,
            subtasks = if (t.subtaskTotal > 0) "${t.subtaskDone}/${t.subtaskTotal}" else null,
        ),
    )
}
