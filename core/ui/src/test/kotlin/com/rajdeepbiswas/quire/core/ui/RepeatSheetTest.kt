package com.rajdeepbiswas.quire.core.ui

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class RepeatSheetTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `Weekdays rule selects Weekdays preset rather than opening Custom section`() {
        compose.setContent {
            QuireTheme {
                RepeatSheet(
                    rule = "FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR",
                    start = LocalDate.of(2026, 12, 8),
                    onPick = {},
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Weekdays").assertIsSelected()
        compose.onNodeWithText("Every").assertDoesNotExist()
    }

    @Test
    fun `Monthly BYMONTHDAY rule selects Monthly on day preset`() {
        compose.setContent {
            QuireTheme {
                RepeatSheet(
                    rule = "FREQ=MONTHLY;BYMONTHDAY=5",
                    start = LocalDate.of(2026, 12, 5),
                    onPick = {},
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Monthly on day 5").assertIsSelected()
    }

    @Test
    fun `Custom RepeatSheet preserves existing COUNT or UNTIL constraints`() {
        var picked: String? = null
        compose.setContent {
            QuireTheme {
                RepeatSheet(
                    rule = "FREQ=DAILY;INTERVAL=2;COUNT=5",
                    start = LocalDate.of(2026, 12, 8),
                    onPick = { picked = it },
                    onDismiss = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Save").performClick()
        assertEquals("FREQ=DAILY;INTERVAL=2;COUNT=5", picked)
    }
}
