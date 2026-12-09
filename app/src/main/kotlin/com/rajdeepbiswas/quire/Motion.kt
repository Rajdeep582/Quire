package com.rajdeepbiswas.quire

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith

/**
 * App-wide navigation motion (owner request 2026-12-09: minimal, premium, never fuzzy).
 * "Fade through": the old screen leaves before the new one arrives, so two screens are never
 * half-visible on top of each other. A tiny scale gives depth without the "shrinking window" look.
 */
internal object Motion {
    /** Material 3 emphasized easing. */
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val OUT_MS = 90
    const val IN_MS = 210
    const val TAB_MS = 320

    /** Opening a screen: it settles in from slightly smaller. */
    val forward: ContentTransform =
        (fadeIn(tween(IN_MS, OUT_MS, LinearOutSlowInEasing)) + scaleIn(tween(IN_MS, OUT_MS, Emphasized), initialScale = 0.96f)) togetherWith
            fadeOut(tween(OUT_MS, easing = FastOutLinearInEasing))

    /** Going back: the previous screen returns from slightly larger, as if you stepped back out. */
    val backward: ContentTransform =
        (fadeIn(tween(IN_MS, OUT_MS, LinearOutSlowInEasing)) + scaleIn(tween(IN_MS, OUT_MS, Emphasized), initialScale = 1.03f)) togetherWith
            fadeOut(tween(OUT_MS, easing = FastOutLinearInEasing))

    /** Back gesture (follows the finger): plain cross-fade, no scaling of the page being dismissed. */
    val predictiveBack: ContentTransform =
        fadeIn(tween(IN_MS, OUT_MS / 2, LinearOutSlowInEasing)) togetherWith fadeOut(tween(IN_MS / 2, easing = FastOutLinearInEasing))
}
