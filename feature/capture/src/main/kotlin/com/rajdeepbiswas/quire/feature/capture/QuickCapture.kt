@file:OptIn(ExperimentalLayoutApi::class)

package com.rajdeepbiswas.quire.feature.capture

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.data.repository.AiRepository
import com.rajdeepbiswas.quire.core.data.repository.CaptureRepository
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.domain.QuickCaptureParser
import com.rajdeepbiswas.quire.core.domain.Recurrence
import com.rajdeepbiswas.quire.core.model.TaskPriority
import com.rajdeepbiswas.quire.core.navigation.CaptureKind
import com.rajdeepbiswas.quire.core.ui.Format
import com.rajdeepbiswas.quire.core.ui.toUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class CaptureType(val label: String) { Task("Task"), Event("Event"), Note("Note"), Reminder("Reminder") }

data class CaptureUiState(
    val text: String = "",
    val type: CaptureType = CaptureType.Task,
    val typeLocked: Boolean = false,
    val parsed: QuickCaptureParser.Result? = null,
    val removed: Set<String> = emptySet(),
    val aiUsed: Boolean = false,
    val saving: Boolean = false,
    val done: Boolean = false,
    val today: LocalDate = LocalDate.now(),
) {
    /** Parsed result minus chips the user removed. */
    val effective: QuickCaptureParser.Result? get() = parsed?.let { p ->
        p.copy(
            date = p.date.takeUnless { "date" in removed },
            time = p.time.takeUnless { "time" in removed },
            endTime = p.endTime.takeUnless { "time" in removed },
            rrule = p.rrule.takeUnless { "repeat" in removed },
            reminderOffsetsMin = if ("reminder" in removed) emptyList() else p.reminderOffsetsMin,
            priority = if ("priority" in removed) TaskPriority.None else p.priority,
            list = p.list.takeUnless { "list" in removed },
        )
    }
}

@HiltViewModel
class CaptureViewModel @Inject constructor(private val capture: CaptureRepository, private val ai: AiRepository) : ViewModel() {
    private val _state = MutableStateFlow(CaptureUiState(today = capture.today()))
    val state: StateFlow<CaptureUiState> = _state.asStateFlow()

    fun start(text: String, kind: CaptureKind) {
        val type = when (kind) {
            CaptureKind.Task -> CaptureType.Task
            CaptureKind.Event -> CaptureType.Event
            CaptureKind.Note -> CaptureType.Note
            CaptureKind.Auto -> CaptureType.Task
        }
        _state.value = CaptureUiState(today = capture.today(), type = type, typeLocked = kind != CaptureKind.Auto)
        setText(text)
    }

    fun setText(t: String) = _state.update { s ->
        val p = if (t.isBlank()) null else capture.parse(t)
        val auto = when {
            s.typeLocked || p == null -> s.type
            p.kind == QuickCaptureParser.Kind.Event -> CaptureType.Event
            p.reminderOffsetsMin.isNotEmpty() && s.type == CaptureType.Task -> CaptureType.Reminder
            s.type == CaptureType.Event || s.type == CaptureType.Reminder -> CaptureType.Task
            else -> s.type
        }
        s.copy(text = t, parsed = p, type = auto, aiUsed = false)
    }

    fun setType(t: CaptureType) = _state.update { it.copy(type = t, typeLocked = true) }
    fun remove(chip: String) = _state.update { it.copy(removed = it.removed + chip) }

    fun save() {
        val s = _state.value
        if (s.text.isBlank() || s.saving) return
        _state.update { it.copy(saving = true) }
        viewModelScope.launch {
            var p = s.effective ?: capture.parse(s.text)
            if (p.confidence < 0.6 && s.type != CaptureType.Note && !s.aiUsed) {
                // AI output is only a preview (docs/04-ai.md §2): show its chips, save on the next tap.
                val suggestion = ai.parseCapture(s.text, s.today)
                if (suggestion != null) {
                    _state.update {
                        it.copy(
                            parsed = suggestion, removed = emptySet(), aiUsed = true, saving = false,
                            type = if (it.typeLocked) it.type else if (suggestion.kind == QuickCaptureParser.Kind.Event) CaptureType.Event else it.type,
                        )
                    }
                    return@launch
                }
            }
            val kind = when (s.type) {
                CaptureType.Event -> CaptureRepository.Kind.Event
                CaptureType.Note -> CaptureRepository.Kind.Note
                else -> CaptureRepository.Kind.Task
            }
            if (s.type == CaptureType.Reminder && p.reminderOffsetsMin.isEmpty()) {
                p = p.copy(reminderOffsetsMin = listOf(0), date = p.date ?: s.today)
            }
            capture.save(p, kind, s.text)
            _state.update { it.copy(saving = false, done = true) }
        }
    }
}

/** Universal quick-capture sheet (docs/03-screens.md §15). */
@Composable
fun QuickCaptureSheet(initialText: String, kind: CaptureKind, onClose: () -> Unit, viewModel: CaptureViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    LaunchedEffect(initialText, kind) {
        viewModel.start(initialText, kind)
        // The sheet animates in; focus once its field is attached so typing never lands on the screen behind.
        repeat(10) { kotlinx.coroutines.delay(60); if (runCatching { focus.requestFocus() }.isSuccess) return@LaunchedEffect }
    }
    LaunchedEffect(state.done) { if (state.done) onClose() }
    QuireBottomSheet(onClose, Modifier.imePadding()) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CaptureType.entries.forEach { t -> QuireChip(t.label, state.type == t, { viewModel.setType(t) }) }
        }
        QuireTextField(
            state.text, viewModel::setText, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).focusRequester(focus),
            placeholder = "Add a task, event, note…", singleLine = false, onImeAction = viewModel::save,
        )
        val p = state.effective
        if (p != null && state.type != CaptureType.Note) {
            FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                p.date?.let { ParsedChip(Format.day(it, state.today), QuireIcons.Calendar) { viewModel.remove("date") } }
                p.time?.let { ParsedChip(Format.time(it) + (p.endTime?.let { e -> "–" + Format.time(e) } ?: ""), QuireIcons.Clock) { viewModel.remove("time") } }
                p.rrule?.let { ParsedChip(Recurrence.describe(it), QuireIcons.Repeat) { viewModel.remove("repeat") } }
                if (p.reminderOffsetsMin.isNotEmpty()) ParsedChip(Format.offsets(p.reminderOffsetsMin), QuireIcons.Bell) { viewModel.remove("reminder") }
                p.list?.let { ParsedChip("#$it", QuireIcons.List) { viewModel.remove("list") } }
                if (p.priority != TaskPriority.None) ParsedChip(p.priority.toUi().label, QuireIcons.Flag) { viewModel.remove("priority") }
            }
            if (p.confidence < 0.6) {
                Text(
                    "Not sure about the date — tap a chip to remove it, or edit details after saving.",
                    style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            if (state.aiUsed) Text("AI suggestion — check the chips, then Save", style = QuireTheme.typography.labelSmall, color = QuireTheme.colors.accent)
            Spacer(Modifier.weight(1f))
            QuireButton("Save", viewModel::save, enabled = state.text.isNotBlank(), loading = state.saving)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ParsedChip(label: String, icon: com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcon, onRemove: () -> Unit) {
    QuireChip("$label  ✕", true, onRemove, leadingIcon = icon)
}
