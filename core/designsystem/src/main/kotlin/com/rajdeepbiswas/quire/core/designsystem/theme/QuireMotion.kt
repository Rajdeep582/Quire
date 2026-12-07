package com.rajdeepbiswas.quire.core.designsystem.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/** Motion spec (docs/03-design-system.md §6). Honours the system "Remove animations" setting. */
@Immutable
data class QuireMotion(val reduced: Boolean = false) {
    fun <T> standard(durationMs: Int = MEDIUM): AnimationSpec<T> =
        if (reduced) snap() else tween(durationMs, easing = Standard)

    fun <T> enter(durationMs: Int = MEDIUM): AnimationSpec<T> =
        if (reduced) snap() else tween(durationMs, easing = Decelerate)

    fun <T> exit(durationMs: Int = SHORT): AnimationSpec<T> =
        if (reduced) snap() else tween(durationMs, easing = Accelerate)

    /** Completion check, toggles, selection indicators. */
    fun <T> responsive(): AnimationSpec<T> =
        if (reduced) snap() else spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)

    companion object {
        const val INSTANT = 90
        const val SHORT = 150
        const val MEDIUM = 240
        const val LONG = 360
        const val PAGE = 420

        val Standard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
        val Decelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
        val Accelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    }
}

val LocalQuireMotion = staticCompositionLocalOf { QuireMotion() }
