package com.rajdeepbiswas.quire.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/**
 * Quire colour tokens. Neutral greyscale + one restrained accent + desaturated semantics.
 * Contrast ratios are documented in docs/03-design-system.md (WCAG AA in both themes).
 */
@Immutable
data class QuireColors(
    val isDark: Boolean,
    val background: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val outline: Color,
    val outlineStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val textDisabled: Color,
    val accent: Color,
    val onAccent: Color,
    /** Accent readable on [inverseSurface] (snackbar actions). */
    val accentOnInverse: Color,
    val priority1: Color,
    val priority2: Color,
    val priority3: Color,
    val success: Color,
    val warning: Color,
    val scrim: Color,
    val paper: Color,
    val paperText: Color,
    val paperTextSecondary: Color,
    val paperRule: Color,
) {
    /** Accent at low strength over the background: selection, today marker, focus fills. */
    val accentSoft: Color get() = accent.copy(alpha = if (isDark) 0.16f else 0.10f).compositeOver(background)
    val overdue: Color get() = priority1
    val danger: Color get() = priority1
    val onDanger: Color get() = background
    val inverseSurface: Color get() = textPrimary
    val onInverseSurface: Color get() = background
}

/** User-selectable accent. Default: [Ink]. */
enum class QuireAccent(val label: String, val dark: Color, val light: Color) {
    Ink("Ink", Color(0xFF8FA9CF), Color(0xFF3D5A84)),
    Sage("Sage", Color(0xFF93AE95), Color(0xFF4D6B52)),
    Stone("Stone", Color(0xFFC2AE90), Color(0xFF7A6448)),
}

fun quireDarkColors(accent: QuireAccent = QuireAccent.Ink) = QuireColors(
    isDark = true,
    background = Color(0xFF0E0E0D),
    surface1 = Color(0xFF161615),
    surface2 = Color(0xFF1D1D1B),
    surface3 = Color(0xFF252523),
    outline = Color(0xFF2E2D2A),
    outlineStrong = Color(0xFF6B6963),
    textPrimary = Color(0xFFECEAE4),
    textSecondary = Color(0xFFB3B0A8),
    textTertiary = Color(0xFF959289),
    textDisabled = Color(0xFF5E5C57),
    accent = accent.dark,
    onAccent = Color(0xFF0E0E0D),
    accentOnInverse = accent.light,
    priority1 = Color(0xFFD88A7C),
    priority2 = Color(0xFFD2AE6C),
    priority3 = Color(0xFF93A3B8),
    success = Color(0xFF8FB38F),
    warning = Color(0xFFD2AE6C),
    scrim = Color(0x99000000),
    paper = Color(0xFF1B1916),
    paperText = Color(0xFFE7E0D3),
    paperTextSecondary = Color(0xFFA79F92),
    paperRule = Color(0xFF2B2823),
)

fun quireLightColors(accent: QuireAccent = QuireAccent.Ink) = QuireColors(
    isDark = false,
    background = Color(0xFFFBFAF7),
    surface1 = Color(0xFFF4F2EE),
    surface2 = Color(0xFFECEAE5),
    surface3 = Color(0xFFE3E0DA),
    outline = Color(0xFFE2DED7),
    outlineStrong = Color(0xFF8F8B83),
    textPrimary = Color(0xFF1B1A18),
    textSecondary = Color(0xFF55524C),
    textTertiary = Color(0xFF66635C),
    textDisabled = Color(0xFFA9A59E),
    accent = accent.light,
    onAccent = Color(0xFFFFFFFF),
    accentOnInverse = accent.dark,
    priority1 = Color(0xFFA64B3C),
    priority2 = Color(0xFF86621C),
    priority3 = Color(0xFF53637A),
    success = Color(0xFF4B7350),
    warning = Color(0xFF86621C),
    scrim = Color(0x66000000),
    paper = Color(0xFFF6F1E7),
    paperText = Color(0xFF2A2520),
    paperTextSecondary = Color(0xFF6B6257),
    paperRule = Color(0xFFE7DFD0),
)

val LocalQuireColors = staticCompositionLocalOf { quireDarkColors() }
