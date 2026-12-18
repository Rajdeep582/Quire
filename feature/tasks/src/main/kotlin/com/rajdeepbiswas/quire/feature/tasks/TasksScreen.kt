@file:OptIn(ExperimentalMaterial3Api::class)

package com.rajdeepbiswas.quire.feature.tasks

import com.rajdeepbiswas.quire.core.ui.AccountButton
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.QuickCaptureButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSnackbarHost
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.component.SkeletonTaskRow
import com.rajdeepbiswas.quire.core.designsystem.component.TaskMeta
import com.rajdeepbiswas.quire.core.designsystem.component.TaskRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.domain.TaskGroup
import com.rajdeepbiswas.quire.core.model.Task
import com.rajdeepbiswas.quire.core.navigation.CreateKey
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.TaskDetailKey
import com.rajdeepbiswas.quire.core.ui.DatePickerSheet
import com.rajdeepbiswas.quire.core.ui.Format
import com.rajdeepbiswas.quire.core.ui.toUi
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun TasksRoute(initialFilter: TaskFilter = TaskFilter.All, viewModel: TasksViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val undo = stringResource(R.string.tasks_undo)
    LaunchedEffect(initialFilter) { viewModel.applyInitialFilterIfNeeded(initialFilter) }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            snackbar.currentSnackbarData?.dismiss()
            when (effect) {
                is TasksEffect.Deleted -> {
                    val msg = if (effect.ids.size == 1) "Task deleted" else "${effect.ids.size} tasks deleted"
                    if (snackbar.showSnackbar(msg, undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) viewModel.undoDelete(effect.ids)
                }
                is TasksEffect.Completed -> {
                    val msg = effect.rolledTo?.let { "Next: ${Format.day(it, state.today)}" } ?: "Task completed"
                    if (snackbar.showSnackbar(msg, if (effect.rolledTo == null) undo else null, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                        viewModel.undoComplete(effect.id)
                    }
                }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        TasksScreen(state, viewModel)
        val navigator = LocalNavigator.current
        QuickCaptureButton(
            { navigator.navigate(CreateKey("task", epochDay = if (state.filter == TaskFilter.Today) state.today.toEpochDay() else null)) },
            Modifier.align(Alignment.BottomEnd).padding(20.dp),
            description = "New task",
        )
        QuireSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}

private fun TaskGroup.title() = when (this) {
    TaskGroup.Overdue -> "Overdue"
    TaskGroup.Today -> "Today"
    TaskGroup.Upcoming -> "Next 7 days"
    TaskGroup.Later -> "Later"
    TaskGroup.Unscheduled -> "No date"
    TaskGroup.Completed -> "Completed"
}

@Composable
private fun TasksScreen(state: TasksUiState, vm: TasksViewModel) {
    val navigator = LocalNavigator.current
    var input by rememberSaveable { mutableStateOf("") }
    var rescheduling by remember { mutableStateOf<Task?>(null) }
    var bulkDate by remember { mutableStateOf(false) }
    var bulkMove by remember { mutableStateOf(false) }
    var listPicker by remember { mutableStateOf(false) }
    val selecting = state.selection.isNotEmpty()
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
        if (selecting) {
            QuireTopBar(
                "${state.selection.size} selected",
                navigation = { QuireIconButton(QuireIcons.Close, "Cancel selection", vm::clearSelection) },
                actions = {
                    QuireIconButton(QuireIcons.CircleCheck, "Complete", vm::completeSelected)
                    QuireIconButton(QuireIcons.Calendar, "Set date", { bulkDate = true })
                    QuireIconButton(QuireIcons.List, "Move to list", { bulkMove = true })
                    QuireIconButton(QuireIcons.Delete, "Delete", vm::deleteSelected)
                },
            )
        } else {
            QuireTopBar(
                stringResource(R.string.tasks_title),
                subtitle = state.listId?.let { id -> state.lists.firstOrNull { it.id == id }?.name },
                large = true,
                actions = {
                    QuireIconButton(QuireIcons.Filter, "Filter by list", { listPicker = true })
                    QuireIconButton(
                        if (state.sort == TaskSort.Time) QuireIcons.Clock else QuireIcons.Flag,
                        "Sort by ${if (state.sort == TaskSort.Time) "priority" else "time"}",
                        { vm.setSort(if (state.sort == TaskSort.Time) TaskSort.Priority else TaskSort.Time) },
                    )
                    AccountButton()
                },
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TaskFilter.entries.forEach { f -> QuireChip(f.label, state.filter == f, { vm.setFilter(f) }) }
        }
        if (state.filter != TaskFilter.Completed) {
            QuireTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = stringResource(R.string.tasks_add_placeholder) + " — try \"Pay rent every 5th 10am\"",
                leadingIcon = QuireIcons.Add,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onImeAction = { vm.quickAdd(input); input = "" },
                modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp),
            )
        }
        when {
            state.loading -> repeat(4) { SkeletonTaskRow() }
            state.sections.isEmpty() -> EmptyState(
                icon = QuireIcons.Tasks,
                title = when (state.filter) {
                    TaskFilter.Today -> "Nothing due today"
                    TaskFilter.Upcoming -> "Nothing coming up"
                    TaskFilter.Unscheduled -> "Everything has a date"
                    TaskFilter.Completed -> "No completed tasks yet"
                    TaskFilter.All -> stringResource(R.string.tasks_empty_title)
                },
                body = if (state.filter == TaskFilter.All) stringResource(R.string.tasks_empty_body) else "Enjoy the calm.",
            )
            else -> LazyColumn(Modifier.fillMaxSize()) {
                state.sections.forEach { (group, items) ->
                    item(key = "h-$group") {
                        SectionHeader(group.title(), count = items.size, tone = if (group == TaskGroup.Overdue) QuireTheme.colors.overdue else QuireTheme.colors.textSecondary)
                    }
                    items(items, key = { it.id }) { task ->
                        SwipeableTask(
                            task, state.today, group == TaskGroup.Overdue, task.id in state.selection,
                            onDone = { vm.setDone(task.id, it) },
                            onOpen = { if (selecting) vm.toggleSelect(task.id) else navigator.navigate(TaskDetailKey(task.id)) },
                            onLongPress = { vm.toggleSelect(task.id) },
                            onReschedule = { rescheduling = task },
                        )
                    }
                }
                item { Spacer(Modifier.height(96.dp)) }
            }
        }
    }
    rescheduling?.let { t ->
        DatePickerSheet(t.dueDate, state.today, { vm.reschedule(t.id, it); rescheduling = null }, { rescheduling = null })
    }
    if (bulkDate) DatePickerSheet(null, state.today, { vm.dateSelected(it); bulkDate = false }, { bulkDate = false })
    if (bulkMove || listPicker) {
        ListPickerSheet(
            lists = state.lists.map { it.id to it.name },
            selected = if (listPicker) state.listId else null,
            noneLabel = if (listPicker) "All lists" else "No list",
            onPick = { id -> if (bulkMove) vm.moveSelected(id) else vm.setList(id); bulkMove = false; listPicker = false },
            onDismiss = { bulkMove = false; listPicker = false },
        )
    }
}

@Composable
internal fun ListPickerSheet(
    lists: List<Pair<String, String>>,
    selected: String?,
    noneLabel: String,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
    onCreate: ((String) -> Unit)? = null,
) {
    var name by remember { mutableStateOf("") }
    QuireBottomSheet(onDismiss) {
        Text("Lists", style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        SettingRow(noneLabel, icon = QuireIcons.Inbox, onClick = { onPick(null) }, trailing = { if (selected == null) QuireIconImage(QuireIcons.Check, null, tint = QuireTheme.colors.accent) })
        lists.forEach { (id, n) ->
            SettingRow(n, icon = QuireIcons.List, onClick = { onPick(id) }, trailing = { if (selected == id) QuireIconImage(QuireIcons.Check, null, tint = QuireTheme.colors.accent) })
        }
        if (onCreate != null) {
            fun addList() { if (name.isNotBlank()) { onCreate(name.trim()); name = "" } }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuireTextField(
                    name, { name = it }, Modifier.weight(1f), placeholder = "New list",
                    leadingIcon = QuireIcons.Add, onImeAction = ::addList,
                )
                QuireButton("Create", ::addList, variant = ButtonVariant.Secondary, enabled = name.isNotBlank())
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SwipeableTask(
    task: Task,
    today: LocalDate,
    overdue: Boolean,
    selected: Boolean,
    onDone: (Boolean) -> Unit,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onReschedule: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val swipe = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = {
            val toRight = swipe.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Row(
                Modifier.fillMaxSize().background(QuireTheme.colors.surface2).padding(horizontal = 24.dp),
                horizontalArrangement = if (toRight) Arrangement.Start else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QuireIconImage(if (toRight) QuireIcons.Check else QuireIcons.Calendar, null, tint = QuireTheme.colors.textSecondary)
                Spacer(Modifier.padding(4.dp))
                Text(if (toRight) (if (task.isDone) "Reopen" else "Complete") else "Reschedule", style = QuireTheme.typography.labelLarge, color = QuireTheme.colors.textSecondary)
            }
        },
        onDismiss = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> onDone(!task.isDone)
                SwipeToDismissBoxValue.EndToStart -> onReschedule()
                else -> Unit
            }
            scope.launch { swipe.reset() }
        },
    ) {
        Box(Modifier.background(QuireTheme.colors.background)) {
            TaskRow(
                title = task.title,
                done = task.isDone,
                onDoneChange = onDone,
                onClick = onOpen,
                priority = task.priority.toUi(),
                meta = TaskMeta(
                    timeLabel = Format.due(task.dueDate, task.dueTime, today),
                    listName = task.listName,
                    repeats = task.recurrence != null,
                    hasReminder = task.hasReminder,
                    subtasks = if (task.subtaskTotal > 0) "${task.subtaskDone}/${task.subtaskTotal}" else null,
                ),
                overdue = overdue,
                selected = selected,
                onLongClick = onLongPress,
            )
        }
    }
}
