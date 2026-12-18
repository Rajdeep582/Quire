@file:OptIn(ExperimentalLayoutApi::class)

package com.rajdeepbiswas.quire.feature.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.CompletionCheck
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDialog
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDivider
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.Subtask
import com.rajdeepbiswas.quire.core.model.TaskPriority
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.NoteEditorKey
import com.rajdeepbiswas.quire.core.navigation.TaskDetailKey
import com.rajdeepbiswas.quire.core.ui.DatePickerSheet
import com.rajdeepbiswas.quire.core.ui.Format
import com.rajdeepbiswas.quire.core.ui.ReminderSheet
import com.rajdeepbiswas.quire.core.ui.RepeatSheet
import com.rajdeepbiswas.quire.core.ui.TimePickerSheet
import com.rajdeepbiswas.quire.core.ui.relativeAgo
import com.rajdeepbiswas.quire.core.ui.reminderSummary
import com.rajdeepbiswas.quire.core.ui.repeatLabel
import com.rajdeepbiswas.quire.core.ui.toUi

private enum class TaskSheet { Date, Time, Reminders, Repeat, Priority, List, Tags }

@Composable
fun TaskDetailRoute(viewModel: TaskDetailViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    var sheet by remember { mutableStateOf<TaskSheet?>(null) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val detail = state.detail
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background).imePadding()) {
        QuireTopBar(
            "",
            navigation = { QuireIconButton(QuireIcons.Back, "Back", navigator::back) },
            actions = {
                if (detail != null) {
                    QuireIconButton(QuireIcons.More, "More", { menu = true })
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text("Duplicate") }, { menu = false; viewModel.duplicate { navigator.navigate(TaskDetailKey(it)) } })
                        DropdownMenuItem({ Text("Delete") }, { menu = false; confirmDelete = true })
                    }
                }
            },
        )
        when {
            state.loading -> Unit
            detail == null -> EmptyState(QuireIcons.Tasks, "Task not found", "It may have been deleted on another device.", actionLabel = "Back", onAction = navigator::back)
            else -> {
                val task = detail.task
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Row(Modifier.padding(end = QuireTheme.spacing.screen), verticalAlignment = Alignment.Top) {
                        CompletionCheck(task.isDone, viewModel::setDone, priority = task.priority.toUi())
                        EditableText(task.title, viewModel::rename, QuireTheme.typography.titleLarge, "Task title", Modifier.weight(1f).padding(top = 12.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    SettingRow("Date", icon = QuireIcons.Calendar, subtitle = task.dueDate?.let { Format.day(it, state.today) } ?: "None", onClick = { sheet = TaskSheet.Date })
                    SettingRow("Time", icon = QuireIcons.Clock, subtitle = task.dueTime?.let(Format::time) ?: "Any time", onClick = { sheet = TaskSheet.Time })
                    SettingRow(
                        "Reminders", icon = QuireIcons.Bell,
                        subtitle = reminderSummary(detail.reminders.mapNotNull { it.offsetMin }, task.deliveryMode),
                        onClick = { sheet = TaskSheet.Reminders },
                    )
                    SettingRow("Repeat", icon = QuireIcons.Repeat, subtitle = repeatLabel(task.recurrence), onClick = { sheet = TaskSheet.Repeat })
                    SettingRow("Priority", icon = QuireIcons.Flag, subtitle = task.priority.toUi().label, onClick = { sheet = TaskSheet.Priority })
                    SettingRow("List", icon = QuireIcons.List, subtitle = detail.list?.name ?: "None", onClick = { sheet = TaskSheet.List })
                    SettingRow("Tags", icon = QuireIcons.Tag, subtitle = detail.tags.joinToString { "#" + it.name }.ifEmpty { "None" }, onClick = { sheet = TaskSheet.Tags })
                    QuireDivider(Modifier.padding(vertical = 8.dp))
                    SectionHeader("Subtasks", count = detail.subtasks.size.takeIf { it > 0 })
                    detail.subtasks.forEach { st -> SubtaskRow(st, viewModel) }
                    var newSub by rememberSaveable { mutableStateOf("") }
                    QuireTextField(
                        newSub, { newSub = it }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp),
                        placeholder = "Add a subtask", leadingIcon = QuireIcons.Add,
                        onImeAction = { viewModel.addSubtask(newSub); newSub = "" },
                    )
                    SectionHeader("Notes")
                    EditableText(
                        task.notes.orEmpty(), viewModel::setNotes, QuireTheme.typography.reading, "Add notes…",
                        Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen), singleLine = false,
                    )
                    if (state.backlinks.isNotEmpty()) {
                        SectionHeader("Linked notes")
                        state.backlinks.forEach { n -> SettingRow(n.title.ifBlank { "Untitled" }, icon = QuireIcons.Notes, onClick = { navigator.navigate(NoteEditorKey(n.id)) }) }
                    }
                    val refNow = if (state.nowMillis > 0L) state.nowMillis else task.updatedAt.toEpochMilli()
                    Text(
                        "Created ${relativeAgo(task.createdAt.toEpochMilli(), refNow)} · Edited ${relativeAgo(task.updatedAt.toEpochMilli(), refNow)}",
                        style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.textTertiary,
                        modifier = Modifier.padding(QuireTheme.spacing.screen),
                    )
                    Spacer(Modifier.height(48.dp))
                }
                when (sheet) {
                    TaskSheet.Date -> DatePickerSheet(task.dueDate, state.today, { viewModel.setDate(it); sheet = null }, { sheet = null })
                    TaskSheet.Time -> TimePickerSheet(task.dueTime, { viewModel.setTime(it); sheet = null }, { sheet = null })
                    TaskSheet.Reminders -> ReminderSheet(detail.reminders.mapNotNull { it.offsetMin }, task.deliveryMode, { o, m -> viewModel.setReminders(o, m); sheet = null }, { sheet = null })
                    TaskSheet.Repeat -> RepeatSheet(task.recurrence, task.dueDate ?: state.today, { viewModel.setRepeat(it); sheet = null }, { sheet = null })
                    TaskSheet.Priority -> QuireBottomSheet({ sheet = null }) {
                        Text("Priority", style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                        TaskPriority.entries.forEach { p ->
                            SettingRow(p.toUi().label, icon = QuireIcons.Flag, onClick = { viewModel.setPriority(p); sheet = null }, trailing = { if (p == task.priority) Text("✓", color = QuireTheme.colors.accent) })
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                    TaskSheet.List -> ListPickerSheet(
                        state.lists.map { it.id to it.name }, task.listId, "No list",
                        { viewModel.setList(it); sheet = null }, { sheet = null }, onCreate = { viewModel.createList(it); sheet = null },
                    )
                    TaskSheet.Tags -> QuireBottomSheet({ sheet = null }) {
                        Text("Tags", style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                        val on = detail.tags.map { it.id }.toSet()
                        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.tags.forEach { tag -> QuireChip("#${tag.name}", tag.id in on, { viewModel.toggleTag(tag.id, tag.id !in on) }) }
                        }
                        var tagName by remember { mutableStateOf("") }
                        fun addTag() { if (tagName.isNotBlank()) { viewModel.createTag(tagName); tagName = "" } }
                        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QuireTextField(
                                tagName, { tagName = it.replace(" ", "-") }, Modifier.weight(1f), placeholder = "New tag",
                                leadingIcon = QuireIcons.Tag, onImeAction = ::addTag,
                            )
                            QuireButton("Add", ::addTag, variant = ButtonVariant.Secondary, enabled = tagName.isNotBlank())
                        }
                    }
                    null -> Unit
                }
            }
        }
    }
    if (confirmDelete) {
        QuireDialog(
            "Delete task?", "It will be removed from all your devices.", "Delete",
            onConfirm = { confirmDelete = false; viewModel.delete(); navigator.back() },
            onDismiss = { confirmDelete = false }, destructive = true,
        )
    }
}

@Composable
private fun SubtaskRow(st: Subtask, vm: TaskDetailViewModel) {
    Row(Modifier.fillMaxWidth().padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        CompletionCheck(st.done, { vm.setSubtaskDone(st.id, it) })
        EditableText(st.title, { vm.renameSubtask(st.id, it) }, QuireTheme.typography.bodyLarge, "Subtask", Modifier.weight(1f))
        QuireIconButton(QuireIcons.Close, "Remove subtask", { vm.deleteSubtask(st.id) }, tint = QuireTheme.colors.textTertiary)
    }
}

/** Inline editable text that commits on focus loss (autosave, no Save button). */
@Composable
internal fun EditableText(
    value: String,
    onCommit: (String) -> Unit,
    style: androidx.compose.ui.text.TextStyle,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
) {
    var text by remember { mutableStateOf(value) }
    var dirty by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (!focused) {
            text = value
            dirty = false
        }
    }
    val latestText = androidx.compose.runtime.rememberUpdatedState(text)
    val latestDirty = androidx.compose.runtime.rememberUpdatedState(dirty)
    val latestValue = androidx.compose.runtime.rememberUpdatedState(value)
    val latestCommit = androidx.compose.runtime.rememberUpdatedState(onCommit)
    LaunchedEffect(focused) {
        if (!focused && dirty) {
            dirty = false
            latestCommit.value(text)
        }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            if (latestDirty.value) latestCommit.value(latestText.value)
        }
    }
    BasicTextField(
        value = text,
        onValueChange = { next ->
            val clean = if (singleLine) next.replace("\n", "") else next
            text = clean
            dirty = clean != latestValue.value
        },
        textStyle = style.copy(color = QuireTheme.colors.textPrimary),
        cursorBrush = SolidColor(QuireTheme.colors.accent),
        singleLine = singleLine,
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            if (text.isEmpty()) Text(placeholder, style = style, color = QuireTheme.colors.textTertiary)
            inner()
        },
    )
}
