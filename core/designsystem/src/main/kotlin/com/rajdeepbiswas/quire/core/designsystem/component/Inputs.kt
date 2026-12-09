package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.BasicText
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcon
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

/** Label above, quiet surface field, accent border on focus, danger border + message on error. */
@Composable
fun QuireTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    leadingIcon: QuireIcon? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    password: Boolean = false,
    onImeAction: (() -> Unit)? = null,
    minLines: Int = 1,
) {
    val c = QuireTheme.colors
    val t = QuireTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val isError = errorText != null
    val borderColor by animateColorAsState(
        when {
            isError -> c.danger
            focused -> c.accent
            else -> c.outlineStrong.copy(alpha = 0.55f)
        },
        QuireTheme.motion.standard(), label = "fieldBorder",
    )
    val borderWidth by animateDpAsState(if (focused || isError) 1.5.dp else 1.dp, QuireTheme.motion.standard(), label = "fieldBorderW")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label != null) Text(label, style = t.labelMedium, color = if (isError) c.danger else c.textSecondary)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else minLines,
            textStyle = t.bodyLarge.copy(color = if (enabled) c.textPrimary else c.textDisabled),
            cursorBrush = SolidColor(c.accent),
            interactionSource = interaction,
            // A field with an action must expose one, or hardware/soft Enter does nothing.
            keyboardOptions = if (onImeAction != null && keyboardOptions.imeAction == androidx.compose.ui.text.input.ImeAction.Default && singleLine) {
                keyboardOptions.copy(imeAction = androidx.compose.ui.text.input.ImeAction.Done)
            } else {
                keyboardOptions
            },
            keyboardActions = if (onImeAction != null) KeyboardActions(onAny = { onImeAction() }) else KeyboardActions.Default,
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { if (isError) error(errorText!!) },
            decorationBox = { inner ->
                Row(
                    Modifier
                        .heightIn(min = 48.dp)
                        .clip(QuireTheme.shapes.sm)
                        .background(c.surface1)
                        .border(borderWidth, borderColor, QuireTheme.shapes.sm)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (leadingIcon != null) QuireIconImage(leadingIcon, null, tint = c.textTertiary, size = 18.dp)
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) {
                            Text(placeholder, style = t.bodyLarge, color = c.textTertiary)
                        }
                        inner()
                    }
                }
            },
        )
        val helper = errorText ?: supportingText
        if (helper != null) Text(helper, style = t.bodySmall, color = if (isError) c.danger else c.textTertiary)
    }
}

/** Calm toggle: inverse track when on. 48 dp touch height. */
@Composable
fun QuireSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = QuireTheme.colors
    val track by animateColorAsState(if (checked) c.inverseSurface else c.surface3, QuireTheme.motion.standard(), label = "track")
    val thumb by animateColorAsState(if (checked) c.onInverseSurface else c.textSecondary, QuireTheme.motion.standard(), label = "thumb")
    val offset by animateDpAsState(if (checked) 20.dp else 0.dp, QuireTheme.motion.responsive(), label = "thumbX")
    Box(
        modifier
            .height(48.dp)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(46.dp)
                .height(26.dp)
                .clip(QuireTheme.shapes.full)
                .background(if (enabled) track else c.surface2)
                .border(1.dp, if (checked) track else c.outlineStrong.copy(alpha = 0.5f), QuireTheme.shapes.full)
                .padding(3.dp),
        ) {
            Box(
                Modifier
                    .offset { IntOffset(offset.roundToPx(), 0) }
                    .size(20.dp)
                    .clip(QuireTheme.shapes.full)
                    .background(if (enabled) thumb else c.textDisabled),
            )
        }
    }
}

/** Segmented control with a sliding indicator (Month / Week / Day, theme mode, etc.). */
@Composable
fun QuireSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = QuireTheme.colors
    BoxWithConstraints(
        modifier
            .height(40.dp)
            .clip(QuireTheme.shapes.sm)
            .background(c.surface2)
            .padding(3.dp),
    ) {
        val segment = maxWidth / options.size
        val indicatorX by animateDpAsState(segment * selectedIndex, QuireTheme.motion.responsive(), label = "segX")
        Box(
            Modifier
                .offset { IntOffset(indicatorX.roundToPx(), 0) }
                .width(segment)
                .fillMaxHeight()
                .depth(RoundedSm, Depth.Low)
                .clip(RoundedSm)
                .background(c.background)
                .border(1.dp, c.outline, RoundedSm),
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedSm)
                        .selectable(selected = i == selectedIndex, role = Role.Tab, onClick = { onSelect(i) }),
                    contentAlignment = Alignment.Center,
                ) {
                    // Never wrap a label ("Notifica-tion"): keep one line and shrink a little if the segment is narrow.
                    val style = QuireTheme.typography.labelLarge
                    BasicText(
                        label,
                        Modifier.padding(horizontal = 4.dp),
                        style = style.copy(color = if (i == selectedIndex) c.textPrimary else c.textTertiary),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
                    )
                }
            }
        }
    }
}

private val RoundedSm = androidx.compose.foundation.shape.RoundedCornerShape(6.dp)

/** Filter / choice chip. Selected = inverse fill (not colour-only: also check icon). */
@Composable
fun QuireChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: QuireIcon? = null,
    enabled: Boolean = true,
    /** False for rows of toggles (weekdays): a check mark would widen the chip and shift its neighbours. */
    showCheck: Boolean = true,
) {
    val c = QuireTheme.colors
    val bg by animateColorAsState(if (selected) c.inverseSurface else c.background, QuireTheme.motion.standard(), label = "chipBg")
    val fg = when {
        !enabled -> c.textDisabled
        selected -> c.onInverseSurface
        else -> c.textSecondary
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .height(34.dp)
                .depth(QuireTheme.shapes.full, if (selected) Depth.Raised else Depth.Low, pressed, enabled)
                .clip(QuireTheme.shapes.full)
                .background(bg)
                .border(1.dp, if (selected) bg else c.outline, QuireTheme.shapes.full)
                .selectable(selected = selected, interactionSource = interaction, indication = androidx.compose.material3.ripple(), enabled = enabled, role = Role.Checkbox, onClick = onClick)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val icon = if (selected && showCheck && leadingIcon == null) com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons.Check else leadingIcon
            if (icon != null) QuireIconImage(icon, null, tint = fg, size = 16.dp)
            Text(label, style = QuireTheme.typography.labelLarge, color = fg)
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: QuireIcon? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val c = QuireTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = QuireTheme.spacing.screen, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (icon != null) QuireIconImage(icon, null, tint = c.textSecondary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = QuireTheme.typography.bodyLarge, color = c.textPrimary)
            if (subtitle != null) Text(subtitle, style = QuireTheme.typography.bodySmall, color = c.textTertiary)
        }
        trailing?.invoke()
    }
}
