package com.rajdeepbiswas.quire.feature.calendar

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

/** Six muted event swatches (docs/03-screens.md §5). Stored by name so themes can re-tint them. */
internal val EVENT_COLORS = listOf(
    "ink" to Color(0xFF5B6B8C),
    "sage" to Color(0xFF6E8B6B),
    "clay" to Color(0xFFB0705A),
    "sky" to Color(0xFF4F8FB0),
    "plum" to Color(0xFF8A5F8E),
    "sand" to Color(0xFFB39A5B),
)

@Composable
internal fun eventColor(name: String?): Color = EVENT_COLORS.firstOrNull { it.first == name }?.second ?: QuireTheme.colors.accent
