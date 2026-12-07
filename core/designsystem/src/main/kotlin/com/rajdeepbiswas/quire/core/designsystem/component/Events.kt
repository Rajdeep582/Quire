package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

/** Event card: tone surface + colour rail. [railColor] defaults to accent. */
@Composable
fun EventCard(
    title: String,
    timeRange: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    location: String? = null,
    railColor: Color = QuireTheme.colors.accent,
    repeats: Boolean = false,
    emphasized: Boolean = false,
) {
    val c = QuireTheme.colors
    val t = QuireTheme.typography
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(QuireTheme.shapes.md)
            .background(if (emphasized) c.accentSoft else c.surface1)
            .clickable(onClickLabel = "Open event", onClick = onClick),
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(railColor))
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = t.titleSmall, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(timeRange, style = t.labelMedium, color = c.textSecondary)
                if (repeats) QuireIconImage(QuireIcons.Repeat, "Repeats", tint = c.textTertiary, size = 13.dp)
                if (location != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                        QuireIconImage(QuireIcons.Location, null, tint = c.textTertiary, size = 13.dp)
                        Text(location, style = t.labelMedium, color = c.textTertiary, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Timeline item: time gutter + node + content. Tasks and events share one stream (pillar: Unified). */
@Composable
fun TimelineItem(
    time: String?,
    modifier: Modifier = Modifier,
    isNow: Boolean = false,
    content: @Composable () -> Unit,
) {
    val c = QuireTheme.colors
    Row(modifier.fillMaxWidth().padding(start = QuireTheme.spacing.screen), verticalAlignment = Alignment.CenterVertically) {
        Text(
            time ?: "",
            style = QuireTheme.typography.labelMedium,
            color = if (isNow) c.accent else c.textTertiary,
            modifier = Modifier.width(52.dp),
        )
        Box(
            Modifier
                .size(if (isNow) 8.dp else 5.dp)
                .clip(QuireTheme.shapes.full)
                .background(if (isNow) c.accent else c.outlineStrong.copy(alpha = 0.6f)),
        )
        Box(Modifier.weight(1f)) { content() }
    }
}

/** "Now" line used in day/week timelines. */
@Composable
fun NowIndicator(modifier: Modifier = Modifier) {
    val c = QuireTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(QuireTheme.shapes.full).background(c.accent))
        Box(Modifier.weight(1f).height(1.5.dp).background(c.accent))
    }
}
