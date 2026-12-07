package com.rajdeepbiswas.quire.core.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.rajdeepbiswas.quire.core.designsystem.catalog.CatalogSection
import com.rajdeepbiswas.quire.core.designsystem.catalog.CatalogSectionContent
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.designsystem.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every catalog section, dark + light (brief §5.2 "Dark/Light parity").
 * The clock is paused so infinite animations (spinner, skeleton pulse) cannot block idling.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h2400dp-xxhdpi")
class DesignSystemScreenshotTest(private val section: CatalogSection, private val mode: ThemeMode) {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun capture() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            QuireTheme(mode = mode) {
                CatalogSectionContent(section, Modifier.fillMaxWidth())
            }
        }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onRoot().captureRoboImage("screenshots/${section.name}_${mode.name}.png".lowercase())
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-{1}")
        fun params() = CatalogSection.entries.flatMap { s ->
            listOf(arrayOf<Any>(s, ThemeMode.Dark), arrayOf<Any>(s, ThemeMode.Light))
        }
    }
}
