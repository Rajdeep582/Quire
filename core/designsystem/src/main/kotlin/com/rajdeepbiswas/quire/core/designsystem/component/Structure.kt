package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcon
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireElevation
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    tone: Color = QuireTheme.colors.textSecondary,
    expanded: Boolean? = null,
    onToggle: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val c = QuireTheme.colors
    val rotation by animateFloatAsState(if (expanded == false) -90f else 0f, QuireTheme.motion.standard(), label = "chev")
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .then(if (onToggle != null) Modifier.clickable(onClick = onToggle) else Modifier)
            .padding(horizontal = QuireTheme.spacing.screen)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title.uppercase(), style = QuireTheme.typography.overline, color = tone)
        if (count != null) Text("$count", style = QuireTheme.typography.labelMedium, color = c.textTertiary)
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
        if (expanded != null) {
            QuireIconImage(QuireIcons.ChevronDown, if (expanded) "Collapse" else "Expand", tint = c.textTertiary, size = 16.dp, modifier = Modifier.rotate(rotation))
        }
    }
}

@Composable
fun QuireCard(
    modifier: Modifier = Modifier,
    elevation: QuireElevation = QuireElevation.Level1,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = QuireTheme.colors
    val bg = when (elevation) {
        QuireElevation.Level0 -> c.background
        QuireElevation.Level1 -> c.surface1
        QuireElevation.Level2 -> c.surface2
        QuireElevation.Level3 -> c.surface3
    }
    Column(
        modifier
            .clip(QuireTheme.shapes.lg)
            .background(bg)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun QuireDivider(modifier: Modifier = Modifier, inset: Dp = 0.dp) {
    Box(modifier.padding(start = inset).fillMaxWidth().height(1.dp).background(QuireTheme.colors.outline))
}

/** Designed empty state: calm glyph, serif title, one sentence, optional single action. */
@Composable
fun EmptyState(
    icon: QuireIcon,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = QuireTheme.colors
    Column(
        modifier.fillMaxWidth().padding(horizontal = 40.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(56.dp).clip(QuireTheme.shapes.full).background(c.surface2), contentAlignment = Alignment.Center) {
            QuireIconImage(icon, null, tint = c.textSecondary, size = 24.dp)
        }
        Spacer(Modifier.height(4.dp))
        Text(title, style = QuireTheme.typography.headlineMedium, color = c.textPrimary, textAlign = TextAlign.Center)
        Text(body, style = QuireTheme.typography.bodyMedium, color = c.textSecondary, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            QuireButton(actionLabel, onAction, variant = ButtonVariant.Secondary)
        }
    }
}

@Composable
fun ErrorState(
    title: String,
    body: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    offline: Boolean = false,
) {
    val c = QuireTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(QuireTheme.shapes.md)
            .background(c.surface1)
            .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        QuireIconImage(if (offline) QuireIcons.CloudOff else QuireIcons.Warning, null, tint = if (offline) c.textSecondary else c.warning)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = QuireTheme.typography.titleSmall, color = c.textPrimary)
            Text(body, style = QuireTheme.typography.bodySmall, color = c.textSecondary)
        }
        QuireButton("Retry", onRetry, variant = ButtonVariant.Ghost)
    }
}

/** Calm pulse skeleton (no shimmer sweep). Static when animations are removed. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, width: Dp? = null, height: Dp = 14.dp) {
    val c = QuireTheme.colors
    val reduced = QuireTheme.motion.reduced
    val alpha = if (reduced) {
        0.7f
    } else {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val a by transition.animateFloat(0.45f, 0.9f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "skeletonAlpha")
        a
    }
    Box(
        modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .height(height)
            .clip(QuireTheme.shapes.xs)
            .alpha(alpha)
            .background(c.surface3),
    )
}

@Composable
fun SkeletonTaskRow(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(56.dp).padding(horizontal = QuireTheme.spacing.screen),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkeletonBlock(Modifier.clip(QuireTheme.shapes.full), width = 22.dp, height = 22.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SkeletonBlock(height = 12.dp, modifier = Modifier.fillMaxWidth(0.7f))
            SkeletonBlock(height = 10.dp, width = 90.dp)
        }
    }
}
