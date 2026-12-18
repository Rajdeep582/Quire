package com.rajdeepbiswas.quire.feature.notes

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.designsystem.component.CompletionCheck
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDivider
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.NoteBlock
import com.rajdeepbiswas.quire.core.model.NoteBlock.Type
import com.rajdeepbiswas.quire.core.model.SearchResult
import com.rajdeepbiswas.quire.core.navigation.EventDetailKey
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.TaskDetailKey

private val TYPE_LABELS = listOf(
    Type.Paragraph to "Text", Type.Heading1 to "Heading 1", Type.Heading2 to "Heading 2", Type.Heading3 to "Heading 3",
    Type.Bullet to "Bulleted list", Type.Numbered to "Numbered list", Type.Checklist to "Checklist", Type.Quote to "Quote",
    Type.Divider to "Divider", Type.Code to "Code",
)

private val CONTINUES = setOf(Type.Bullet, Type.Numbered, Type.Checklist)

/** Block editor (docs/03-screens.md §10): Enter splits, Backspace merges, "/" block menu, "@" mention. */
@Composable
fun NoteEditorRoute(viewModel: NoteEditorViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    var slashFor by remember { mutableStateOf<String?>(null) }
    var mentionFor by remember { mutableStateOf<String?>(null) }
    var focusedId by remember { mutableStateOf<String?>(null) }
    var pendingFocus by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val requesters = remember { mutableStateMapOf<String, FocusRequester>() }
    val blocks = state.blocks

    fun replace(list: List<NoteBlock>) = viewModel.setBlocks(list)

    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background).imePadding()) {
        QuireTopBar(
            "",
            navigation = { QuireIconButton(QuireIcons.Back, "Back", navigator::back) },
            actions = {
                if (!state.loading && !state.missing) {
                    Text(if (state.saved) "Saved" else "Saving…", style = QuireTheme.typography.labelSmall, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(end = 8.dp))
                    QuireIconButton(QuireIcons.Pin, if (state.pinned) "Unpin" else "Pin", viewModel::togglePin, tint = if (state.pinned) QuireTheme.colors.accent else QuireTheme.colors.textSecondary)
                    QuireIconButton(QuireIcons.Delete, "Delete note", { viewModel.delete(); navigator.back() })
                }
            },
        )
        if (state.loading) return@Column
        if (state.missing) {
            EmptyState(QuireIcons.Notes, "Note not found", "It may have been deleted on another device.", actionLabel = "Back", onAction = navigator::back)
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = QuireTheme.spacing.screen)) {
            var title by remember { mutableStateOf(state.title) }
            BasicTextField(
                title, { title = it.replace("\n", ""); viewModel.setTitle(title) },
                textStyle = QuireTheme.typography.headlineLarge.copy(color = QuireTheme.colors.textPrimary),
                cursorBrush = SolidColor(QuireTheme.colors.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                decorationBox = { inner -> if (title.isEmpty()) Text("Untitled", style = QuireTheme.typography.headlineLarge, color = QuireTheme.colors.textTertiary); inner() },
            )
            var number = 0
            blocks.forEachIndexed { index, block ->
                number = if (block.type == Type.Numbered) number + 1 else 0
                // Held in the remembered `requesters` map (keyed by block id), so it survives recomposition.
                @SuppressLint("RememberInComposition")
                val requester = requesters.getOrPut(block.id) { FocusRequester() }
                BlockView(
                    block = block,
                    number = number,
                    requester = requester,
                    focusAt = pendingFocus?.takeIf { it.first == block.id }?.second,
                    onFocused = { focusedId = block.id; pendingFocus = null },
                    onText = { text ->
                        val allowRich = block.type != Type.Code
                        val isMention = allowRich && text.endsWith("@") && text.length > block.text.length &&
                            (text.length == 1 || text[text.length - 2].isWhitespace())
                        when {
                            allowRich && text == "/" -> { slashFor = block.id; replace(blocks.map { if (it.id == block.id) it.copy(text = "") else it }) }
                            isMention -> {
                                mentionFor = block.id; viewModel.searchMentions("")
                                replace(blocks.map { if (it.id == block.id) it.copy(text = text.dropLast(1)) else it })
                            }
                            else -> replace(blocks.map { if (it.id == block.id) it.copy(text = text) else it })
                        }
                    },
                    onEnter = { before, after ->
                        val continueType = if (block.type in CONTINUES && before.isNotEmpty()) block.type else Type.Paragraph
                        if (block.type in CONTINUES && before.isEmpty() && after.isEmpty()) {
                            replace(blocks.map { if (it.id == block.id) it.copy(type = Type.Paragraph) else it })
                        } else {
                            val next = NoteBlock(Ids.newId(), continueType, after)
                            replace(blocks.toMutableList().apply { set(index, block.copy(text = before)); add(index + 1, next) })
                            pendingFocus = next.id to 0
                        }
                    },
                    onBackspaceAtStart = {
                        when {
                            block.type != Type.Paragraph && block.type != Type.Divider && block.type != Type.Mention -> replace(blocks.map { if (it.id == block.id) it.copy(type = Type.Paragraph) else it })
                            index > 0 -> {
                                val prev = blocks[index - 1]
                                if (prev.type == Type.Divider || prev.type == Type.Mention) {
                                    replace(blocks.filterIndexed { i, _ -> i != index - 1 })
                                } else {
                                    replace(blocks.toMutableList().apply { set(index - 1, prev.copy(text = prev.text + block.text)); removeAt(index) })
                                    pendingFocus = prev.id to prev.text.length
                                }
                            }
                        }
                    },
                    onToggle = { checked -> replace(blocks.map { if (it.id == block.id) it.copy(checked = checked) else it }) },
                    onOpenRef = { ref ->
                        val (kind, id) = ref.split(":", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
                        navigator.navigate(if (kind == "event") EventDetailKey(id) else TaskDetailKey(id))
                    },
                    onRemove = { replace(blocks.filter { it.id != block.id }) },
                )
            }
            Spacer(
                Modifier.fillMaxWidth().height(160.dp).clickable {
                    val last = blocks.lastOrNull()
                    if (last == null || last.text.isNotEmpty() || last.type != Type.Paragraph) {
                        val b = NoteBlock(Ids.newId(), Type.Paragraph)
                        replace(blocks + b); pendingFocus = b.id to 0
                    } else {
                        pendingFocus = last.id to last.text.length
                    }
                },
            )
        }
        // Block toolbar above the keyboard while editing.
        focusedId?.let { fid ->
            QuireDivider()
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val current = blocks.firstOrNull { it.id == fid }
                listOf(Type.Heading1 to "H1", Type.Heading2 to "H2", Type.Bullet to "•", Type.Numbered to "1.", Type.Checklist to "☐", Type.Quote to "❝", Type.Code to "</>").forEach { (t, label) ->
                    QuireChip(label, current?.type == t, { replace(blocks.map { if (it.id == fid) it.copy(type = if (it.type == t) Type.Paragraph else t) else it }) })
                }
                QuireChip("@ Link", false, { mentionFor = fid; viewModel.searchMentions("") })
                QuireChip("— Divider", false, {
                    val i = blocks.indexOfFirst { it.id == fid }
                    replace(blocks.toMutableList().apply { add(i + 1, NoteBlock(Ids.newId(), Type.Divider)) })
                })
            }
        }
    }

    slashFor?.let { id ->
        QuireBottomSheet({ slashFor = null }) {
            Text("Turn into", style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            TYPE_LABELS.forEach { (t, label) ->
                SettingRow(label, onClick = {
                    if (t == Type.Divider) {
                        val i = blocks.indexOfFirst { it.id == id }
                        val nb = NoteBlock(Ids.newId(), Type.Paragraph)
                        replace(blocks.toMutableList().apply { set(i, NoteBlock(id, Type.Divider)); add(i + 1, nb) }); pendingFocus = nb.id to 0
                    } else {
                        replace(blocks.map { if (it.id == id) it.copy(type = t) else it }); pendingFocus = id to 0
                    }
                    slashFor = null
                })
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    mentionFor?.let { id ->
        var q by remember { mutableStateOf("") }
        QuireBottomSheet({ mentionFor = null }) {
            Text("Link a task or event", style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            QuireTextField(q, { q = it; viewModel.searchMentions(it) }, Modifier.fillMaxWidth().padding(horizontal = 20.dp), placeholder = "Search", leadingIcon = QuireIcons.Search)
            if (q.length >= 2 && state.mentionResults.isEmpty()) {
                Text("No matches", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(20.dp))
            }
            state.mentionResults.forEach { r ->
                SettingRow(r.title, subtitle = r.subtitle, icon = if (r.kind == SearchResult.Kind.Event) QuireIcons.Calendar else QuireIcons.Tasks, onClick = {
                    val i = blocks.indexOfFirst { it.id == id }.coerceAtLeast(0)
                    val ref = (if (r.kind == SearchResult.Kind.Event) "event:" else "task:") + r.id
                    replace(blocks.toMutableList().apply { add((i + 1).coerceAtMost(size), NoteBlock(Ids.newId(), Type.Mention, r.title, ref = ref)) })
                    mentionFor = null
                })
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun BlockView(
    block: NoteBlock,
    number: Int,
    requester: FocusRequester,
    focusAt: Int?,
    onFocused: () -> Unit,
    onText: (String) -> Unit,
    onEnter: (String, String) -> Unit,
    onBackspaceAtStart: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onOpenRef: (String) -> Unit,
    onRemove: () -> Unit,
) {
    val c = QuireTheme.colors
    val t = QuireTheme.typography
    when (block.type) {
        Type.Divider -> { QuireDivider(Modifier.padding(vertical = 12.dp)); return }
        Type.Mention -> {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).background(c.surface1, QuireTheme.shapes.sm).clickable { block.ref?.let(onOpenRef) }.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuireIconImage(if (block.ref?.startsWith("event") == true) QuireIcons.Calendar else QuireIcons.Tasks, null, tint = c.accent, size = 16.dp)
                Text(block.text, style = t.bodyMedium, color = c.textPrimary, modifier = Modifier.weight(1f))
                QuireIconButton(QuireIcons.Close, "Remove link", onRemove, tint = c.textTertiary)
            }
            return
        }
        else -> Unit
    }
    val style: TextStyle = when (block.type) {
        Type.Heading1 -> t.headlineMedium
        Type.Heading2 -> t.titleLarge
        Type.Heading3 -> t.titleMedium
        Type.Quote -> t.reading.copy(color = c.textSecondary)
        Type.Code -> t.bodyMedium.copy(fontFamily = FontFamily.Monospace)
        else -> t.reading
    }.let { if (block.type == Type.Checklist && block.checked) it.copy(textDecoration = TextDecoration.LineThrough, color = c.textTertiary) else it }
    var value by remember(block.id) { mutableStateOf(TextFieldValue(block.text, TextRange(block.text.length))) }
    if (value.text != block.text && !value.text.contains('\n')) value = value.copy(text = block.text, selection = TextRange(minOf(value.selection.start, block.text.length)))
    LaunchedEffect(focusAt) {
        if (focusAt != null) {
            value = value.copy(selection = TextRange(focusAt.coerceIn(0, value.text.length)))
            runCatching { requester.requestFocus() }
        }
    }
    Row(
        Modifier.fillMaxWidth().then(if (block.type == Type.Code) Modifier.background(c.surface1, QuireTheme.shapes.sm).padding(8.dp) else Modifier)
            .padding(vertical = if (block.type == Type.Heading1) 8.dp else 3.dp),
        verticalAlignment = if (block.type == Type.Checklist) Alignment.CenterVertically else Alignment.Top,
    ) {
        when (block.type) {
            Type.Bullet -> Text("•", style = style, color = c.textSecondary, modifier = Modifier.width(20.dp))
            Type.Numbered -> Text("$number.", style = style, color = c.textSecondary, modifier = Modifier.width(28.dp))
            Type.Checklist -> Box(Modifier.padding(end = 4.dp)) { CompletionCheck(block.checked, onToggle) }
            Type.Quote -> Box(Modifier.width(3.dp).height(24.dp).background(c.outlineStrong))
            else -> Unit
        }
        if (block.type == Type.Quote) Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = { nv ->
                val nl = nv.text.indexOf('\n')
                if (nl >= 0 && block.type != Type.Code) {
                    onEnter(nv.text.substring(0, nl), nv.text.substring(nl + 1))
                    value = TextFieldValue(nv.text.substring(0, nl), TextRange(nl))
                } else {
                    value = nv
                    if (nv.text != block.text) onText(nv.text)
                }
            },
            textStyle = style.copy(color = if (style.color == androidx.compose.ui.graphics.Color.Unspecified) c.textPrimary else style.color),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f).focusRequester(requester)
                .onFocusChanged { if (it.isFocused) onFocused() }
                .onPreviewKeyEvent { e ->
                    if (e.key == Key.Backspace && value.selection.collapsed && value.selection.start == 0 && e.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN) {
                        onBackspaceAtStart(); true
                    } else {
                        false
                    }
                },
            decorationBox = { inner ->
                if (value.text.isEmpty() && block.type == Type.Paragraph) Text("Type / for blocks, @ to link", style = style, color = c.textTertiary)
                inner()
            },
        )
    }
}
