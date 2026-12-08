package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcon
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

data class NavDestination(val label: String, val icon: QuireIcon)

/** Bottom navigation (≤5 destinations). Selected = soft pill + primary label. */
@Composable
fun QuireNavBar(
    destinations: List<NavDestination>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = QuireTheme.colors
    Column(modifier.fillMaxWidth().background(c.background)) {
        QuireDivider()
        Row(
            Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 8.dp).selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEachIndexed { i, d ->
                val selected = i == selectedIndex
                val fg by animateColorAsState(if (selected) c.textPrimary else c.textTertiary, QuireTheme.motion.standard(), label = "navFg")
                // The indicator never travels between tabs: it pops up in place on the current one.
                val pillScale by animateFloatAsState(if (selected) 1f else 0.4f, spring(dampingRatio = 0.55f, stiffness = 700f), label = "navPillScale")
                val pillAlpha by animateFloatAsState(if (selected) 1f else 0f, tween(if (selected) 140 else 90), label = "navPillAlpha")
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(QuireTheme.shapes.md)
                        .selectable(selected, role = Role.Tab, onClick = { onSelect(i) }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.width(52.dp).height(30.dp), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.matchParentSize()
                                .graphicsLayer { scaleX = pillScale; scaleY = pillScale; alpha = pillAlpha }
                                .depth(QuireTheme.shapes.full, Depth.Low, enabled = selected)
                                .clip(QuireTheme.shapes.full)
                                .background(c.surface3),
                        )
                        QuireIconImage(d.icon, null, tint = fg, size = 20.dp)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(d.label, style = QuireTheme.typography.labelSmall, color = fg, maxLines = 1)
                }
            }
        }
    }
}

/** Top bar. [large] uses the editorial serif for screen titles (Home, Diary, Notes). */
@Composable
fun QuireTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    large: Boolean = false,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val c = QuireTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(c.background)
            .heightIn(min = if (large) 72.dp else 56.dp)
            .padding(start = if (navigation == null) QuireTheme.spacing.screen else 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        navigation?.invoke()
        Column(Modifier.weight(1f).semantics { heading() }) {
            if (subtitle != null) Text(subtitle.uppercase(), style = QuireTheme.typography.overline, color = c.textTertiary)
            Text(
                title,
                style = if (large) QuireTheme.typography.headlineLarge else QuireTheme.typography.titleLarge,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}
