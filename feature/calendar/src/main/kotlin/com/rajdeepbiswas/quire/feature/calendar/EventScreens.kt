@file:OptIn(ExperimentalLayoutApi::class)

package com.rajdeepbiswas.quire.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDialog
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDivider
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSwitch
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.EditScope
import com.rajdeepbiswas.quire.core.navigation.EventEditorKey
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.NoteEditorKey
import com.rajdeepbiswas.quire.core.ui.DatePickerSheet
import com.rajdeepbiswas.quire.core.ui.Format
import com.rajdeepbiswas.quire.core.ui.ReminderSheet
import com.rajdeepbiswas.quire.core.ui.RepeatSheet
import com.rajdeepbiswas.quire.core.ui.TimePickerSheet
import com.rajdeepbiswas.quire.core.ui.repeatLabel
import java.time.ZoneId

/** This / This and following / All (docs/03-screens.md §5). */
@Composable
internal fun EditScopeSheet(title: String, onPick: (EditScope) -> Unit, onDismiss: () -> Unit) {
    QuireBottomSheet(onDismiss) {
        Text(title, style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        SettingRow("This event", onClick = { onPick(EditScope.This) })
        SettingRow("This and following events", onClick = { onPick(EditScope.ThisAndFollowing) })
        SettingRow("All events", onClick = { onPick(EditScope.All) })
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun EventDetailRoute(viewModel: EventDetailViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    var askDelete by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val event = state.event
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
        QuireTopBar(
            "",
            navigation = { QuireIconButton(QuireIcons.Back, "Back", navigator::back) },
            actions = {
                if (event != null) {
                    QuireIconButton(QuireIcons.Edit, "Edit", { navigator.navigate(EventEditorKey(id = event.id, occurrence = viewModel.occurrence)) })
                    QuireIconButton(QuireIcons.Delete, "Delete", {
                        if (event.recurrence != null && viewModel.occurrence != null) askDelete = true else confirmDelete = true
                    })
                }
            },
        )
        when {
            state.loading -> Unit
            event == null -> EmptyState(QuireIcons.Calendar, "Event not found", "It may have been deleted on another device.", actionLabel = "Back", onAction = navigator::back)
            else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = QuireTheme.spacing.screen)) {
                val occ = state.occurrence
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(eventColor(event.color)))
                    Spacer(Modifier.size(10.dp))
                    Text(occ?.title ?: event.title, style = QuireTheme.typography.headlineLarge, color = QuireTheme.colors.textPrimary)
                }
                Spacer(Modifier.height(12.dp))
                val date = occ?.date ?: event.startDate ?: event.start?.toLocalDate()
                Text(date?.let(Format::fullDate).orEmpty(), style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary)
                Text(
                    (occ?.timeLabel() ?: "") + if (!event.allDay && event.zone != ZoneId.systemDefault()) " · ${event.zone.id}" else "",
                    style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textSecondary,
                )
                Spacer(Modifier.height(16.dp))
                QuireDivider()
                if (event.recurrence != null) SettingRow("Repeats", icon = QuireIcons.Repeat, subtitle = repeatLabel(event.recurrence))
                (occ?.location ?: event.location)?.takeIf { it.isNotBlank() }?.let { SettingRow("Location", icon = QuireIcons.Location, subtitle = it) }
                SettingRow(
                    "Reminders", icon = QuireIcons.Bell,
                    subtitle = state.reminders.mapNotNull { it.offsetMin }.sorted().joinToString { Format.offset(it) }.ifEmpty { "None" } +
                        if (event.deliveryMode?.name == "Alarm" && state.reminders.isNotEmpty()) " · Alarm" else "",
                )
                event.description?.let {
                    SectionHeader("Description")
                    Text(it, style = QuireTheme.typography.reading, color = QuireTheme.colors.textPrimary)
                }
                if (state.backlinks.isNotEmpty()) {
                    SectionHeader("Linked notes")
                    state.backlinks.forEach { n -> SettingRow(n.title.ifBlank { "Untitled" }, icon = QuireIcons.Notes, onClick = { navigator.navigate(NoteEditorKey(n.id)) }) }
                }
            }
        }
    }
    if (askDelete) {
        EditScopeSheet("Delete recurring event", { scope -> askDelete = false; viewModel.delete(scope); navigator.back() }, { askDelete = false })
    }
    if (confirmDelete) {
        QuireDialog(
            if (event?.recurrence != null) "Delete all occurrences?" else "Delete event?",
            "It will be removed from all your devices.", "Delete",
            onConfirm = { confirmDelete = false; viewModel.delete(EditScope.All); navigator.back() },
            onDismiss = { confirmDelete = false }, destructive = true,
        )
    }
}

private enum class EventSheet { StartDate, StartTime, EndDate, EndTime, Repeat, Reminders }

@Composable
fun EventEditorRoute(viewModel: EventEditorViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    var sheet by remember { mutableStateOf<EventSheet?>(null) }
    var askScope by remember { mutableStateOf(false) }
    LaunchedEffect(state.saved) { if (state.saved) navigator.back() }
    val f = state.form
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background).imePadding()) {
        QuireTopBar(
            if (state.isNew) "New event" else "Edit event",
            navigation = { QuireIconButton(QuireIcons.Close, "Cancel", navigator::back) },
            actions = { QuireButton("Save", { if (state.recurringOccurrence) askScope = true else viewModel.save() }, Modifier.padding(end = 8.dp)) },
        )
        if (state.loading) return@Column
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            QuireTextField(
                f.title, { t -> viewModel.update { it.copy(title = t) } }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp),
                placeholder = "Title", errorText = state.error,
            )
            SettingRow("All day", icon = QuireIcons.SunMoon, trailing = { QuireSwitch(f.allDay, { v -> viewModel.update { it.copy(allDay = v) } }) })
            SettingRow("Starts", icon = QuireIcons.Calendar, subtitle = Format.fullDate(f.startDate), onClick = { sheet = EventSheet.StartDate },
                trailing = { if (!f.allDay) QuireButton(Format.time(f.startTime), { sheet = EventSheet.StartTime }, variant = ButtonVariant.Secondary) })
            SettingRow("Ends", icon = QuireIcons.CalendarClock, subtitle = Format.fullDate(f.endDate), onClick = { sheet = EventSheet.EndDate },
                trailing = { if (!f.allDay) QuireButton(Format.time(f.endTime), { sheet = EventSheet.EndTime }, variant = ButtonVariant.Secondary) })
            if (!f.allDay && f.zone != ZoneId.systemDefault()) SettingRow("Time zone", icon = QuireIcons.Clock, subtitle = f.zone.id)
            SettingRow("Repeat", icon = QuireIcons.Repeat, subtitle = repeatLabel(f.recurrence), onClick = { sheet = EventSheet.Repeat })
            SettingRow(
                "Reminders", icon = QuireIcons.Bell,
                subtitle = Format.offsets(f.reminders) + if (f.mode?.name == "Alarm" && f.reminders.isNotEmpty()) " · Alarm" else "",
                onClick = { sheet = EventSheet.Reminders },
            )
            QuireTextField(
                f.location, { t -> viewModel.update { it.copy(location = t) } }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp),
                placeholder = "Location", leadingIcon = QuireIcons.Location,
            )
            SectionHeader("Colour")
            FlowRow(Modifier.padding(horizontal = QuireTheme.spacing.screen), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EVENT_COLORS.forEach { (name, color) ->
                    val selected = f.color == name || (f.color == null && name == "ink")
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(color)
                            .then(if (selected) Modifier.border(3.dp, QuireTheme.colors.textPrimary, CircleShape) else Modifier)
                            .clickable { viewModel.update { it.copy(color = name) } }
                            .semantics { contentDescription = "Colour $name" + if (selected) ", selected" else "" },
                    )
                }
            }
            QuireTextField(
                f.description, { t -> viewModel.update { it.copy(description = t) } },
                Modifier.fillMaxWidth().padding(QuireTheme.spacing.screen), placeholder = "Description", singleLine = false,
            )
            Spacer(Modifier.height(48.dp))
        }
    }
    when (sheet) {
        EventSheet.StartDate -> DatePickerSheet(f.startDate, f.startDate, { d -> d?.let { nd -> viewModel.update { val span = it.endDate.toEpochDay() - it.startDate.toEpochDay(); it.copy(startDate = nd, endDate = nd.plusDays(span)) } }; sheet = null }, { sheet = null }, allowClear = false)
        EventSheet.EndDate -> DatePickerSheet(f.endDate, f.endDate, { d -> d?.let { nd -> viewModel.update { it.copy(endDate = nd) } }; sheet = null }, { sheet = null }, allowClear = false)
        EventSheet.StartTime -> TimePickerSheet(f.startTime, { t -> t?.let { nt -> viewModel.update { it.copy(startTime = nt) } }; sheet = null }, { sheet = null }, allowClear = false)
        EventSheet.EndTime -> TimePickerSheet(f.endTime, { t -> t?.let { nt -> viewModel.update { it.copy(endTime = nt) } }; sheet = null }, { sheet = null }, allowClear = false)
        EventSheet.Repeat -> RepeatSheet(f.recurrence, f.startDate, { r -> viewModel.update { it.copy(recurrence = r) }; sheet = null }, { sheet = null })
        EventSheet.Reminders -> ReminderSheet(f.reminders, f.mode, { o, m -> viewModel.update { it.copy(reminders = o, mode = m) }; sheet = null }, { sheet = null })
        null -> Unit
    }
    if (askScope) EditScopeSheet("Save recurring event", { askScope = false; viewModel.save(it) }, { askScope = false })
}
