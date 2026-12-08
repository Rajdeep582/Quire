package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireColors
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.designsystem.theme.rememberQuireHaptics

/** P1 highest … P4 none. Shape (bar count) + label carry meaning, not colour alone. */
enum class Priority(val label: String, val bars: Int) { P1("P1", 3), P2("P2", 2), P3("P3", 1), None("None", 0) }

fun QuireColors.priorityColor(p: Priority): Color = when (p) {
    Priority.P1 -> priority1
    Priority.P2 -> priority2
    Priority.P3 -> priority3
    Priority.None -> textTertiary
}

/** Signal-bar priority badge. Hidden for [Priority.None]. */
@Composable
fun PriorityBadge(priority: Priority, modifier: Modifier = Modifier, showLabel: Boolean = true) {
    if (priority == Priority.None) return
    val c = QuireTheme.colors
    val color = c.priorityColor(priority)
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "Priority ${priority.label.drop(1)}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp), verticalAlignment = Alignment.Bottom) {
            for (i in 1..3) {
                Box(
                    Modifier
                        .width(3.dp)
                        .height((4 + i * 3).dp)
                        .clip(QuireTheme.shapes.xs)
                        .background(if (i <= priority.bars) color else c.outline),
                )
            }
        }
        if (showLabel) Text(priority.label, style = QuireTheme.typography.labelSmall, color = color)
    }
}

/** Round completion check with animated stroke. 24 dp glyph inside a 48 dp target. */
@Composable
fun CompletionCheck(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    priority: Priority = Priority.None,
) {
    val c = QuireTheme.colors
    val haptics = rememberQuireHaptics()
    val progress by animateFloatAsState(if (checked) 1f else 0f, QuireTheme.motion.responsive(), label = "check")
    val ring = if (priority == Priority.None) c.outlineStrong else c.priorityColor(priority)
    val fill by animateColorAsState(if (checked) c.textTertiary else Color.Transparent, QuireTheme.motion.standard(), label = "checkFill")
    Box(
        modifier
            .size(48.dp)
            .toggleable(checked, role = Role.Checkbox) {
                if (it) haptics.complete()
                onCheckedChange(it)
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(22.dp)) {
            val stroke = 1.6.dp.toPx()
            drawCircle(fill, radius = size.minDimension / 2)
            if (!checked || progress < 1f) {
                drawCircle(ring, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
            }
            if (progress > 0f) {
                val path = Path().apply {
                    moveTo(size.width * 0.28f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.67f)
                    lineTo(size.width * 0.73f, size.height * 0.36f)
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                val partial = Path()
                measure.getSegment(0f, measure.length * progress, partial, true)
                drawPath(partial, c.background, style = Stroke(stroke * 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** Secondary info under a task title. All optional. */
data class TaskMeta(
    val timeLabel: String? = null,
    val listName: String? = null,
    val repeats: Boolean = false,
    val hasReminder: Boolean = false,
    val subtasks: String? = null,
)

/**
 * Task row: check · title + meta · priority. Tap row → detail (shared-element source in feature code).
 * Overdue time renders in overdue colour with a clock icon (not colour only).
 */
@Composable
fun TaskRow(
    title: String,
    done: Boolean,
    onDoneChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    priority: Priority = Priority.None,
    meta: TaskMeta = TaskMeta(),
    overdue: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    val c = QuireTheme.colors
    val t = QuireTheme.typography
    val titleColor by animateColorAsState(if (done) c.textTertiary else c.textPrimary, QuireTheme.motion.standard(), label = "taskTitle")
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(if (selected) c.surface2 else Color.Transparent)
            .combinedClickable(onClickLabel = "Open task", onLongClickLabel = "Select", onLongClick = onLongClick, onClick = onClick)
            .padding(start = 4.dp, end = QuireTheme.spacing.screen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompletionCheck(done, onDoneChange, priority = priority)
        Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                style = t.bodyLarge,
                color = titleColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (done) TextDecoration.LineThrough else null,
            )
            val hasMeta = meta.timeLabel != null || meta.listName != null || meta.repeats || meta.hasReminder || meta.subtasks != null
            if (hasMeta && !done) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    meta.timeLabel?.let {
                        MetaItem(if (overdue) QuireIcons.Clock else null, it, if (overdue) c.overdue else c.textSecondary)
                    }
                    meta.subtasks?.let { MetaItem(QuireIcons.Tasks, it, c.textTertiary) }
                    if (meta.repeats) QuireIconImage(QuireIcons.Repeat, "Repeats", tint = c.textTertiary, size = 14.dp)
                    if (meta.hasReminder) QuireIconImage(QuireIcons.Bell, "Has reminder", tint = c.textTertiary, size = 14.dp)
                    meta.listName?.let { MetaItem(null, it, c.textTertiary) }
                }
            }
        }
        PriorityBadge(priority, showLabel = false)
    }
}

@Composable
private fun MetaItem(icon: com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcon?, text: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) QuireIconImage(icon, null, tint = color, size = 13.dp)
        Text(text, style = QuireTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

