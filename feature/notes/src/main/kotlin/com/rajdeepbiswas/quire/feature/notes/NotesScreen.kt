package com.rajdeepbiswas.quire.feature.notes

import com.rajdeepbiswas.quire.core.ui.AccountButton
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.QuickCaptureButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSnackbarHost
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.Note
import com.rajdeepbiswas.quire.core.navigation.CreateKey
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.NoteEditorKey
import com.rajdeepbiswas.quire.core.ui.relativeAgo
import kotlinx.coroutines.launch

@Composable
fun NotesRoute(viewModel: NotesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) { viewModel.created.collect { navigator.navigate(NoteEditorKey(it)) } }
    Box(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
        Column(Modifier.fillMaxSize()) {
            QuireTopBar(stringResource(R.string.notes_title), large = true, actions = { AccountButton() })
            QuireTextField(
                state.query, viewModel::setQuery, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp),
                placeholder = "Search notes", leadingIcon = QuireIcons.Search,
            )
            if (!state.loading && state.pinned.isEmpty() && state.others.isEmpty()) {
                EmptyState(
                    QuireIcons.Notes,
                    if (state.query.isBlank()) stringResource(R.string.notes_empty_title) else "No matching notes",
                    if (state.query.isBlank()) "Write anything. Type / for blocks and @ to link a task or event." else "Try another word.",
                    actionLabel = if (state.query.isBlank()) "New note" else null,
                    onAction = { navigator.navigate(CreateKey("note")) },
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    if (state.pinned.isNotEmpty()) {
                        item { SectionHeader("Pinned", count = state.pinned.size) }
                        items(state.pinned, key = { it.id }) { n -> NoteRow(n, state.nowMillis, { navigator.navigate(NoteEditorKey(n.id)) }, { viewModel.togglePin(n) }, { del(viewModel, n, snackbar, scope) }) }
                    }
                    if (state.others.isNotEmpty()) {
                        item { SectionHeader(if (state.pinned.isEmpty()) "All notes" else "Others", count = state.others.size) }
                        items(state.others, key = { it.id }) { n -> NoteRow(n, state.nowMillis, { navigator.navigate(NoteEditorKey(n.id)) }, { viewModel.togglePin(n) }, { del(viewModel, n, snackbar, scope) }) }
                    }
                    item { Spacer(Modifier.height(96.dp)) }
                }
            }
        }
        QuickCaptureButton({ navigator.navigate(CreateKey("note")) }, Modifier.align(Alignment.BottomEnd).padding(20.dp), description = "New note")
        QuireSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
}

private fun del(vm: NotesViewModel, n: Note, snackbar: SnackbarHostState, scope: kotlinx.coroutines.CoroutineScope) {
    vm.delete(n)
    scope.launch {
        snackbar.currentSnackbarData?.dismiss()
        if (snackbar.showSnackbar("Note deleted", "Undo") == SnackbarResult.ActionPerformed) vm.restore(n.id)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteRow(note: Note, nowMillis: Long, onOpen: () -> Unit, onPin: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val preview = note.blocks.firstOrNull { it.text.isNotBlank() }?.text
    Box {
        Column(
            Modifier.fillMaxWidth().combinedClickable(onLongClickLabel = "Options", onLongClick = { menu = true }, onClick = onOpen)
                .padding(horizontal = QuireTheme.spacing.screen, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(note.title.ifBlank { "Untitled" }, style = QuireTheme.typography.titleSmall, color = QuireTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (note.blocks.any { it.ref != null }) QuireIconImage(QuireIcons.Link, "Linked", tint = QuireTheme.colors.textTertiary, size = 14.dp)
            }
            preview?.let { Text(it, style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            val refNow = if (nowMillis > 0L) nowMillis else note.updatedAt.toEpochMilli()
            Text("Edited " + relativeAgo(note.updatedAt.toEpochMilli(), refNow), style = QuireTheme.typography.labelSmall, color = QuireTheme.colors.textTertiary)
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem({ Text(if (note.pinned) "Unpin" else "Pin") }, { menu = false; onPin() })
            DropdownMenuItem({ Text("Delete") }, { menu = false; onDelete() })
        }
    }
}
