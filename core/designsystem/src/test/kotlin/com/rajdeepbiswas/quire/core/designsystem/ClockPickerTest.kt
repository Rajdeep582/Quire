package com.rajdeepbiswas.quire.core.designsystem

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import com.rajdeepbiswas.quire.core.designsystem.component.QuireClockPicker
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The clock time picker (owner request 2026-12-08: dynamic dial, AM/PM). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xxhdpi")
class ClockPickerTest {
    @get:Rule
    val compose = createComposeRule()

    private var hour by mutableIntStateOf(9)
    private var minute by mutableIntStateOf(0)

    private fun show() = compose.setContent {
        QuireTheme { QuireClockPicker(hour, minute, { h, m -> hour = h; minute = m }) }
    }

    @Test
    fun `AM and PM switch the half of the day and keep the minutes`() {
        minute = 45
        show()
        compose.onNodeWithText("PM").performClick()
        assertEquals(21, hour); assertEquals(45, minute)
        compose.onNodeWithText("AM").performClick()
        assertEquals(9, hour)
    }

    @Test
    fun `tapping the dial picks the hour, then the dial moves on to minutes`() {
        show()
        compose.onNodeWithContentDescription("Hour dial").performTouchInput { click(Offset(right - 2f, centerY)) } // 3 o'clock
        assertEquals(3, hour)
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithContentDescription("Minute dial").performTouchInput { click(Offset(centerX, bottom - 2f)) } // 30 min
        assertEquals(30, minute)
        assertEquals(3, hour)
    }

    @Test
    fun `afternoon hours stay in the afternoon and 12 maps correctly`() {
        hour = 15
        show()
        compose.onNodeWithContentDescription("Hour dial").performTouchInput { click(Offset(centerX, top + 2f)) } // 12 o'clock
        assertEquals(12, hour) // 12 PM = noon
        compose.onNodeWithText("AM").performClick()
        assertEquals(0, hour) // 12 AM = midnight
    }

    @Test
    fun `dragging around the minute dial snaps to single minutes`() {
        show()
        compose.onNodeWithContentDescription("Minute 0").performClick()
        compose.onNodeWithContentDescription("Minute dial").performTouchInput {
            down(Offset(centerX, top + 2f)); moveTo(Offset(right - 2f, centerY)); up() // 12 → 3 o'clock = 15 min
        }
        assertEquals(15, minute)
    }

    @Test
    fun `digits read out the selected time`() {
        hour = 0; minute = 5
        show()
        compose.onNodeWithText("12").assertExists()
        compose.onNodeWithContentDescription("Minute 5").assertExists()
    }
}
