@file:OptIn(ExperimentalLayoutApi::class)

package com.rajdeepbiswas.quire.feature.capture

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.rajdeepbiswas.quire.core.designsystem.component.Depth
import com.rajdeepbiswas.quire.core.designsystem.component.depth
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcon
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.ui.ReminderSheet
import com.rajdeepbiswas.quire.core.ui.reminderSummary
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
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSegmentedControl
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSwitch
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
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
import com.rajdeepbiswas.quire.core.ui.Format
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

private enum class Sheet { Date, Time, EndDate, EndTime, Repeat, Remind, Priority, List, Subtasks, Notes, Location, Colour, Links }

private fun colorOf(name: String?) = COLORS.firstOrNull { it.first == name }?.second ?: COLORS.first().second

/** One place to create a task, event or note — options laid out as tappable tiles (owner request 2026-12-08). */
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
                    f.type == CreateType.Note -> "Write below; pin it, make it a checklist or link it to a task or event."
                    else -> "Tip: type \"tomorrow 5pm remind 10 min before\" and the tiles fill in."
                },
                style = QuireTheme.typography.bodySmall, color = if (state.detected) QuireTheme.colors.accent else QuireTheme.colors.textTertiary,
                modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen),
            )
            if (aiOn && f.title.isNotBlank() && f.type != CreateType.Note && !state.aiUsed) {
                QuireButton("Let AI read it", viewModel::askAi, Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp), variant = ButtonVariant.Ghost, leadingIcon = QuireIcons.Sparkles)
            }
            state.error?.let { Text(it, style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.danger, modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp)) }
            Spacer(Modifier.height(8.dp))

            when (f.type) {
                CreateType.Task -> TaskTiles(state, viewModel, lists.map { it.id to it.name }.toMap()) { sheet = it }
                CreateType.Event -> EventTiles(state, viewModel) { sheet = it }
                CreateType.Note -> NoteTiles(state, viewModel) { sheet = it }
            }
            Spacer(Modifier.height(64.dp))
        }
    }

    val close = { sheet = null }
    when (sheet) {
        Sheet.Date -> DatePickerSheet(f.date ?: if (f.type == CreateType.Event) today else null, today, { d ->
            viewModel.update(Field.Date) { it.copy(date = d ?: if (it.type == CreateType.Event) today else null, time = if (d == null && it.type == CreateType.Task) null else it.time) }
            // Events: pick the start time right after the day.
            sheet = if (d != null && f.type == CreateType.Event && !f.allDay) Sheet.Time else null
        }, close, allowClear = f.type == CreateType.Task)
        Sheet.Time -> TimePickerSheet(f.time, { t -> viewModel.update(Field.Time) { it.copy(time = t, date = it.date ?: if (t != null) today else null) }; sheet = null }, close, allowClear = f.type == CreateType.Task)
        Sheet.EndDate -> DatePickerSheet(f.endDate ?: f.date ?: today, today, { d ->
            d?.let { nd -> viewModel.update(Field.End) { it.copy(endDate = nd) } }
            sheet = if (d != null && !f.allDay) Sheet.EndTime else null
        }, close, allowClear = false)
        Sheet.EndTime -> TimePickerSheet(f.endTime, { t -> t?.let { nt -> viewModel.update(Field.End) { it.copy(endTime = nt) } }; sheet = null }, close, allowClear = false)
        Sheet.Repeat -> RepeatSheet(f.repeat, f.date ?: today, { r -> viewModel.update(Field.Repeat) { it.copy(repeat = r, date = it.date ?: if (r != null) today else null) }; sheet = null }, close)
        Sheet.Remind -> ReminderSheet(f.reminders, f.delivery, { offsets, mode ->
            viewModel.update(Field.Reminders) { it.copy(reminders = offsets, delivery = mode ?: it.delivery, date = it.date ?: if (offsets.isNotEmpty()) today else null) }
            sheet = null
        }, close)
        Sheet.Priority -> ChoiceSheet("Priority", close) {
            listOf(TaskPriority.P1 to "High", TaskPriority.P2 to "Medium", TaskPriority.P3 to "Low", TaskPriority.None to "None").forEach { (p, label) ->
                QuireChip(if (p == TaskPriority.None) label else "${p.toUi().label} · $label", f.priority == p, { viewModel.update(Field.Priority) { it.copy(priority = p) }; sheet = null }, leadingIcon = if (p != TaskPriority.None) QuireIcons.Flag else null)
            }
        }
        Sheet.List -> ListSheet(f, lists.map { it.id to it.name }, { id, name -> viewModel.update(Field.List) { it.copy(listId = id, listName = name) }; sheet = null }, close)
        Sheet.Subtasks -> SubtaskSheet(f.subtasks, { list -> viewModel.update { it.copy(subtasks = list) } }, close)
        Sheet.Notes -> TextSheet(if (f.type == CreateType.Event) "Description" else "Notes", f.details, if (f.type == CreateType.Event) "Agenda, links, notes" else "Anything else", false, { d -> viewModel.update { it.copy(details = d) }; sheet = null }, close)
        Sheet.Location -> TextSheet("Location", f.location, "Where is it?", true, { l -> viewModel.update { it.copy(location = l) }; sheet = null }, close)
        Sheet.Colour -> ChoiceSheet("Colour", close) {
            COLORS.forEach { (name, color) ->
                val selected = f.color == name || (f.color == null && name == COLORS.first().first)
                Box(
                    Modifier.size(48.dp).depth(CircleShape, if (selected) Depth.Raised else Depth.Low).clip(CircleShape).background(color)
                        .then(if (selected) Modifier.border(3.dp, QuireTheme.colors.background, CircleShape) else Modifier)
                        .clickable { viewModel.update { it.copy(color = name) }; sheet = null }
                        .semantics { contentDescription = "Colour $name" + if (selected) ", selected" else "" },
                    contentAlignment = Alignment.Center,
                ) { if (selected) QuireIconImage(QuireIcons.Check, null, tint = Color.White, size = 20.dp) }
            }
        }
        Sheet.Links -> LinkSheet(state, viewModel, close)
        null -> Unit
    }
}

// ---------- Tiles ----------

/** A tappable card: icon, name, current value. Lifted with a soft shadow; sinks while pressed. */
@Composable
private fun OptionTile(
    icon: QuireIcon,
    label: String,
    value: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    swatch: Color? = null,
    toggle: Boolean? = null,
) {
    val c = QuireTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, QuireTheme.motion.responsive(), label = "tileScale")
    val iconBg by animateColorAsState(if (active) c.accentSoft else c.surface2, QuireTheme.motion.standard(), label = "tileIconBg")
    val iconFg by animateColorAsState(if (active) c.accent else c.textSecondary, QuireTheme.motion.standard(), label = "tileIconFg")
    Column(
        modifier
            .heightIn(min = 108.dp)
            .scale(scale)
            .depth(QuireTheme.shapes.lg, Depth.Raised, pressed)
            .clip(QuireTheme.shapes.lg)
            .background(c.background)
            .border(1.dp, c.outline.copy(alpha = 0.6f), QuireTheme.shapes.lg)
            .clickable(interaction, androidx.compose.material3.ripple(), role = if (toggle != null) Role.Switch else Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(swatch ?: iconBg), contentAlignment = Alignment.Center) {
                QuireIconImage(icon, null, tint = if (swatch != null) Color.White else iconFg, size = 18.dp)
            }
            Spacer(Modifier.weight(1f))
            if (toggle != null) QuireSwitch(toggle, { onClick() })
        }
        Text(label, style = QuireTheme.typography.labelMedium, color = c.textTertiary, maxLines = 1)
        Text(value, style = QuireTheme.typography.titleSmall, color = if (active) c.textPrimary else c.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Two tiles per row. */
@Composable
private fun TileGrid(tiles: List<@Composable (Modifier) -> Unit>) {
    Column(Modifier.padding(horizontal = QuireTheme.spacing.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                row.forEach { tile -> tile(Modifier.weight(1f).fillMaxHeight()) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String) = Text(
    text.uppercase(), style = QuireTheme.typography.overline, color = QuireTheme.colors.textTertiary,
    modifier = Modifier.padding(start = QuireTheme.spacing.screen, end = QuireTheme.spacing.screen, top = 20.dp, bottom = 10.dp),
)

/** Quick dates as a scrolling row (never squeezes the last chip). */
@Composable
private fun QuickDates(state: CreateUiState, vm: CreateViewModel, allowNone: Boolean) {
    val f = state.form
    val t = state.today
    val nextMonday = t.with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY))
    val options = buildList {
        add("Today" to t); add("Tomorrow" to t.plusDays(1)); add("Next Monday" to nextMonday)
        if (allowNone) add("No date" to null)
    }
    LazyRow(contentPadding = PaddingValues(horizontal = QuireTheme.spacing.screen), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options, key = { it.first }) { (label, d) ->
            QuireChip(label, f.date == d, { vm.update(Field.Date) { it.copy(date = d, time = if (d == null) null else it.time) } })
        }
    }
}

private fun whenValue(f: CreateForm, today: java.time.LocalDate): String =
    f.date?.let { Format.day(it, today) + " · " + it.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM")) } ?: "No date"

@Composable
private fun TaskTiles(state: CreateUiState, vm: CreateViewModel, lists: Map<String, String>, open: (Sheet) -> Unit) {
    val f = state.form
    QuickDates(state, vm, allowNone = true)
    GroupLabel("Schedule")
    TileGrid(listOf(
        { m -> OptionTile(QuireIcons.Calendar, "Date", whenValue(f, state.today), f.date != null, { open(Sheet.Date) }, m) },
        { m -> OptionTile(QuireIcons.Clock, "Time", f.time?.let(Format::time) ?: "Any time", f.time != null, { open(Sheet.Time) }, m) },
        { m -> OptionTile(QuireIcons.Bell, "Remind me", reminderSummary(f.reminders, f.delivery).let { if (f.reminders.isEmpty()) "Off" else it }, f.reminders.isNotEmpty(), { open(Sheet.Remind) }, m) },
        { m -> OptionTile(QuireIcons.Repeat, "Repeat", repeatLabel(f.repeat), f.repeat != null, { open(Sheet.Repeat) }, m) },
    ))
    if (f.reminders.isNotEmpty() && f.time == null) {
        Text("No time set — reminders count from 9:00 AM.", style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp))
    }
    GroupLabel("Details")
    val listName = f.listId?.let { lists[it] } ?: f.listName?.let { "$it (new)" }
    TileGrid(listOf(
        { m -> OptionTile(QuireIcons.Flag, "Priority", when (f.priority) { TaskPriority.P1 -> "P1 · High"; TaskPriority.P2 -> "P2 · Medium"; TaskPriority.P3 -> "P3 · Low"; else -> "None" }, f.priority != TaskPriority.None, { open(Sheet.Priority) }, m) },
        { m -> OptionTile(QuireIcons.List, "List", listName ?: "Inbox", listName != null, { open(Sheet.List) }, m) },
        { m -> OptionTile(QuireIcons.CircleCheck, "Subtasks", if (f.subtasks.isEmpty()) "None" else f.subtasks.size.let { "$it step" + if (it == 1) "" else "s" }, f.subtasks.isNotEmpty(), { open(Sheet.Subtasks) }, m) },
        { m -> OptionTile(QuireIcons.Description, "Notes", f.details.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() } ?: "Add notes", f.details.isNotBlank(), { open(Sheet.Notes) }, m) },
    ))
}

@Composable
private fun EventTiles(state: CreateUiState, vm: CreateViewModel, open: (Sheet) -> Unit) {
    val f = state.form
    val start = f.date ?: state.today
    val end = f.endDate ?: start
    QuickDates(state, vm, allowNone = false)
    GroupLabel("Schedule")
    TileGrid(listOf(
        { m -> OptionTile(QuireIcons.Calendar, "Starts", Format.day(start, state.today) + if (f.allDay) "" else " · " + Format.time(f.time ?: java.time.LocalTime.of(9, 0)), true, { open(Sheet.Date) }, m) },
        { m -> OptionTile(QuireIcons.CalendarClock, "Ends", Format.day(end, state.today) + if (f.allDay) "" else " · " + Format.time(f.endTime ?: java.time.LocalTime.of(10, 0)), true, { open(Sheet.EndDate) }, m) },
        { m -> OptionTile(QuireIcons.SunMoon, "All day", if (f.allDay) "On" else "Off", f.allDay, { vm.update { it.copy(allDay = !it.allDay) } }, m, toggle = f.allDay) },
        { m -> OptionTile(QuireIcons.Repeat, "Repeat", repeatLabel(f.repeat), f.repeat != null, { open(Sheet.Repeat) }, m) },
        { m -> OptionTile(QuireIcons.Bell, "Remind me", if (f.reminders.isEmpty()) "Off" else reminderSummary(f.reminders, f.delivery), f.reminders.isNotEmpty(), { open(Sheet.Remind) }, m) },
        { m -> OptionTile(QuireIcons.Location, "Location", f.location.ifBlank { "Add a place" }, f.location.isNotBlank(), { open(Sheet.Location) }, m) },
    ))
    GroupLabel("Details")
    TileGrid(listOf(
        { m -> OptionTile(QuireIcons.Adjust, "Colour", (f.color ?: COLORS.first().first).replaceFirstChar { it.uppercase() }, true, { open(Sheet.Colour) }, m, swatch = colorOf(f.color)) },
        { m -> OptionTile(QuireIcons.Description, "Description", f.details.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() } ?: "Add details", f.details.isNotBlank(), { open(Sheet.Notes) }, m) },
    ))
}

@Composable
private fun NoteTiles(state: CreateUiState, vm: CreateViewModel, open: (Sheet) -> Unit) {
    val f = state.form
    QuireTextField(
        f.details, { d -> vm.update { it.copy(details = d) } },
        Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen),
        placeholder = "Start writing… (each line becomes a block)", singleLine = false, minLines = 5,
    )
    GroupLabel("Options")
    TileGrid(listOf(
        { m -> OptionTile(QuireIcons.Pin, "Pin to top", if (f.pinned) "Pinned" else "Off", f.pinned, { vm.update { it.copy(pinned = !it.pinned) } }, m, toggle = f.pinned) },
        { m -> OptionTile(QuireIcons.CircleCheck, "Checklist", if (f.checklist) "Each line is an item" else "Off", f.checklist, { vm.update { it.copy(checklist = !it.checklist) } }, m, toggle = f.checklist) },
        { m -> OptionTile(QuireIcons.Link, "Linked to", when (f.links.size) { 0 -> "A task or event"; 1 -> f.links.first().title; else -> "${f.links.size} items" }, f.links.isNotEmpty(), { vm.searchLinks(""); open(Sheet.Links) }, m) },
    ))
    if (f.links.isNotEmpty()) {
        FlowRow(Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            f.links.forEach { l -> QuireChip(l.title + "  ✕", true, { vm.update { it.copy(links = it.links - l) } }, leadingIcon = if (l.kind == SearchResult.Kind.Event) QuireIcons.Calendar else QuireIcons.Tasks) }
        }
    }
}

// ---------- Sheets ----------

@Composable
private fun SheetTitle(text: String) = Text(text, style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))

@Composable
private fun ChoiceSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    QuireBottomSheet(onDismiss) {
        SheetTitle(title)
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun TextSheet(title: String, initial: String, placeholder: String, singleLine: Boolean, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); runCatching { focus.requestFocus() } }
    QuireBottomSheet(onDismiss) {
        SheetTitle(title)
        QuireTextField(
            text, { text = it }, Modifier.fillMaxWidth().padding(horizontal = 20.dp).focusRequester(focus),
            placeholder = placeholder, singleLine = singleLine, minLines = 4, onImeAction = if (singleLine) ({ onDone(text.trim()) }) else null,
        )
        Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (initial.isNotEmpty()) QuireButton("Clear", { onDone("") }, Modifier.weight(1f), variant = ButtonVariant.Secondary)
            QuireButton("Done", { onDone(text.trim()) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ListSheet(f: CreateForm, lists: List<Pair<String, String>>, onPick: (String?, String?) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    QuireBottomSheet(onDismiss) {
        SheetTitle("List")
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            QuireChip("Inbox", f.listId == null && f.listName == null, { onPick(null, null) }, leadingIcon = QuireIcons.Inbox)
            lists.forEach { (id, n) -> QuireChip(n, f.listId == id, { onPick(id, n) }) }
            f.listName?.takeIf { f.listId == null }?.let { QuireChip("$it (new)", true, {}) }
        }
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuireTextField(name, { name = it }, Modifier.weight(1f), placeholder = "New list", leadingIcon = QuireIcons.Add, onImeAction = { if (name.isNotBlank()) onPick(null, name.trim()) })
            QuireButton("Create", { if (name.isNotBlank()) onPick(null, name.trim()) }, enabled = name.isNotBlank())
        }
    }
}

@Composable
private fun SubtaskSheet(initial: List<String>, onChange: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var items by remember { mutableStateOf(initial) }
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); runCatching { focus.requestFocus() } }
    fun add() { if (text.isNotBlank()) { items = items + text.trim(); onChange(items); text = "" } }
    QuireBottomSheet(onDismiss) {
        SheetTitle("Subtasks")
        items.forEachIndexed { i, st ->
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                QuireIconImage(QuireIcons.Circle, null, tint = QuireTheme.colors.textTertiary, size = 18.dp)
                Spacer(Modifier.width(12.dp))
                Text(st, style = QuireTheme.typography.bodyLarge, color = QuireTheme.colors.textPrimary, modifier = Modifier.weight(1f))
                QuireIconButton(QuireIcons.Close, "Remove $st", { items = items.filterIndexed { j, _ -> j != i }; onChange(items) }, tint = QuireTheme.colors.textTertiary)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuireTextField(text, { text = it }, Modifier.weight(1f).focusRequester(focus), placeholder = "Add a step", leadingIcon = QuireIcons.Add, onImeAction = ::add)
            QuireButton("Add", ::add, variant = ButtonVariant.Secondary, enabled = text.isNotBlank())
        }
        QuireButton("Done", { add(); onDismiss() }, Modifier.fillMaxWidth().padding(20.dp))
    }
}

@Composable
private fun LinkSheet(state: CreateUiState, vm: CreateViewModel, onDismiss: () -> Unit) {
    var q by remember { mutableStateOf("") }
    QuireBottomSheet(onDismiss) {
        SheetTitle("Link a task or event")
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
