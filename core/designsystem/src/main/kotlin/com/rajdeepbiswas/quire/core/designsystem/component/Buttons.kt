package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcon
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

enum class ButtonVariant { Primary, Secondary, Ghost, Destructive }

/**
 * Quire button. States: default, pressed (scale 0.98 + ripple), focused (accent ring),
 * disabled (disabled tokens), loading (spinner replaces icon, click ignored).
 */
@Composable
fun QuireButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: QuireIcon? = null,
) {
    val c = QuireTheme.colors
    val (bg, fg, border) = when (variant) {
        ButtonVariant.Primary -> Triple(c.inverseSurface, c.onInverseSurface, null)
        ButtonVariant.Secondary -> Triple(c.surface2, c.textPrimary, null)
        ButtonVariant.Ghost -> Triple(c.background, c.textPrimary, BorderStroke(1.dp, c.outline))
        ButtonVariant.Destructive -> Triple(c.danger, c.onDanger, null)
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.98f else 1f, QuireTheme.motion.responsive(), label = "btnScale")
    val active = enabled && !loading
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 64.dp)
            .height(48.dp)
            .scale(scale)
            .depth(QuireTheme.shapes.sm, if (variant == ButtonVariant.Ghost) Depth.Low else Depth.Raised, pressed, enabled)
            .clip(QuireTheme.shapes.sm)
            .background(if (enabled) bg else c.surface2)
            .then(if (border != null) Modifier.border(border, QuireTheme.shapes.sm) else Modifier)
            .focusRing(QuireTheme.shapes.sm)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = fg),
                enabled = active,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val contentColor = if (enabled) fg else c.textDisabled
            when {
                loading -> CircularProgressIndicator(color = contentColor, strokeWidth = 1.6.dp, modifier = Modifier.size(16.dp))
                leadingIcon != null -> QuireIconImage(leadingIcon, null, tint = contentColor, size = 18.dp)
            }
            Text(
                text = text,
                style = QuireTheme.typography.labelLarge,
                color = contentColor,
                modifier = Modifier.alpha(if (loading) 0.7f else 1f),
            )
        }
    }
}

/** 48 dp touch target, 20 dp glyph. */
@Composable
fun QuireIconButton(
    icon: QuireIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = QuireTheme.colors.textSecondary,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(QuireTheme.shapes.full)
            .focusRing(QuireTheme.shapes.full)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        QuireIconImage(icon, contentDescription, tint = if (enabled) tint else QuireTheme.colors.textDisabled)
    }
}

/** Global quick-capture entry point. */
@Composable
fun QuickCaptureButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    /** What TalkBack reads, e.g. "New task" (the + does different things per screen). */
    description: String = "Create",
) {
    val c = QuireTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, QuireTheme.motion.responsive(), label = "fabScale")
    Row(
        modifier = modifier
            .height(56.dp)
            .defaultMinSize(minWidth = 56.dp)
            .scale(scale)
            .depth(QuireTheme.shapes.lg, Depth.High, pressed)
            .clip(QuireTheme.shapes.lg)
            .background(c.inverseSurface)
            .focusRing(QuireTheme.shapes.lg)
            .clickable(interaction, ripple(color = c.onInverseSurface), role = Role.Button, onClickLabel = description, onClick = onClick)
            .padding(horizontal = if (label == null) 16.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        QuireIconImage(QuireIcons.Add, if (label == null) description else null, tint = c.onInverseSurface, size = 22.dp)
        if (label != null) Text(label, style = QuireTheme.typography.labelLarge, color = c.onInverseSurface)
    }
}
