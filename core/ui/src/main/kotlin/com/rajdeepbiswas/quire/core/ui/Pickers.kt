@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.rajdeepbiswas.quire.core.ui

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.MonthGrid
import com.rajdeepbiswas.quire.core.designsystem.component.MonthHeader
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSegmentedControl
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireClockPicker
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.domain.RRule
import com.rajdeepbiswas.quire.core.domain.Recurrence
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

@Composable
private fun SheetTitle(text: String) = Text(
    text, style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary,
    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
)

@Composable
private fun SheetActions(onClear: (() -> Unit)?, clearLabel: String, onSave: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onClear != null) QuireButton(clearLabel, onClear, Modifier.weight(1f), variant = ButtonVariant.Secondary)
        QuireButton("Save", onSave, Modifier.weight(1f))
    }
}

/** Date sheet: quick picks + month grid. [onPick] null = remove date. */
@Composable
fun DatePickerSheet(
    initial: LocalDate?,
    today: LocalDate,
    onPick: (LocalDate?) -> Unit,
    onDismiss: () -> Unit,
    weekStart: DayOfWeek = DayOfWeek.MONDAY,
    allowClear: Boolean = true,
) {
    var month by remember { mutableStateOf(YearMonth.from(initial ?: today)) }
    var selected by remember { mutableStateOf(initial ?: today) }
    QuireBottomSheet(onDismiss) {
        SheetTitle("Date")
        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuireChip("Today", selected == today, { onPick(today) })
            QuireChip("Tomorrow", selected == today.plusDays(1), { onPick(today.plusDays(1)) })
            val nextWeek = today.with(TemporalAdjusters.next(weekStart))
            QuireChip("Next week", selected == nextWeek, { onPick(nextWeek) })
        }
        MonthHeader(month, { month = month.minusMonths(1) }, { month = month.plusMonths(1) }, Modifier.padding(top = 8.dp))
        MonthGrid(month, today, selected, { selected = it }, Modifier.padding(horizontal = 12.dp), weekStart = weekStart)
        SheetActions(if (allowClear) ({ onPick(null) }) else null, "No date") { onPick(selected) }
    }
}

/** Time sheet: presets + keyboard time input. [onPick] null = no time (all-day). */
@Composable
fun TimePickerSheet(initial: LocalTime?, onPick: (LocalTime?) -> Unit, onDismiss: () -> Unit, allowClear: Boolean = true) {
    val start = initial ?: LocalTime.of(9, 0)
    var hour by remember { mutableIntStateOf(start.hour) }
    var minute by remember { mutableIntStateOf(start.minute) }
    QuireBottomSheet(onDismiss) {
        SheetTitle("Time")
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Morning" to LocalTime.of(9, 0), "Noon" to LocalTime.NOON, "Afternoon" to LocalTime.of(15, 0), "Evening" to LocalTime.of(18, 0), "Night" to LocalTime.of(21, 0))) { (label, t) ->
                QuireChip("$label · ${Format.time(t)}", hour == t.hour && minute == t.minute, { hour = t.hour; minute = t.minute })
            }
        }
        Spacer(Modifier.height(8.dp))
        QuireClockPicker(hour, minute, { h, m -> hour = h; minute = m })
        Spacer(Modifier.height(8.dp))
        SheetActions(if (allowClear) ({ onPick(null) }) else null, "No time") { onPick(LocalTime.of(hour, minute)) }
    }
}

val REMINDER_PRESETS = listOf(0, 5, 10, 15, 30, 60, 1440)
const val MAX_REMINDERS = 5

/** Reminders sheet (docs/03-screens.md §6): preset offsets, custom minutes, delivery mode. */
@Composable
fun ReminderSheet(
    selected: List<Int>,
    mode: DeliveryMode?,
    onDone: (List<Int>, DeliveryMode?) -> Unit,
    onDismiss: () -> Unit,
) {
    val chosen = remember { mutableStateListOf<Int>().apply { addAll(selected) } }
    var custom by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var delivery by remember { mutableStateOf(mode ?: DeliveryMode.Notification) }
    fun toggle(m: Int) {
        error = null
        when {
            m in chosen -> chosen.remove(m)
            chosen.size >= MAX_REMINDERS -> error = "Up to $MAX_REMINDERS reminders"
            else -> chosen.add(m)
        }
    }
    QuireBottomSheet(onDismiss) {
        SheetTitle("Reminders")
        FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (REMINDER_PRESETS + chosen.filter { it !in REMINDER_PRESETS }).distinct().forEach { m ->
                QuireChip(Format.offset(m).removeSuffix(" before"), m in chosen, { toggle(m) })
            }
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuireTextField(
                custom, { custom = it.filter(Char::isDigit).take(5); error = null }, Modifier.weight(1f),
                placeholder = "Custom minutes before", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), errorText = error,
                onImeAction = { custom.toIntOrNull()?.let { m -> if (m in chosen) error = "Already added" else toggle(m) }; custom = "" },
            )
            QuireButton("Add", { custom.toIntOrNull()?.let { m -> if (m in chosen) error = "Already added" else toggle(m) }; custom = "" }, variant = ButtonVariant.Secondary)
        }
        Text("Deliver as", style = QuireTheme.typography.labelMedium, color = QuireTheme.colors.textSecondary, modifier = Modifier.padding(horizontal = 20.dp))
        DeliveryPicker(delivery, { delivery = it }, Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        SheetActions({ onDone(emptyList(), null) }, "Clear") {
            custom.toIntOrNull()?.let { m -> if (m !in chosen && chosen.size < MAX_REMINDERS) chosen.add(m) }
            onDone(chosen.sorted(), delivery)
        }
    }
}

private fun matchesPreset(current: RRule?, preset: RRule, start: LocalDate): Boolean {
    if (current == null) return false
    if (current == preset) return true
    if (current.interval != preset.interval || current.freq != preset.freq || current.count != null || current.until != null || current.byMonth.isNotEmpty()) return false
    if (preset.freq == RRule.Freq.MONTHLY && preset.byDay.isEmpty() && preset.byMonthDay.isEmpty()) {
        return current.byDay.isEmpty() && current.byMonthDay == listOf(start.dayOfMonth)
    }
    if (preset.freq == RRule.Freq.WEEKLY && preset.byDay.isEmpty() && preset.byMonthDay.isEmpty()) {
        return current.byMonthDay.isEmpty() && current.byDay == listOf(RRule.WeekdayNum(null, start.dayOfWeek))
    }
    return false
}

/** Repeat sheet: common presets + custom interval/frequency/weekdays. [onPick] null = does not repeat. */
@Composable
fun RepeatSheet(rule: String?, start: LocalDate, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    val current = rule?.let(RRule::parse)
    val weekdays = DayOfWeek.entries.take(5)
    val locale = LocalConfiguration.current.locales[0]
    val presets = listOf(
        "Daily" to RRule(RRule.Freq.DAILY),
        "Weekdays" to RRule(RRule.Freq.WEEKLY, byDay = weekdays.map { RRule.WeekdayNum(null, it) }),
        "Weekly on ${start.dayOfWeek.getDisplayName(TextStyle.FULL, locale)}" to RRule(RRule.Freq.WEEKLY),
        "Monthly on day ${start.dayOfMonth}" to RRule(RRule.Freq.MONTHLY),
        "Yearly" to RRule(RRule.Freq.YEARLY),
    )
    var custom by remember { mutableStateOf(current != null && presets.none { (_, r) -> matchesPreset(current, r, start) }) }
    var freq by remember { mutableStateOf(current?.freq ?: RRule.Freq.WEEKLY) }
    var interval by remember { mutableStateOf((current?.interval ?: 1).toString()) }
    val days = remember { mutableStateListOf<DayOfWeek>().apply { addAll(current?.byDay?.filter { it.ordinal == null }?.map { it.day } ?: listOf(start.dayOfWeek)) } }
    QuireBottomSheet(onDismiss) {
        SheetTitle("Repeat")
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuireChip("Never", current == null && !custom, { onPick(null) })
                presets.forEach { (label, r) -> QuireChip(label, !custom && matchesPreset(current, r, start), { onPick(r.toString()) }) }
                QuireChip("Custom…", custom, { custom = true })
            }
            if (custom) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Every", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textPrimary)
                    QuireTextField(interval, { interval = it.filter(Char::isDigit).take(3) }, Modifier.weight(0.4f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    QuireSegmentedControl(listOf("Day", "Week", "Month", "Year"), freq.ordinal, { freq = RRule.Freq.entries[it] }, Modifier.weight(1.6f))
                }
                if (freq == RRule.Freq.WEEKLY) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DayOfWeek.entries.forEach { d ->
                            QuireChip(d.getDisplayName(TextStyle.SHORT, locale), d in days, { if (d in days) { if (days.size > 1) days.remove(d) } else days.add(d) }, showCheck = false)
                        }
                    }
                }
                val built = RRule(
                    freq,
                    interval = interval.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    byDay = if (freq == RRule.Freq.WEEKLY) DayOfWeek.entries.filter { it in days }.map { RRule.WeekdayNum(null, it) } else emptyList(),
                    byMonthDay = if (freq == RRule.Freq.MONTHLY || freq == RRule.Freq.YEARLY) current?.byMonthDay.orEmpty() else emptyList(),
                    byMonth = if (freq == RRule.Freq.YEARLY) current?.byMonth.orEmpty() else emptyList(),
                    count = current?.count,
                    until = current?.until,
                )
                Text(Recurrence.describe(built), style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.textSecondary)
                SheetActions(null, "") { onPick(built.toString()) }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Short label for a stored RRULE. */
fun repeatLabel(rule: String?): String = rule?.let(RRule::parse)?.let(Recurrence::describe) ?: "Never"

private val DELIVERY = listOf(DeliveryMode.Notification, DeliveryMode.Alarm, DeliveryMode.Both)

/** Notification / Alarm / Both, with a one-line explanation of the choice. */
@Composable
fun DeliveryPicker(value: DeliveryMode, onChange: (DeliveryMode) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        QuireSegmentedControl(listOf("Notification", "Alarm", "Both"), DELIVERY.indexOf(value).coerceAtLeast(0), { onChange(DELIVERY[it]) })
        Text(deliveryHint(value), style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.textTertiary)
    }
}

fun deliveryHint(mode: DeliveryMode): String = when (mode) {
    DeliveryMode.Notification -> "A notification with Done and Snooze."
    DeliveryMode.Alarm -> "Rings full-screen like an alarm clock, even on silent."
    DeliveryMode.Both -> "Rings like an alarm and leaves a notification."
}

/** "10 min before · Alarm" style summary for reminder rows. */
fun reminderSummary(offsets: List<Int>, mode: DeliveryMode?): String {
    if (offsets.isEmpty()) return "None"
    val m = when (mode) {
        DeliveryMode.Alarm -> " · Alarm"
        DeliveryMode.Both -> " · Alarm + notification"
        else -> ""
    }
    return offsets.sorted().joinToString { Format.offset(it) } + m
}
