package com.rajdeepbiswas.quire.core.designsystem.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Theme preference stored in Settings (Light / Dark / Follow system). */
enum class ThemeMode { Light, Dark, System }

@Composable
fun QuireTheme(
    mode: ThemeMode = ThemeMode.System,
    accent: QuireAccent = QuireAccent.Ink,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.System -> isSystemInDarkTheme()
    }
    val colors = remember(dark, accent) { if (dark) quireDarkColors(accent) else quireLightColors(accent) }
    val typography = remember { QuireTypography() }
    val context = LocalContext.current
    val reduced = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val motion = remember(reduced) { QuireMotion(reduced) }

    CompositionLocalProvider(
        LocalQuireColors provides colors,
        LocalQuireTypography provides typography,
        LocalQuireMotion provides motion,
    ) {
        // Material 3 is the engine; Quire tokens are the skin. Dynamic colour is never applied here.
        MaterialTheme(
            colorScheme = colors.toMaterial(),
            typography = typography.toMaterial(),
            shapes = Shapes(
                extraSmall = QuireShapes.xs,
                small = QuireShapes.sm,
                medium = QuireShapes.md,
                large = QuireShapes.lg,
                extraLarge = QuireShapes.xl,
            ),
            content = content,
        )
    }
}

/** Accessor: `QuireTheme.colors.textPrimary`. */
object QuireTheme {
    val colors: QuireColors
        @Composable @ReadOnlyComposable get() = LocalQuireColors.current
    val typography: QuireTypography
        @Composable @ReadOnlyComposable get() = LocalQuireTypography.current
    val motion: QuireMotion
        @Composable @ReadOnlyComposable get() = LocalQuireMotion.current
    val spacing get() = QuireSpacing
    val shapes get() = QuireShapes
}

private fun QuireColors.toMaterial(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = textPrimary,
        onPrimary = background,
        primaryContainer = surface3,
        onPrimaryContainer = textPrimary,
        secondary = accent,
        onSecondary = onAccent,
        secondaryContainer = accentSoft,
        onSecondaryContainer = textPrimary,
        tertiary = accent,
        onTertiary = onAccent,
        background = background,
        onBackground = textPrimary,
        surface = background,
        onSurface = textPrimary,
        surfaceVariant = surface2,
        onSurfaceVariant = textSecondary,
        surfaceTint = background,
        surfaceContainerLowest = background,
        surfaceContainerLow = surface1,
        surfaceContainer = surface1,
        surfaceContainerHigh = surface2,
        surfaceContainerHighest = surface3,
        inverseSurface = inverseSurface,
        inverseOnSurface = onInverseSurface,
        inversePrimary = accent,
        outline = outlineStrong,
        outlineVariant = outline,
        error = danger,
        onError = onDanger,
        scrim = scrim,
    )
}

private fun QuireTypography.toMaterial() = Typography(
    displayLarge = display,
    displayMedium = display,
    displaySmall = headlineLarge,
    headlineLarge = headlineLarge,
    headlineMedium = headlineMedium,
    headlineSmall = headlineMedium,
    titleLarge = titleLarge,
    titleMedium = titleMedium,
    titleSmall = titleSmall,
    bodyLarge = bodyLarge,
    bodyMedium = bodyMedium,
    bodySmall = bodySmall,
    labelLarge = labelLarge,
    labelMedium = labelMedium,
    labelSmall = labelSmall,
)
