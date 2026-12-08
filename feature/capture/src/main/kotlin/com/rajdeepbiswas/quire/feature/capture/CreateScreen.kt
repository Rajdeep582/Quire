@file:OptIn(ExperimentalLayoutApi::class)

package com.rajdeepbiswas.quire.feature.capture

import android.widget.Toast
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDivider
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSegmentedControl
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSwitch
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.SearchResult
import com.rajdeepbiswas.quire.core.model.TaskPriority
import com.rajdeepbiswas.quire.core.navigation.CreateKey
import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.NoteEditorKey
import com.rajdeepbiswas.quire.core.ui.DatePickerSheet
import com.rajdeepbiswas.quire.core.ui.DeliveryPicker
import com.rajdeepbiswas.quire.core.ui.Format
import com.rajdeepbiswas.quire.core.ui.REMINDER_PRESETS
import com.rajdeepbiswas.quire.core.ui.RepeatSheet
import com.rajdeepbiswas.quire.core.ui.TimePickerSheet
import com.rajdeepbiswas.quire.core.ui.repeatLabel
import com.rajdeepbiswas.quire.core.ui.toUi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
object CreateEntries {
    @Provides
    @IntoSet
    fun entries(): EntryProviderInstaller = EntryProviderInstaller { scope ->
        with(scope) {
            entry<CreateKey> { key -> CreateRoute(hiltViewModel<CreateViewModel, CreateViewModel.Factory>(key = key.toString()) { it.create(key) }) }
        }
    }
}

private val COLORS = listOf(
    "ink" to Color(0xFF5B6B8C), "sage" to Color(0xFF6E8B6B), "clay" to Color(0xFFB0705A),
    "sky" to Color(0xFF4F8FB0), "plum" to Color(0xFF8A5F8E), "sand" to Color(0xFFB39A5B),
)

private enum class Sheet { Date, Time, EndDate, EndTime, Repeat, Links }

/** One place to create a task, event or note with every option (owner request 2026-12-08). */
@Composable
fun CreateRoute(viewModel: CreateViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lists by viewModel.lists.collectAsStateWithLifecycle()
    val aiOn by viewModel.aiEnabled.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    val focus = remember { FocusRequester() }
    val f = state.form
    val today = state.today
    LaunchedEffect(Unit) { repeat(10) { kotlinx.coroutines.delay(60); if (runCatching { focus.requestFocus() }.isSuccess) return@LaunchedEffect } }
    LaunchedEffect(state.saved) {
        val type = state.saved ?: return@LaunchedEffect
        val where = when (type) {
            CreateType.Task -> "Task added" + (f.date?.let { " · " + Format.day(it, today) } ?: " · No date")
            CreateType.Event -> "Event added · " + Format.day(f.date ?: today, today)
            CreateType.Note -> "Note created"
        }
        Toast.makeText(context, where, Toast.LENGTH_SHORT).show()
        navigator.back()
        if (type == CreateType.Note) state.savedId?.let { navigator.navigate(NoteEditorKey(it)) }
    }

    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background).imePadding()) {
        QuireTopBar(
            "New ${f.type.label.lowercase()}",
            navigation = { QuireIconButton(QuireIcons.Close, "Cancel", navigator::back) },
            actions = { QuireButton("Save", viewModel::save, Modifier.padding(end = 8.dp), loading = state.saving) },
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            QuireSegmentedControl(
                CreateType.entries.map { it.label }, f.type.ordinal, { viewModel.setType(CreateType.entries[it]) },
                Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp),
            )
            // Title (natural language fills the options below)
            BasicTextField(
                value = f.title,
                onValueChange = viewModel::setTitle,
                textStyle = QuireTheme.typography.headlineMedium.copy(color = QuireTheme.colors.textPrimary),
                cursorBrush = SolidColor(QuireTheme.colors.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 16.dp).focusRequester(focus),
                decorationBox = { inner ->
                    if (f.title.isEmpty()) {
                        Text(
                            when (f.type) { CreateType.Task -> "What needs doing?"; CreateType.Event -> "Event name"; CreateType.Note -> "Note title" },
                            style = QuireTheme.typography.headlineMedium, color = QuireTheme.colors.textTertiary,
                        )
                    }
                    inner()
                },
            )
            Text(
                when {
                    state.aiUsed -> "AI filled the details below — check them, then Save."
                    state.detected -> "Saved as \"${state.parsedTitle}\" · details below were filled from your text."
                    f.type == CreateType.Note -> "Notes keep your thoughts; link them to tasks and events below."
                    else -> "Tip: type \"tomorrow 5pm remind 10 min before\" and the options fill in."
                },
                style = QuireTheme.typography.bodySmall, color = if (state.detected) QuireTheme.colors.accent else QuireTheme.colors.textTertiary,
                modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen),
            )
            if (aiOn && f.title.isNotBlank() && f.type != CreateType.Note && !state.aiUsed) {
                QuireButton("Let AI read it", viewModel::askAi, Modifier.padding(horizontal = 12.dp), variant = ButtonVariant.Ghost, leadingIcon = QuireIcons.Sparkles)
            }
            state.error?.let { Text(it, style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.danger, modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp)) }
            Spacer(Modifier.height(8.dp))
            QuireDivider()

            when (f.type) {
                CreateType.Task -> TaskOptions(state, viewModel, lists.map { it.id to it.name }) { sheet = it }
                CreateType.Event -> EventOptions(state, viewModel) { sheet = it }
                CreateType.Note -> NoteOptions(state, viewModel) { sheet = it }
            }
            Spacer(Modifier.height(64.dp))
        }
    }

    when (sheet) {
        Sheet.Date -> DatePickerSheet(f.date, today, { d -> viewModel.update(Field.Date) { it.copy(date = d, time = if (d == null) null else it.time) }; sheet = null }, { sheet = null }, allowClear = f.type == CreateType.Task)
        Sheet.Time -> TimePickerSheet(f.time, { t -> viewModel.update(Field.Time) { it.copy(time = t, date = it.date ?: if (t != null) today else null) }; sheet = null }, { sheet = null }, allowClear = f.type == CreateType.Task)
        Sheet.EndDate -> DatePickerSheet(f.endDate, today, { d -> d?.let { nd -> viewModel.update(Field.End) { it.copy(endDate = nd) } }; sheet = null }, { sheet = null }, allowClear = false)
        Sheet.EndTime -> TimePickerSheet(f.endTime, { t -> t?.let { nt -> viewModel.update(Field.End) { it.copy(endTime = nt) } }; sheet = null }, { sheet = null }, allowClear = false)
        Sheet.Repeat -> RepeatSheet(f.repeat, f.date ?: today, { r -> viewModel.update(Field.Repeat) { it.copy(repeat = r, date = it.date ?: if (r != null) today else null) }; sheet = null }, { sheet = null })
        Sheet.Links -> LinkSheet(state, viewModel) { sheet = null }
        null -> Unit
    }
}

@Composable
private fun Section(title: String) = SectionHeader(title)

/** Shared "Remind me" block: offsets as chips + Notification / Alarm / Both. */
@Composable
private fun ReminderOptions(state: CreateUiState, vm: CreateViewModel) {
    val f = state.form
    Section("Remind me")
    FlowRow(Modifier.padding(horizontal = QuireTheme.spacing.screen), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QuireChip("No reminder", f.reminders.isEmpty(), { vm.update(Field.Reminders) { it.copy(reminders = emptyList()) } })
        REMINDER_PRESETS.forEach { m ->
            QuireChip(Format.offset(m).removeSuffix(" before"), m in f.reminders, {
                vm.update(Field.Reminders) { it.copy(reminders = if (m in it.reminders) it.reminders - m else (it.reminders + m).take(5)) }
            })
        }
    }
    if (f.reminders.isNotEmpty()) {
        DeliveryPicker(f.delivery, { m -> vm.update(Field.Reminders) { it.copy(delivery = m) } }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 10.dp))
        if (f.type == CreateType.Task && f.date == null) {
            Text("No date set — the reminder will use today.", style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen))
        } else if (f.type == CreateType.Task && f.time == null) {
            Text("No time set — reminders are counted from 9:00 AM.", style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen))
        }
    }
}

@Composable
private fun TaskOptions(state: CreateUiState, vm: CreateViewModel, lists: List<Pair<String, String>>, open: (Sheet) -> Unit) {
    val f = state.form
    Section("When")
    SettingRow("Date", icon = QuireIcons.Calendar, subtitle = f.date?.let { Format.day(it, state.today) + " · " + Format.fullDate(it) } ?: "No date", onClick = { open(Sheet.Date) })
    Row(Modifier.padding(start = 56.dp, end = QuireTheme.spacing.screen), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QuireChip("Today", f.date == state.today, { vm.update(Field.Date) { it.copy(date = state.today) } })
        QuireChip("Tomorrow", f.date == state.today.plusDays(1), { vm.update(Field.Date) { it.copy(date = state.today.plusDays(1)) } })
        QuireChip("No date", f.date == null, { vm.update(Field.Date) { it.copy(date = null, time = null) } })
    }
    SettingRow("Time", icon = QuireIcons.Clock, subtitle = f.time?.let(Format::time) ?: "Any time", onClick = { open(Sheet.Time) })
    SettingRow("Repeat", icon = QuireIcons.Repeat, subtitle = repeatLabel(f.repeat), onClick = { open(Sheet.Repeat) })
    ReminderOptions(state, vm)
    Section("Priority")
    Row(Modifier.padding(horizontal = QuireTheme.spacing.screen), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(TaskPriority.None, TaskPriority.P1, TaskPriority.P2, TaskPriority.P3).forEach { p ->
            QuireChip(p.toUi().label, f.priority == p, { vm.update(Field.Priority) { it.copy(priority = p) } }, leadingIcon = if (p != TaskPriority.None) QuireIcons.Flag else null)
        }
    }
    Section("List")
    var newList by remember { mutableStateOf("") }
    FlowRow(Modifier.padding(horizontal = QuireTheme.spacing.screen), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QuireChip("None", f.listId == null && f.listName == null, { vm.update(Field.List) { it.copy(listId = null, listName = null) } })
        lists.forEach { (id, name) -> QuireChip(name, f.listId == id || (f.listId == null && f.listName.equals(name, true)), { vm.update(Field.List) { it.copy(listId = id, listName = name) } }) }
        f.listName?.takeIf { n -> f.listId == null && lists.none { it.second.equals(n, true) } }?.let { QuireChip("$it (new)", true, {}) }
    }
    QuireTextField(
        newList, { newList = it }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp), placeholder = "New list",
        leadingIcon = QuireIcons.Add, onImeAction = { if (newList.isNotBlank()) vm.update(Field.List) { it.copy(listId = null, listName = newList.trim()) }; newList = "" },
    )
    Section("Subtasks")
    f.subtasks.forEachIndexed { i, st ->
        Row(Modifier.padding(start = QuireTheme.spacing.screen, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("○  $st", style = QuireTheme.typography.bodyLarge, color = QuireTheme.colors.textPrimary, modifier = Modifier.weight(1f))
            QuireIconButton(QuireIcons.Close, "Remove", { vm.update { it.copy(subtasks = it.subtasks.filterIndexed { j, _ -> j != i }) } }, tint = QuireTheme.colors.textTertiary)
        }
    }
    var sub by remember { mutableStateOf("") }
    QuireTextField(
        sub, { sub = it }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp), placeholder = "Add a subtask",
        leadingIcon = QuireIcons.Add, onImeAction = { if (sub.isNotBlank()) vm.update { it.copy(subtasks = it.subtasks + sub.trim()) }; sub = "" },
    )
    Section("Notes")
    QuireTextField(f.details, { d -> vm.update { it.copy(details = d) } }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen), placeholder = "Anything else", singleLine = false)
}

@Composable
private fun EventOptions(state: CreateUiState, vm: CreateViewModel, open: (Sheet) -> Unit) {
    val f = state.form
    Section("When")
    SettingRow("All day", icon = QuireIcons.SunMoon, trailing = { QuireSwitch(f.allDay, { v -> vm.update { it.copy(allDay = v) } }) })
    SettingRow(
        "Starts", icon = QuireIcons.Calendar, subtitle = Format.fullDate(f.date ?: state.today), onClick = { open(Sheet.Date) },
        trailing = { if (!f.allDay) QuireButton(Format.time(f.time ?: java.time.LocalTime.of(9, 0)), { open(Sheet.Time) }, variant = ButtonVariant.Secondary) },
    )
    SettingRow(
        "Ends", icon = QuireIcons.CalendarClock, subtitle = Format.fullDate(f.endDate ?: f.date ?: state.today), onClick = { open(Sheet.EndDate) },
        trailing = { if (!f.allDay) QuireButton(Format.time(f.endTime ?: java.time.LocalTime.of(10, 0)), { open(Sheet.EndTime) }, variant = ButtonVariant.Secondary) },
    )
    SettingRow("Repeat", icon = QuireIcons.Repeat, subtitle = repeatLabel(f.repeat), onClick = { open(Sheet.Repeat) })
    ReminderOptions(state, vm)
    Section("Where")
    QuireTextField(f.location, { l -> vm.update { it.copy(location = l) } }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen), placeholder = "Location", leadingIcon = QuireIcons.Location)
    Section("Colour")
    Row(Modifier.padding(horizontal = QuireTheme.spacing.screen), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        COLORS.forEach { (name, color) ->
            val selected = f.color == name || (f.color == null && name == "ink")
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(color)
                    .then(if (selected) Modifier.border(3.dp, QuireTheme.colors.textPrimary, CircleShape) else Modifier)
                    .clickable { vm.update { it.copy(color = name) } }
                    .semantics { contentDescription = "Colour $name" + if (selected) ", selected" else "" },
            )
        }
    }
    Section("Description")
    QuireTextField(f.details, { d -> vm.update { it.copy(details = d) } }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen), placeholder = "Agenda, links, notes", singleLine = false)
}

@Composable
private fun NoteOptions(state: CreateUiState, vm: CreateViewModel, open: (Sheet) -> Unit) {
    val f = state.form
    Section("Write")
    QuireTextField(f.details, { d -> vm.update { it.copy(details = d) } }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen), placeholder = "Start writing… (each line becomes a block)", singleLine = false)
    Section("Options")
    SettingRow("Pin to top", icon = QuireIcons.Pin, trailing = { QuireSwitch(f.pinned, { v -> vm.update { it.copy(pinned = v) } }) })
    SettingRow("Start as a checklist", icon = QuireIcons.CircleCheck, subtitle = "Each line becomes a tickable item", trailing = { QuireSwitch(f.checklist, { v -> vm.update { it.copy(checklist = v) } }) })
    Section("Linked to")
    f.links.forEach { l ->
        SettingRow(l.title, subtitle = l.subtitle, icon = if (l.kind == SearchResult.Kind.Event) QuireIcons.Calendar else QuireIcons.Tasks, trailing = {
            QuireIconButton(QuireIcons.Close, "Remove link", { vm.update { it.copy(links = it.links - l) } }, tint = QuireTheme.colors.textTertiary)
        })
    }
    SettingRow("Link a task or event", icon = QuireIcons.Link, subtitle = "Shows this note on that task or event", onClick = { vm.searchLinks(""); open(Sheet.Links) })
}

@Composable
private fun LinkSheet(state: CreateUiState, vm: CreateViewModel, onDismiss: () -> Unit) {
    var q by remember { mutableStateOf("") }
    QuireBottomSheet(onDismiss) {
        Text("Link a task or event", style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        QuireTextField(q, { q = it; vm.searchLinks(it) }, Modifier.fillMaxWidth().padding(horizontal = 20.dp), placeholder = "Search", leadingIcon = QuireIcons.Search)
        if (state.linkResults.isEmpty()) Text("Nothing to link yet", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(20.dp))
        state.linkResults.forEach { r ->
            SettingRow(r.title, subtitle = r.subtitle, icon = if (r.kind == SearchResult.Kind.Event) QuireIcons.Calendar else QuireIcons.Tasks, onClick = {
                vm.update { f -> if (f.links.any { it.id == r.id }) f else f.copy(links = f.links + r) }
                onDismiss()
            })
        }
        Spacer(Modifier.height(24.dp))
    }
}
