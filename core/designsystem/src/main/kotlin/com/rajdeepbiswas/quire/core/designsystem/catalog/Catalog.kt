package com.rajdeepbiswas.quire.core.designsystem.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.CompletionCheck
import com.rajdeepbiswas.quire.core.designsystem.component.DialogSurface
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.ErrorState
import com.rajdeepbiswas.quire.core.designsystem.component.EventCard
import com.rajdeepbiswas.quire.core.designsystem.component.JournalDateHeader
import com.rajdeepbiswas.quire.core.designsystem.component.MonthGrid
import com.rajdeepbiswas.quire.core.designsystem.component.MonthHeader
import com.rajdeepbiswas.quire.core.designsystem.component.NavDestination
import com.rajdeepbiswas.quire.core.designsystem.component.NowIndicator
import com.rajdeepbiswas.quire.core.designsystem.component.PageSurface
import com.rajdeepbiswas.quire.core.designsystem.component.Priority
import com.rajdeepbiswas.quire.core.designsystem.component.PriorityBadge
import com.rajdeepbiswas.quire.core.designsystem.component.QuickCaptureButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireCard
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDivider
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireNavBar
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSegmentedControl
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSnackbar
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSwitch
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.component.SheetSurface
import com.rajdeepbiswas.quire.core.designsystem.component.SkeletonTaskRow
import com.rajdeepbiswas.quire.core.designsystem.component.TaskMeta
import com.rajdeepbiswas.quire.core.designsystem.component.TaskRow
import com.rajdeepbiswas.quire.core.designsystem.component.TimelineItem
import com.rajdeepbiswas.quire.core.designsystem.component.WeekStrip
import com.rajdeepbiswas.quire.core.designsystem.component.diaryTextStyle
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.DiaryFont
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireElevation
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import java.time.LocalDate
import java.time.YearMonth

/**
 * Design-system showcase (Phase 3 visual proof). Sample strings live only here — never in
 * release feature paths (brief §10.8).
 */
enum class CatalogSection(val title: String) {
    Foundations("Foundations"),
    Controls("Controls"),
    Tasks("Tasks & priority"),
    Calendar("Calendar & events"),
    Feedback("Feedback & overlays"),
    Diary("Diary"),
    HomePreview("Home — composition preview"),
}

private val FixedToday: LocalDate = LocalDate.of(2026, 12, 8)

@Composable
fun DesignSystemCatalog(modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(QuireTheme.colors.background)
            .verticalScroll(rememberScrollState()),
    ) {
        CatalogSection.entries.forEach { CatalogSectionContent(it) }
    }
}

@Composable
fun CatalogSectionContent(section: CatalogSection, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(QuireTheme.colors.background).padding(bottom = 24.dp)) {
        if (section != CatalogSection.HomePreview) {
            QuireTopBar(section.title, subtitle = "Quire design system", large = true)
        }
        when (section) {
            CatalogSection.Foundations -> Foundations()
            CatalogSection.Controls -> Controls()
            CatalogSection.Tasks -> TasksSection()
            CatalogSection.Calendar -> CalendarSection()
            CatalogSection.Feedback -> FeedbackSection()
            CatalogSection.Diary -> DiarySection()
            CatalogSection.HomePreview -> HomePreview()
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text.uppercase(), style = QuireTheme.typography.overline, color = QuireTheme.colors.textTertiary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp))
}

@Composable
private fun Padded(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Foundations() {
    val c = QuireTheme.colors
    val t = QuireTheme.typography
    Label("Neutrals — tone elevation")
    Padded {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Swatch("background", c.background); Swatch("surface1", c.surface1); Swatch("surface2", c.surface2)
            Swatch("surface3", c.surface3); Swatch("outline", c.outline); Swatch("outlineStrong", c.outlineStrong)
        }
    }
    Label("Text")
    Padded {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Swatch("primary", c.textPrimary); Swatch("secondary", c.textSecondary)
            Swatch("tertiary", c.textTertiary); Swatch("disabled", c.textDisabled)
        }
    }
    Label("Accent + semantic")
    Padded {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Swatch("accent", c.accent); Swatch("accentSoft", c.accentSoft); Swatch("P1 / overdue", c.priority1)
            Swatch("P2 / warning", c.priority2); Swatch("P3", c.priority3); Swatch("success", c.success)
            Swatch("paper", c.paper)
        }
    }
    Label("Type — Newsreader + Inter")
    Padded {
        Text("Display 40", style = t.display, color = c.textPrimary)
        Text("Headline large 30", style = t.headlineLarge, color = c.textPrimary)
        Text("Headline medium 24", style = t.headlineMedium, color = c.textPrimary)
        Text("Title large 20 — Inter semibold", style = t.titleLarge, color = c.textPrimary)
        Text("Title medium 16", style = t.titleMedium, color = c.textPrimary)
        Text("Body large 16 — the quick brown fox jumps over the lazy dog.", style = t.bodyLarge, color = c.textPrimary)
        Text("Body medium 14 — secondary copy sits a step back.", style = t.bodyMedium, color = c.textSecondary)
        Text("Label medium 12 · 09:30 – 10:15", style = t.labelMedium, color = c.textTertiary)
        Text("OVERLINE 11", style = t.overline, color = c.textTertiary)
        Text("Reading 17/28 — long-form notes use the serif so they read like a page, not a form.", style = t.reading, color = c.textPrimary)
    }
    Label("Spacing (4 dp grid) & radius")
    Padded {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            listOf(4, 8, 12, 16, 24, 32, 48).forEach { s ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(s.dp).background(c.accentSoft))
                    Text("$s", style = t.labelSmall, color = c.textTertiary)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(QuireTheme.shapes.xs to "4", QuireTheme.shapes.sm to "8", QuireTheme.shapes.md to "12", QuireTheme.shapes.lg to "16", QuireTheme.shapes.xl to "24").forEach { (shape, l) ->
                Box(Modifier.size(48.dp).clip(shape).background(c.surface3), contentAlignment = Alignment.Center) {
                    Text(l, style = t.labelSmall, color = c.textSecondary)
                }
            }
        }
    }
    Label("Icons — Lucide, 1.6 stroke")
    Padded {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            listOf(QuireIcons.Home, QuireIcons.Tasks, QuireIcons.Calendar, QuireIcons.Notes, QuireIcons.Diary, QuireIcons.Search,
                QuireIcons.Alarm, QuireIcons.Settings, QuireIcons.Bell, QuireIcons.Repeat, QuireIcons.Flag, QuireIcons.Tag,
                QuireIcons.Lock, QuireIcons.Fingerprint, QuireIcons.Sparkles, QuireIcons.Cloud, QuireIcons.Sync, QuireIcons.Font,
                QuireIcons.Smile, QuireIcons.Link, QuireIcons.Location, QuireIcons.Clock, QuireIcons.Delete, QuireIcons.Share)
                .forEach { QuireIconImage(it, null, tint = c.textSecondary, size = 22.dp) }
        }
    }
}

@Composable
private fun Swatch(name: String, color: Color) {
    val c = QuireTheme.colors
    Column(Modifier.width(104.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(44.dp).clip(QuireTheme.shapes.sm).background(color)
            .then(Modifier.padding(0.dp)))
        Text(name, style = QuireTheme.typography.labelSmall, color = c.textSecondary)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Controls() {
    Label("Buttons")
    Padded {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuireButton("Save", {})
            QuireButton("Secondary", {}, variant = ButtonVariant.Secondary)
            QuireButton("Ghost", {}, variant = ButtonVariant.Ghost)
            QuireButton("Delete", {}, variant = ButtonVariant.Destructive, leadingIcon = QuireIcons.Delete)
            QuireButton("Saving", {}, loading = true)
            QuireButton("Disabled", {}, enabled = false)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            QuickCaptureButton({})
            QuickCaptureButton({}, label = "Capture")
            QuireIconButton(QuireIcons.Search, "Search", {})
            QuireIconButton(QuireIcons.Alarm, "Alarms", {})
        }
    }
    Label("Text fields")
    Padded {
        var text by remember { mutableStateOf("Review quarterly plan") }
        QuireTextField(text, { text = it }, label = "Title", leadingIcon = QuireIcons.Edit)
        QuireTextField("", {}, label = "Location", placeholder = "Add a place")
        QuireTextField("25:61", {}, label = "Time", errorText = "Enter a valid time")
    }
    Label("Chips, toggles, segmented")
    Padded {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuireChip("Today", selected = true, onClick = {})
            QuireChip("Tomorrow", selected = false, onClick = {})
            QuireChip("Repeat", selected = false, onClick = {}, leadingIcon = QuireIcons.Repeat)
            QuireChip("Work", selected = false, onClick = {}, leadingIcon = QuireIcons.Tag)
        }
        var seg by remember { mutableIntStateOf(1) }
        QuireSegmentedControl(listOf("Month", "Week", "Day"), seg, { seg = it }, Modifier.fillMaxWidth())
        QuireSegmentedControl(listOf("Light", "Dark", "System"), 2, {}, Modifier.fillMaxWidth())
    }
    var on by remember { mutableStateOf(true) }
    SettingRow("Alarm-grade reminders", subtitle = "Ring at the exact time, even when idle", icon = QuireIcons.BellRing) {
        QuireSwitch(on, { on = it })
    }
    SettingRow("Daily brief", subtitle = "Morning summary at 07:30", icon = QuireIcons.Sparkles) {
        QuireSwitch(false, {})
    }
}

@Composable
private fun TasksSection() {
    val c = QuireTheme.colors
    Label("Priority — bars + label, never colour alone")
    Padded {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            PriorityBadge(Priority.P1); PriorityBadge(Priority.P2); PriorityBadge(Priority.P3)
            Text("P4 shows nothing", style = QuireTheme.typography.labelSmall, color = c.textTertiary)
        }
        Row {
            CompletionCheck(false, {}, priority = Priority.P1)
            CompletionCheck(false, {}, priority = Priority.P2)
            CompletionCheck(false, {}, priority = Priority.P3)
            CompletionCheck(false, {})
            CompletionCheck(true, {})
        }
    }
    SectionHeader("Overdue", count = 1, tone = c.overdue, expanded = true, onToggle = {})
    TaskRow("Pay electricity bill", false, {}, {}, priority = Priority.P1, overdue = true,
        meta = TaskMeta(timeLabel = "Yesterday 18:00", hasReminder = true, listName = "Home"))
    SectionHeader("Today", count = 3, expanded = true, onToggle = {})
    TaskRow("Submit Salesforce assessment", false, {}, {}, priority = Priority.P2,
        meta = TaskMeta(timeLabel = "14:00", hasReminder = true, listName = "Work"))
    TaskRow("Read two chapters", false, {}, {}, priority = Priority.P3,
        meta = TaskMeta(subtasks = "1/2", repeats = true))
    TaskRow("Call Maa", true, {}, {})
    SectionHeader("Unscheduled", count = 2, expanded = false, onToggle = {})
}

@Composable
private fun CalendarSection() {
    Label("Week strip (Home)")
    WeekStrip(
        days = (0..6).map { FixedToday.minusDays(1).plusDays(it.toLong()) },
        today = FixedToday,
        selected = FixedToday.plusDays(2),
        onSelect = {},
        markers = setOf(FixedToday, FixedToday.plusDays(1), FixedToday.plusDays(4)),
    )
    Label("Month grid (Calendar + date picker)")
    Padded {
        MonthHeader(YearMonth.from(FixedToday), {}, {})
        MonthGrid(YearMonth.from(FixedToday), FixedToday, FixedToday.plusDays(3), {},
            markers = setOf(FixedToday, FixedToday.plusDays(1), FixedToday.plusDays(9)))
    }
    Label("Events & timeline")
    Padded {
        EventCard("Design review", "10:00 – 11:00", {}, location = "Room 4B", repeats = true)
        EventCard("Team call", "16:00 – 16:30", {}, emphasized = true)
    }
    Spacer(Modifier.height(10.dp))
    TimelineItem("09:30") { TaskRow("Stand-up notes", false, {}, {}, meta = TaskMeta(listName = "Work")) }
    TimelineItem("10:00", isNow = true) { Box(Modifier.padding(start = 12.dp, end = 20.dp)) { EventCard("Design review", "10:00 – 11:00", {}) } }
    Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { NowIndicator() }
}

@Composable
private fun FeedbackSection() {
    EmptyState(QuireIcons.Inbox, "A clear day", "Nothing scheduled. Capture something or enjoy the quiet.", actionLabel = "Add a task", onAction = {})
    Padded {
        ErrorState("Couldn't sync", "Your changes are safe on this phone. We'll retry automatically.", {})
        ErrorState("You're offline", "Everything still works. Sync resumes when you're back.", {}, offline = true)
    }
    Label("Loading")
    SkeletonTaskRow(); SkeletonTaskRow()
    Label("Snackbar with undo")
    QuireSnackbar("Task completed", actionLabel = "Undo", onAction = {})
    Label("Dialog")
    Padded {
        DialogSurface("Delete this event?", "All future occurrences will be removed. You can undo for a few seconds.",
            "Delete", {}, "Cancel", {}, destructive = true)
    }
    Label("Bottom sheet")
    SheetSurface {
        Text("Remind me", style = QuireTheme.typography.titleLarge, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("At time", "5 min", "15 min", "30 min", "1 hour", "1 day").forEachIndexed { i, l ->
                QuireChip(l, selected = i == 3 || i == 4, onClick = {})
            }
        }
        SettingRow("Ring as alarm", icon = QuireIcons.Alarm) { QuireSwitch(true, {}) }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DiarySection() {
    Padded {
        PageSurface(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                JournalDateHeader(FixedToday, "22:41 · 186 words", mood = "🌙")
                Text(
                    "Long day, but a good one. The design system finally feels like ours — quiet, warm, a little bookish. " +
                        "Tomorrow: start the foundation and keep the evenings for reading. ✨",
                    style = diaryTextStyle(DiaryFont.ModernSerif),
                )
            }
        }
    }
    Label("Diary fonts")
    Padded {
        DiaryFont.entries.forEach { f ->
            QuireCard(Modifier.fillMaxWidth(), elevation = QuireElevation.Level1) {
                Text(f.label.uppercase(), style = QuireTheme.typography.overline, color = QuireTheme.colors.textTertiary)
                Spacer(Modifier.height(6.dp))
                Text("Some days are pages, some are chapters.", style = diaryTextStyle(f, 17f, 1.5f).copy(color = QuireTheme.colors.textPrimary))
            }
        }
    }
}

@Composable
private fun HomePreview() {
    val c = QuireTheme.colors
    Column(Modifier.fillMaxWidth().background(c.background)) {
        QuireTopBar("Tuesday, 8 Dec", subtitle = "Good evening, Raj", large = true) {
            QuireIconButton(QuireIcons.Search, "Search", {})
            QuireIconButton(QuireIcons.Alarm, "Alarms", {})
            QuireIconButton(QuireIcons.Account, "Account and settings", {})
        }
        WeekStrip((0..6).map { FixedToday.minusDays(1).plusDays(it.toLong()) }, FixedToday, FixedToday, {},
            markers = setOf(FixedToday, FixedToday.plusDays(1), FixedToday.plusDays(3)))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuireCard(Modifier.weight(1f)) {
                Text("TODAY", style = QuireTheme.typography.overline, color = c.textTertiary)
                Text("3 of 7", style = QuireTheme.typography.headlineMedium, color = c.textPrimary)
                Text("done", style = QuireTheme.typography.bodySmall, color = c.textSecondary)
            }
            QuireCard(Modifier.weight(1.6f), elevation = QuireElevation.Level1) {
                Text("NEXT · IN 25 MIN", style = QuireTheme.typography.overline, color = c.accent)
                Text("Team call", style = QuireTheme.typography.titleMedium, color = c.textPrimary)
                Text("16:00 – 16:30", style = QuireTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
        SectionHeader("Overdue", count = 1, tone = c.overdue, expanded = true, onToggle = {})
        TaskRow("Pay electricity bill", false, {}, {}, priority = Priority.P1, overdue = true,
            meta = TaskMeta(timeLabel = "Yesterday", hasReminder = true))
        SectionHeader("Today", count = 4)
        TimelineItem("14:00") { TaskRow("Submit assessment", false, {}, {}, priority = Priority.P2, meta = TaskMeta(listName = "Work")) }
        TimelineItem("16:00") { Box(Modifier.padding(start = 12.dp, end = 20.dp, top = 4.dp, bottom = 4.dp)) { EventCard("Team call", "16:00 – 16:30", {}) } }
        TimelineItem(null) { TaskRow("Read two chapters", false, {}, {}, meta = TaskMeta(subtasks = "1/2", repeats = true)) }
        QuireDivider(Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("2 tasks need a date", style = QuireTheme.typography.titleSmall, color = c.textPrimary)
                Text("Give them a day so nothing slips", style = QuireTheme.typography.bodySmall, color = c.textTertiary)
            }
            QuickCaptureButton({})
        }
        QuireNavBar(
            listOf(
                NavDestination("Home", QuireIcons.Home), NavDestination("Tasks", QuireIcons.Tasks),
                NavDestination("Calendar", QuireIcons.Calendar), NavDestination("Notes", QuireIcons.Notes),
                NavDestination("Diary", QuireIcons.Diary),
            ),
            selectedIndex = 0, onSelect = {},
        )
    }
}
