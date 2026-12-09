package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajdeepbiswas.quire.core.designsystem.theme.InterFamily
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.designsystem.theme.rememberQuireHaptics
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ClockMode { Hour, Minute }

/**
 * Minimal analog clock picker (owner request: "like OnePlus's alarm clock").
 * Big digits on top (tap hour or minute to edit it), AM / PM, and a dial with a hand you drag;
 * lifting your finger after the hour moves on to minutes. Values snap with a tick.
 */
@Composable
fun QuireClockPicker(hour: Int, minute: Int, onChange: (hour: Int, minute: Int) -> Unit, modifier: Modifier = Modifier) {
    val c = QuireTheme.colors
    var mode by remember { mutableStateOf(ClockMode.Hour) }
    val pm = hour >= 12
    val h12 = if (hour % 12 == 0) 12 else hour % 12
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Digits("%02d".format(h12), mode == ClockMode.Hour, "Hour $h12") { mode = ClockMode.Hour }
            Text(":", style = DigitStyle.copy(color = c.textTertiary), modifier = Modifier.padding(horizontal = 2.dp))
            Digits("%02d".format(minute), mode == ClockMode.Minute, "Minute $minute") { mode = ClockMode.Minute }
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Period("AM", !pm) { if (pm) onChange(hour - 12, minute) }
                Period("PM", pm) { if (!pm) onChange(hour + 12, minute) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Dial(mode, hour, minute, onChange, onHourPicked = { mode = ClockMode.Minute })
    }
}

private val DigitStyle = TextStyle(fontFamily = InterFamily, fontSize = 56.sp, lineHeight = 64.sp, fontWeight = FontWeight.Light)

@Composable
private fun Digits(text: String, active: Boolean, description: String, onClick: () -> Unit) {
    val c = QuireTheme.colors
    val fg by animateColorAsState(if (active) c.accent else c.textPrimary, tween(160), label = "digitFg")
    val bg by animateColorAsState(if (active) c.accentSoft else androidx.compose.ui.graphics.Color.Transparent, tween(160), label = "digitBg")
    Box(
        Modifier.clip(QuireTheme.shapes.md).background(bg)
            .selectable(active, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 10.dp),
    ) { Text(text, style = DigitStyle.copy(color = fg)) }
}

@Composable
private fun Period(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = QuireTheme.colors
    val bg by animateColorAsState(if (selected) c.inverseSurface else c.background, tween(160), label = "periodBg")
    val fg by animateColorAsState(if (selected) c.onInverseSurface else c.textSecondary, tween(160), label = "periodFg")
    Box(
        Modifier.width(52.dp).height(32.dp)
            .depth(QuireTheme.shapes.sm, if (selected) Depth.Raised else Depth.Low)
            .clip(QuireTheme.shapes.sm).background(bg)
            .selectable(selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = QuireTheme.typography.labelLarge, color = fg) }
}

@Composable
private fun Dial(mode: ClockMode, hour: Int, minute: Int, onChange: (Int, Int) -> Unit, onHourPicked: () -> Unit) {
    val c = QuireTheme.colors
    val haptics = rememberQuireHaptics()
    val measurer = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    val target = if (mode == ClockMode.Hour) (hour % 12) * 30f else minute * 6f
    val angle = remember { Animatable(target) }
    // While a finger is on the dial the hand tracks it directly (no spring lag); otherwise it swings
    // to the value along the shortest way round (e.g. 55 → 00 goes forward, not all the way back).
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(target, dragging) {
        if (dragging) return@LaunchedEffect
        val delta = ((target - angle.value) % 360f + 540f) % 360f - 180f
        angle.animateTo(angle.value + delta, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium))
    }
    val minuteness by animateFloatAsState(if (mode == ClockMode.Minute) 1f else 0f, tween(220), label = "dialMode")
    val current by rememberUpdatedState(Triple(hour, minute, mode))
    val change by rememberUpdatedState(onChange)
    val picked by rememberUpdatedState(onHourPicked)
    val labelStyle = QuireTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium)

    Canvas(
        Modifier.size(264.dp).semantics { contentDescription = if (mode == ClockMode.Hour) "Hour dial" else "Minute dial" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun apply(p: Offset) {
                        val (h, m, md) = current
                        val deg = ((Math.toDegrees(atan2((p.x - size.width / 2f).toDouble(), (size.height / 2f - p.y).toDouble())) + 360) % 360).toFloat()
                        val follow = angle.value + (((deg - angle.value) % 360f + 540f) % 360f - 180f)
                        scope.launch { angle.snapTo(follow) }
                        if (md == ClockMode.Hour) {
                            val v = (deg / 30f).roundToInt() % 12
                            val nh = v + if (h >= 12) 12 else 0
                            if (nh != h) { haptics.tick(); change(nh, m) }
                        } else {
                            val v = (deg / 6f).roundToInt() % 60
                            if (v != m) { if (v % 5 == 0) haptics.tick(); change(h, v) }
                        }
                    }
                    val down = awaitFirstDown()
                    down.consume()
                    dragging = true
                    try {
                        apply(down.position)
                        while (true) {
                            val event = awaitPointerEvent()
                            val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) { ch.consume(); break }
                            apply(ch.position)
                            ch.consume()
                        }
                    } finally {
                        dragging = false
                    }
                    if (current.third == ClockMode.Hour) scope.launch { kotlinx.coroutines.delay(180); picked() }
                }
            },
    ) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val labelRadius = r - 34.dp.toPx()
        val knob = 22.dp.toPx()
        drawCircle(c.surface2, r, center)
        // Minute ticks fade in with the minute dial.
        if (minuteness > 0.01f) for (i in 0 until 60) {
            if (i % 5 == 0) continue
            val t = Math.toRadians(i * 6.0)
            val tr = r - 12.dp.toPx()
            drawCircle(c.textTertiary.copy(alpha = 0.5f * minuteness), 1.4.dp.toPx(), Offset(center.x + (tr * sin(t)).toFloat(), center.y - (tr * cos(t)).toFloat()))
        }
        val a = Math.toRadians(angle.value.toDouble())
        val tip = Offset(center.x + (labelRadius * sin(a)).toFloat(), center.y - (labelRadius * cos(a)).toFloat())
        drawLine(c.accent, center, tip, strokeWidth = 2.dp.toPx())
        drawCircle(c.accent, 4.dp.toPx(), center)
        drawCircle(c.accent, knob, tip)

        fun ring(labels: List<String>, alpha: Float, scale: Float, color: androidx.compose.ui.graphics.Color) {
            if (alpha <= 0.01f) return
            labels.forEachIndexed { i, text ->
                val t = Math.toRadians(i * 30.0)
                val rr = labelRadius * scale
                val layout = measurer.measure(text, labelStyle)
                val pos = Offset(
                    center.x + (rr * sin(t)).toFloat() - layout.size.width / 2f,
                    center.y - (rr * cos(t)).toFloat() - layout.size.height / 2f,
                )
                drawText(layout, color = color.copy(alpha = color.alpha * alpha), topLeft = pos)
            }
        }
        val hours = listOf("12") + (1..11).map { it.toString() }
        val minutes = (0 until 12).map { "%02d".format(it * 5) }
        fun rings(hc: androidx.compose.ui.graphics.Color, mc: androidx.compose.ui.graphics.Color) {
            ring(hours, 1f - minuteness, 1f + 0.12f * minuteness, hc)
            ring(minutes, minuteness, 0.88f + 0.12f * minuteness, mc)
        }
        rings(c.textPrimary, c.textPrimary)
        // Inside the knob, the number shows in the accent's text colour.
        clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(tip, knob)) }) { rings(c.onAccent, c.onAccent) }
    }
}
