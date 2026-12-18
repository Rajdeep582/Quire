package com.rajdeepbiswas.quire.feature.diary

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.data.repository.DiaryRepository
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.JournalDateHeader
import com.rajdeepbiswas.quire.core.designsystem.component.PageSurface
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDialog
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.DiaryFont
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.ui.DatePickerSheet
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val MOODS = listOf("😊", "😌", "🥰", "😐", "😔", "😢", "😤", "😴", "🤩", "🙏")

@Composable
fun DiaryEntryRoute(viewModel: DiaryEntryViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    var sheet by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    // SecureWindow() — diary security off (2026-12-09)
    LaunchedEffect(state.closed, state.locked) { if (state.closed || state.locked) navigator.back() }
    if (state.loading || state.locked) return
    val p = state.payload
    val font = fontOf(p.font)
    val bodyStyle = TextStyle(fontFamily = font.family, fontSize = (p.size * font.sizeScale).sp, lineHeight = p.spacing.em, color = QuireTheme.colors.paperText)
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            QuireIconButton(QuireIcons.Back, "Back", { viewModel.saveNow(); navigator.back() })
            Spacer(Modifier.weight(1f))
            if (state.editing) {
                QuireIconButton(QuireIcons.Font, "Font and spacing", { sheet = "font" })
                QuireIconButton(QuireIcons.Smile, "Mood", { sheet = "mood" })
                QuireIconButton(QuireIcons.Calendar, "Change date", { sheet = "date" })
                QuireButton("Done", viewModel::done, Modifier.padding(start = 4.dp))
            } else {
                if (state.id != null) QuireIconButton(QuireIcons.Delete, "Delete entry", { confirmDelete = true })
                QuireIconButton(QuireIcons.Edit, "Edit", viewModel::edit)
            }
        }
        Crossfade(state.id to state.editing, label = "entry") { (shownId, editing) ->
            PageSurface(
                Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp).pointerInput(shownId, editing) {
                    if (!editing) {
                        var total = 0f
                        detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
                            if (total < -120) state.nextId?.let(viewModel::open)
                            if (total > 120) state.prevId?.let(viewModel::open)
                        }) { _, d -> total += d }
                    }
                },
            ) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    JournalDateHeader(state.date, state.nowTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)).takeIf { shownId == null } ?: "${DiaryRepository.countWords(p.body)} words", mood = p.mood)
                    if (state.conflict) Text("Conflicted copy — this version was edited on two devices at once. Keep or delete it.", style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.warning)
                    if (editing) {
                        PaperField(p.title, { t -> viewModel.update { it.copy(title = t) } }, bodyStyle.copy(fontSize = bodyStyle.fontSize * 1.25f), "Title (optional)", true, Modifier.fillMaxWidth())
                        PaperField(p.body, { t -> viewModel.update { it.copy(body = t) } }, bodyStyle, "Dear diary…", false, Modifier.fillMaxWidth().heightIn(min = 480.dp))
                    } else {
                        if (p.title.isNotBlank()) Text(p.title, style = bodyStyle.copy(fontSize = bodyStyle.fontSize * 1.25f))
                        Text(p.body, style = bodyStyle)
                        Spacer(Modifier.height(24.dp))
                        Text(
                            listOfNotNull(state.prevId?.let { "← older" }, state.nextId?.let { "newer →" }).joinToString("   ·   "),
                            style = QuireTheme.typography.labelSmall, color = QuireTheme.colors.paperTextSecondary,
                        )
                    }
                }
            }
        }
    }
    when (sheet) {
        "font" -> QuireBottomSheet({ sheet = null }) {
            Text("Writing style", style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            DiaryFont.entries.forEach { f ->
                Row(
                    Modifier.fillMaxWidth().clickable { viewModel.update { it.copy(font = f.name) } }
                        .background(if (f.name == p.font) QuireTheme.colors.surface2 else QuireTheme.colors.surface1).padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Text(f.label, style = QuireTheme.typography.labelMedium, color = QuireTheme.colors.textSecondary, modifier = Modifier.weight(0.35f))
                    Text("The quiet hours", style = TextStyle(fontFamily = f.family, fontSize = (18 * f.sizeScale).sp), color = QuireTheme.colors.textPrimary, modifier = Modifier.weight(0.65f))
                }
            }
            LabeledSlider("Size", p.size, 14f..26f) { v -> viewModel.update { it.copy(size = v) } }
            LabeledSlider("Line spacing", p.spacing, 1.2f..2.2f) { v -> viewModel.update { it.copy(spacing = v) } }
            QuireButton("Set as default", { viewModel.setDefaultStyle(); sheet = null }, Modifier.fillMaxWidth().padding(20.dp), variant = ButtonVariant.Secondary)
        }
        "mood" -> QuireBottomSheet({ sheet = null }) {
            Text("Mood", style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MOODS.forEach { m ->
                    Text(
                        m, fontSize = 30.sp,
                        modifier = Modifier.background(if (p.mood == m) QuireTheme.colors.surface3 else QuireTheme.colors.surface1, QuireTheme.shapes.md)
                            .clickable { viewModel.update { it.copy(mood = if (it.mood == m) null else m) }; sheet = null }.padding(10.dp),
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
        }
        "date" -> DatePickerSheet(state.date, state.today, { d -> d?.let(viewModel::setDate); sheet = null }, { sheet = null }, allowClear = false)
    }
    if (confirmDelete) {
        QuireDialog("Delete entry?", "This removes it from all your devices.", "Delete", { confirmDelete = false; viewModel.delete() }, { confirmDelete = false }, destructive = true)
    }
}

@Composable
private fun PaperField(value: String, onChange: (String) -> Unit, style: TextStyle, placeholder: String, singleLine: Boolean, modifier: Modifier = Modifier) {
    BasicTextField(
        value, onChange, modifier, textStyle = style, singleLine = singleLine, cursorBrush = SolidColor(QuireTheme.colors.paperText),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { inner -> if (value.isEmpty()) Text(placeholder, style = style.copy(color = QuireTheme.colors.paperTextSecondary)); inner() },
    )
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
        Text("$label · ${"%.1f".format(value)}", style = QuireTheme.typography.labelMedium, color = QuireTheme.colors.textSecondary)
        Slider(value, onChange, valueRange = range, colors = SliderDefaults.colors(thumbColor = QuireTheme.colors.accent, activeTrackColor = QuireTheme.colors.accent))
    }
}
