package com.rajdeepbiswas.quire.feature.tasks

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSnackbarHost
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SkeletonTaskRow
import com.rajdeepbiswas.quire.core.designsystem.component.TaskRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.Task
import com.rajdeepbiswas.quire.core.ui.toUi

@Composable
fun TasksRoute(viewModel: TasksViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val deletedMsg = stringResource(R.string.tasks_deleted)
    val completedMsg = stringResource(R.string.tasks_completed_snack)
    val undo = stringResource(R.string.tasks_undo)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            snackbar.currentSnackbarData?.dismiss()
            when (effect) {
                is TasksEffect.Deleted ->
                    if (snackbar.showSnackbar(deletedMsg, undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                        viewModel.undoDelete(effect.id)
                    }
                is TasksEffect.Completed ->
                    if (snackbar.showSnackbar(completedMsg, undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) {
                        viewModel.undoComplete(effect.id)
                    }
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
        TasksScreen(state, viewModel::add, viewModel::setDone, viewModel::rename, viewModel::delete)
        QuireSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}

@Composable
fun TasksScreen(
    state: TasksUiState,
    onAdd: (String) -> Unit,
    onDone: (String, Boolean) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<Task?>(null) }
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
        QuireTopBar(stringResource(R.string.tasks_title), large = true)
        QuireTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = stringResource(R.string.tasks_add_placeholder),
            leadingIcon = QuireIcons.Add,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            onImeAction = {
                onAdd(input)
                input = ""
            },
            modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp),
        )
        when {
            state.loading -> repeat(4) { SkeletonTaskRow() }
            state.open.isEmpty() && state.done.isEmpty() -> EmptyState(
                icon = QuireIcons.Tasks,
                title = stringResource(R.string.tasks_empty_title),
                body = stringResource(R.string.tasks_empty_body),
            )
            else -> LazyColumn(Modifier.fillMaxSize()) {
                if (state.open.isNotEmpty()) {
                    item(key = "h-open") { SectionHeader(stringResource(R.string.tasks_open), count = state.open.size) }
                    items(state.open, key = { it.id }) { task -> TaskItem(task, onDone) { editing = task } }
                }
                if (state.done.isNotEmpty()) {
                    item(key = "h-done") { SectionHeader(stringResource(R.string.tasks_completed), count = state.done.size) }
                    items(state.done, key = { it.id }) { task -> TaskItem(task, onDone) { editing = task } }
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
        }
    }
    editing?.let { task ->
        EditTaskSheet(
            task = task,
            onDismiss = { editing = null },
            onSave = { onRename(task.id, it); editing = null },
            onDelete = { onDelete(task.id); editing = null },
        )
    }
}

@Composable
private fun TaskItem(task: Task, onDone: (String, Boolean) -> Unit, onClick: () -> Unit) {
    TaskRow(
        title = task.title,
        done = task.isDone,
        onDoneChange = { onDone(task.id, it) },
        onClick = onClick,
        priority = task.priority.toUi(),
    )
}

@Composable
private fun EditTaskSheet(task: Task, onDismiss: () -> Unit, onSave: (String) -> Unit, onDelete: () -> Unit) {
    var title by rememberSaveable(task.id) { mutableStateOf(task.title) }
    QuireBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.tasks_edit_title), style = QuireTheme.typography.titleLarge, color = QuireTheme.colors.textPrimary)
            QuireTextField(title, { title = it }, label = stringResource(R.string.tasks_field_title), singleLine = false)
            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                QuireButton(stringResource(R.string.tasks_delete), onDelete, variant = ButtonVariant.Ghost, leadingIcon = QuireIcons.Delete)
                QuireButton(stringResource(R.string.tasks_save), { onSave(title) }, enabled = title.isNotBlank())
            }
        }
    }
}
