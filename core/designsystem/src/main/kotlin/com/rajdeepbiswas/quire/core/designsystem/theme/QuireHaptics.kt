package com.rajdeepbiswas.quire.core.designsystem.theme

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/** Subtle, consistent haptics (brief §5.2). minSdk 30 → CONFIRM / REJECT available. */
class QuireHaptics internal constructor(private val view: View) {
    fun complete() = view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    fun tick() = view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    fun dragStart() = view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    fun reject() = view.performHapticFeedback(HapticFeedbackConstants.REJECT)
    fun dismissAlarm() = view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
}

@Composable
fun rememberQuireHaptics(): QuireHaptics {
    val view = LocalView.current
    return remember(view) { QuireHaptics(view) }
}
