package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Compact 7-day strip for Home (A5). Tap a day → full calendar at that date (handled by caller). */
@Composable
fun WeekStrip(
    days: List<LocalDate>,
    today: LocalDate,
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    markers: Set<LocalDate> = emptySet(),
    locale: Locale = Locale.getDefault(),
) {
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEach { day ->
            DayCell(
                date = day,
                isToday = day == today,
                isSelected = day == selected,
                hasMarker = day in markers,
                weekdayLabel = day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                onClick = { onSelect(day) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    hasMarker: Boolean,
    weekdayLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = QuireTheme.colors
    val bg by animateColorAsState(if (isSelected) c.inverseSurface else Color.Transparent, QuireTheme.motion.standard(), label = "dayBg")
    val numColor = when {
        isSelected -> c.onInverseSurface
        isToday -> c.accent
        else -> c.textPrimary
    }
    Column(
        modifier
            .padding(horizontal = 2.dp)
            .clip(QuireTheme.shapes.md)
            .background(bg)
            .selectable(isSelected, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${date.dayOfMonth}" + if (isToday) ", today" else "" }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(weekdayLabel, style = QuireTheme.typography.labelSmall, color = if (isSelected) c.onInverseSurface.copy(alpha = 0.7f) else c.textTertiary)
        Text("${date.dayOfMonth}", style = QuireTheme.typography.titleMedium, color = numColor)
        Box(
            Modifier.size(4.dp).clip(QuireTheme.shapes.full)
                .background(if (hasMarker) (if (isSelected) c.onInverseSurface else c.textTertiary) else Color.Transparent),
        )
    }
}

/** Month grid used by Calendar month view and the custom date picker. */
@Composable
fun MonthGrid(
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    weekStart: DayOfWeek = DayOfWeek.MONDAY,
    markers: Set<LocalDate> = emptySet(),
    locale: Locale = Locale.getDefault(),
) {
    val c = QuireTheme.colors
    val first = month.atDay(1)
    val lead = ((first.dayOfWeek.value - weekStart.value) + 7) % 7
    val start = first.minusDays(lead.toLong())
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until 7) {
                Text(
                    weekStart.plus(i.toLong()).getDisplayName(TextStyle.NARROW, locale),
                    style = QuireTheme.typography.labelSmall,
                    color = c.textTertiary,
                    modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        for (week in 0 until 6) {
            Row(Modifier.fillMaxWidth()) {
                for (d in 0 until 7) {
                    val date = start.plusDays((week * 7 + d).toLong())
                    val inMonth = date.month == month.month
                    val isSel = date == selected
                    val isToday = date == today
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp)
                            .clip(QuireTheme.shapes.full)
                            .background(if (isSel) c.inverseSurface else Color.Transparent)
                            .then(if (isToday && !isSel) Modifier.border(1.dp, c.accent, QuireTheme.shapes.full) else Modifier)
                            .selectable(isSel, role = Role.Button, onClick = { onSelect(date) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "${date.dayOfMonth}",
                                style = QuireTheme.typography.bodyMedium,
                                color = when {
                                    isSel -> c.onInverseSurface
                                    isToday -> c.accent
                                    inMonth -> c.textPrimary
                                    else -> c.textDisabled
                                },
                            )
                            Box(
                                Modifier.padding(top = 2.dp).size(3.dp).clip(QuireTheme.shapes.full)
                                    .background(if (date in markers) (if (isSel) c.onInverseSurface else c.textTertiary) else Color.Transparent),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Header for month navigation inside pickers / month view. */
@Composable
fun MonthHeader(
    month: YearMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    locale: Locale = Locale.getDefault(),
) {
    Row(modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${month.month.getDisplayName(TextStyle.FULL, locale)} ${month.year}",
            style = QuireTheme.typography.headlineMedium,
            color = QuireTheme.colors.textPrimary,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        QuireIconButton(QuireIcons.ChevronLeft, "Previous month", onPrevious)
        QuireIconButton(QuireIcons.ChevronRight, "Next month", onNext)
    }
}
