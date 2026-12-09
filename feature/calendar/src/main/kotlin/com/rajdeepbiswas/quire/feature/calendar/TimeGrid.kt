package com.rajdeepbiswas.quire.feature.calendar

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDivider
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.EventOccurrence
import com.rajdeepbiswas.quire.core.model.Task
import com.rajdeepbiswas.quire.core.ui.Format
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle

private val HOUR = 56.dp
private val GUTTER = 52.dp

private data class Placed(val occ: EventOccurrence, val startMin: Int, val endMin: Int, var lane: Int = 0, var lanes: Int = 1)

private fun layout(day: LocalDate, items: List<EventOccurrence>): List<Placed> {
    val placed = items.filter { !it.allDay && it.start != null }.map { o ->
        val s = if (o.start!!.toLocalDate() < day) 0 else o.start!!.toLocalTime().let { it.hour * 60 + it.minute }
        val e = o.end?.let { if (it.toLocalDate() > day) 24 * 60 else it.toLocalTime().let { t -> t.hour * 60 + t.minute } } ?: (s + 60)
        Placed(o, s, maxOf(e, s + 20))
    }.sortedBy { it.startMin }
    // Greedy lanes per overlapping cluster.
    var cluster = mutableListOf<Placed>()
    var clusterEnd = -1
    fun close() {
        val n = (cluster.maxOfOrNull { it.lane } ?: 0) + 1
        cluster.forEach { it.lanes = n }
        cluster = mutableListOf()
    }
    for (p in placed) {
        if (p.startMin >= clusterEnd && cluster.isNotEmpty()) close()
        val used = cluster.filter { it.endMin > p.startMin }.map { it.lane }.toSet()
        p.lane = generateSequence(0) { it + 1 }.first { it !in used }
        cluster += p
        clusterEnd = maxOf(clusterEnd, p.endMin)
    }
    if (cluster.isNotEmpty()) close()
    return placed
}

/** Week (7 columns) or day (1 column) time grid with all-day lane and now line (docs/03-screens.md §4). */
@Composable
fun TimeGrid(
    days: List<LocalDate>,
    today: LocalDate,
    state: CalendarUiState,
    onEvent: (EventOccurrence) -> Unit,
    onTask: (Task) -> Unit,
    onSlot: (LocalDate, Int) -> Unit,
    onDayHeader: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = QuireTheme.colors
    val t = QuireTheme.typography
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    LaunchedEffect(Unit) { scroll.scrollTo(with(density) { (HOUR * 7).roundToPx() }) }
    Column(modifier) {
        val locale = LocalConfiguration.current.locales[0]
        // Day headers
        Row(Modifier.fillMaxWidth().padding(start = GUTTER)) {
            days.forEach { d ->
                Column(Modifier.weight(1f).clickable { onDayHeader(d) }.padding(vertical = 6.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    Text(d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), style = t.labelSmall, color = c.textTertiary)
                    Text("${d.dayOfMonth}", style = t.titleMedium, color = if (d == today) c.accent else c.textPrimary)
                }
            }
        }
        // All-day lane: all-day events + untimed tasks ("Anytime")
        val lanes = days.map { d -> state.eventsOn(d).filter { it.allDay } to state.tasksOn(d).filter { it.dueTime == null } }
        if (lanes.any { it.first.isNotEmpty() || it.second.isNotEmpty() }) {
            Row(Modifier.fillMaxWidth()) {
                Text("All day", style = t.labelSmall, color = c.textTertiary, modifier = Modifier.width(GUTTER).padding(top = 4.dp, start = 4.dp))
                lanes.forEach { (evs, tks) ->
                    Column(Modifier.weight(1f).padding(1.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        evs.take(3).forEach { o -> Chip(o.title, eventColor(o.color), compact = days.size > 1) { onEvent(o) } }
                        tks.take(3).forEach { tk -> Chip("○ " + tk.title, c.surface3, compact = days.size > 1) { onTask(tk) } }
                        val more = evs.size + tks.size - minOf(3, evs.size) - minOf(3, tks.size)
                        if (more > 0) Text("+$more", style = t.labelSmall, color = c.textTertiary)
                    }
                }
            }
            QuireDivider()
        }
        Row(Modifier.fillMaxWidth().weight(1f).verticalScroll(scroll)) {
            Column(Modifier.width(GUTTER)) {
                (0 until 24).forEach { h ->
                    Box(Modifier.height(HOUR)) {
                        if (h > 0) Text(hourLabel(h), style = t.labelSmall, color = c.textTertiary, maxLines = 1, softWrap = false, modifier = Modifier.offset(y = (-7).dp).padding(start = 6.dp))
                    }
                }
            }
            days.forEach { d ->
                BoxWithConstraints(
                    Modifier.weight(1f).height(HOUR * 24)
                        .pointerInput(d) { detectTapGestures { pos -> onSlot(d, ((pos.y / (HOUR.toPx() / 60f)).toInt() / 30) * 30) } },
                ) {
                    val colWidth = maxWidth
                    (0 until 24).forEach { h -> Box(Modifier.offset(y = HOUR * h).fillMaxWidth().height(1.dp).background(c.outline.copy(alpha = 0.5f))) }
                    layout(d, state.eventsOn(d)).forEach { p -> Block(p, colWidth, onEvent) }
                    state.tasksOn(d).filter { it.dueTime != null }.forEach { tk ->
                        val m = tk.dueTime!!.hour * 60 + tk.dueTime!!.minute
                        Box(Modifier.offset(y = HOUR * (m / 60f)).padding(horizontal = 2.dp).fillMaxWidth()) {
                            Chip("○ " + tk.title, c.surface3, compact = days.size > 1) { onTask(tk) }
                        }
                    }
                    if (d == today) {
                        val now = LocalTime.now()
                        Box(Modifier.offset(y = HOUR * ((now.hour * 60 + now.minute) / 60f)).fillMaxWidth().height(2.dp).background(c.overdue))
                    }
                }
            }
        }
    }
}

@Composable
private fun Block(p: Placed, colWidth: Dp, onEvent: (EventOccurrence) -> Unit) {
    val c = QuireTheme.colors
    val w = colWidth / p.lanes
    val color = eventColor(p.occ.color)
    Box(
        Modifier
            .offset(x = w * p.lane, y = HOUR * (p.startMin / 60f))
            .width(w)
            .height(HOUR * ((p.endMin - p.startMin) / 60f))
            .padding(1.dp)
            .clip(QuireTheme.shapes.xs)
            .background(color.copy(alpha = if (c.isDark) 0.35f else 0.18f))
            .clickable { onEvent(p.occ) }
            .semantics { contentDescription = "${p.occ.title}, ${p.occ.start?.toLocalTime()?.let(Format::time)}" },
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(color))
        Text(
            p.occ.title, style = QuireTheme.typography.labelSmall, color = c.textPrimary, maxLines = 3, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 6.dp, top = 2.dp, end = 2.dp),
        )
    }
}

@Composable
internal fun Chip(text: String, color: androidx.compose.ui.graphics.Color, compact: Boolean = false, onClick: () -> Unit) {
    Text(
        text, style = QuireTheme.typography.labelSmall, color = QuireTheme.colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().clip(QuireTheme.shapes.xs).background(color.copy(alpha = 0.25f)).clickable(onClick = onClick)
            .padding(horizontal = if (compact) 3.dp else 8.dp, vertical = 2.dp),
    )
}


/** Compact gutter label: "9 AM" / "21:00" depending on the device clock format. */
private fun hourLabel(h: Int): String {
    val t = Format.time(LocalTime.of(h, 0))
    return if (t.contains(':') && (t.contains("AM", true) || t.contains("PM", true))) t.replace(":00", "").replace('\u202F', ' ') else t
}
