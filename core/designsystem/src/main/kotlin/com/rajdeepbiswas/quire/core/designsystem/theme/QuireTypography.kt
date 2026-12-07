@file:OptIn(ExperimentalTextApi::class)

package com.rajdeepbiswas.quire.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.rajdeepbiswas.quire.core.designsystem.R

private fun variable(res: Int, weight: Int, italic: Boolean = false) = Font(
    resId = res,
    weight = FontWeight(weight),
    style = if (italic) FontStyle.Italic else FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** UI family: Inter (OFL), bundled, variable. */
val InterFamily = FontFamily(
    variable(R.font.quire_inter, 400),
    variable(R.font.quire_inter, 500),
    variable(R.font.quire_inter, 600),
    variable(R.font.quire_inter, 700),
    variable(R.font.quire_inter_italic, 400, italic = true),
)

/** Editorial serif: Newsreader (OFL) — headings, notes reading, diary default. */
val NewsreaderFamily = FontFamily(
    variable(R.font.quire_newsreader, 400),
    variable(R.font.quire_newsreader, 500),
    variable(R.font.quire_newsreader, 600),
    variable(R.font.quire_newsreader_italic, 400, italic = true),
)

val GaramondFamily = FontFamily(
    variable(R.font.quire_ebgaramond, 400),
    variable(R.font.quire_ebgaramond, 600),
    variable(R.font.quire_ebgaramond_italic, 400, italic = true),
)

val CaveatFamily = FontFamily(
    variable(R.font.quire_caveat, 400),
    variable(R.font.quire_caveat, 600),
)

val CourierPrimeFamily = FontFamily(
    Font(R.font.quire_courierprime, FontWeight.Normal),
    Font(R.font.quire_courierprime_bold, FontWeight.Bold),
    Font(R.font.quire_courierprime_italic, FontWeight.Normal, FontStyle.Italic),
)

/** Diary fonts (brief §5.4). Size multiplier keeps optical size consistent across faces. */
enum class DiaryFont(val label: String, val family: FontFamily, val sizeScale: Float) {
    ClassicSerif("Classic serif", GaramondFamily, 1.08f),
    ModernSerif("Modern serif", NewsreaderFamily, 1.0f),
    CleanSans("Clean sans", InterFamily, 0.94f),
    Handwriting("Handwriting", CaveatFamily, 1.32f),
    Typewriter("Typewriter", CourierPrimeFamily, 0.96f),
}

private val Trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun style(family: FontFamily, size: Int, line: Int, weight: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = family,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = FontWeight(weight),
    letterSpacing = tracking.em,
    lineHeightStyle = Trim,
)

@Immutable
data class QuireTypography(
    val display: TextStyle = style(NewsreaderFamily, 40, 46, 400, -0.015),
    val headlineLarge: TextStyle = style(NewsreaderFamily, 30, 36, 400, -0.01),
    val headlineMedium: TextStyle = style(NewsreaderFamily, 24, 30, 500, -0.005),
    val titleLarge: TextStyle = style(InterFamily, 20, 26, 600, -0.01),
    val titleMedium: TextStyle = style(InterFamily, 16, 22, 600, -0.005),
    val titleSmall: TextStyle = style(InterFamily, 14, 20, 600),
    val bodyLarge: TextStyle = style(InterFamily, 16, 24, 400),
    val bodyMedium: TextStyle = style(InterFamily, 14, 20, 400),
    val bodySmall: TextStyle = style(InterFamily, 12, 16, 400, 0.005),
    val labelLarge: TextStyle = style(InterFamily, 14, 20, 500),
    val labelMedium: TextStyle = style(InterFamily, 12, 16, 500, 0.01),
    val labelSmall: TextStyle = style(InterFamily, 11, 14, 500, 0.03),
    /** Long-form reading (notes reader). */
    val reading: TextStyle = style(NewsreaderFamily, 17, 28, 400),
    /** Overline: small caps-like section labels. */
    val overline: TextStyle = style(InterFamily, 11, 14, 600, 0.08),
)

val LocalQuireTypography = staticCompositionLocalOf { QuireTypography() }
