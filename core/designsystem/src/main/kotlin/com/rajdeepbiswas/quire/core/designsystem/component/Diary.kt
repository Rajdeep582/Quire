package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajdeepbiswas.quire.core.designsystem.theme.DiaryFont
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlin.random.Random

/**
 * Paper page for the diary (brief §5.4): warm paper tone, a faint deterministic grain
 * (no image assets, no kitsch), generous margins.
 */
@Composable
fun PageSurface(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = QuireTheme.colors
    val grain = if (c.isDark) c.paperText.copy(alpha = 0.035f) else c.paperText.copy(alpha = 0.03f)
    Box(
        modifier
            .clip(QuireTheme.shapes.lg)
            .background(c.paper)
            .drawWithCache {
                val rnd = Random(7)
                val points = List((size.width * size.height / 900f).toInt().coerceAtMost(6000)) {
                    Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height)
                }
                onDrawBehind { points.forEach { drawCircle(grain, radius = 0.8f, center = it) } }
            }
            .padding(horizontal = 28.dp, vertical = 28.dp),
        content = content,
    )
}

/** Journal date header: weekday overline, serif date, time + optional mood. */
@Composable
fun JournalDateHeader(
    date: LocalDate,
    time: String,
    modifier: Modifier = Modifier,
    mood: String? = null,
    locale: Locale = Locale.getDefault(),
) {
    val c = QuireTheme.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            date.dayOfWeek.getDisplayName(DateTextStyle.FULL, locale).uppercase(locale),
            style = QuireTheme.typography.overline,
            color = c.paperTextSecondary,
        )
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale)),
                style = QuireTheme.typography.headlineLarge.copy(fontStyle = FontStyle.Italic),
                color = c.paperText,
            )
            if (mood != null) Text(mood, fontSize = 24.sp)
        }
        Text(time, style = QuireTheme.typography.labelMedium, color = c.paperTextSecondary)
        Box(Modifier.padding(top = 10.dp).width(40.dp).height(1.dp).background(c.paperRule))
    }
}

/** Entry body style from user font settings (E4). */
@Composable
fun diaryTextStyle(font: DiaryFont, sizeSp: Float = 18f, lineSpacing: Float = 1.6f): TextStyle {
    val size = sizeSp * font.sizeScale
    return TextStyle(
        fontFamily = font.family,
        fontSize = size.sp,
        lineHeight = (size * lineSpacing).sp,
        color = QuireTheme.colors.paperText,
    )
}
