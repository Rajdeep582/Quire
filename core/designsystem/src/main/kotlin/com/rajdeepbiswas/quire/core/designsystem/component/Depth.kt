package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

/** How far a tappable surface sits above the page; it sinks a little while pressed. */
enum class Depth(val rest: Dp, val pressed: Dp) {
    Low(2.dp, 0.5.dp),
    Raised(3.5.dp, 1.dp),
    High(7.dp, 2.dp),
}

/**
 * Soft shadow so buttons, chips and tiles read as lifted from the background (owner request
 * 2026-12-08: "depth, not weird"). Apply before clip/background so the shadow draws outside.
 */
@Composable
fun Modifier.depth(shape: Shape, level: Depth = Depth.Raised, pressed: Boolean = false, enabled: Boolean = true): Modifier {
    val target = when {
        !enabled -> 0.dp
        pressed -> level.pressed
        else -> level.rest
    }
    val elevation by animateDpAsState(target, tween(120), label = "depth")
    if (elevation == 0.dp) return this
    val dark = QuireTheme.colors.isDark
    return this.shadow(
        elevation = elevation,
        shape = shape,
        clip = false,
        ambientColor = Color.Black.copy(alpha = if (dark) 1f else 0.55f),
        spotColor = Color.Black.copy(alpha = if (dark) 1f else 0.75f),
    )
}
