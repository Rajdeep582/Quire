package com.rajdeepbiswas.quire.feature.settings

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.layout.FlowRow
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.data.repository.AccountRepository
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDialog
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDivider
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSegmentedControl
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSnackbarHost
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSwitch
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.AccentPreference
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.SyncState
import com.rajdeepbiswas.quire.core.model.ThemePreference
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.ReliabilityKey
import com.rajdeepbiswas.quire.core.notifications.ReliabilityChecker
import com.rajdeepbiswas.quire.core.ui.Format
import com.rajdeepbiswas.quire.core.ui.DeliveryPicker
import com.rajdeepbiswas.quire.core.ui.ReminderSheet
import com.rajdeepbiswas.quire.core.ui.TimePickerSheet
import com.rajdeepbiswas.quire.core.ui.relativeAgo
import java.time.DayOfWeek
import java.time.LocalTime

@Composable
fun SettingsRoute(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val snackbar = remember { SnackbarHostState() }
    var sheet by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var exportDiary by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshReliability() }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); viewModel.clearMessage() } }
    val exportJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { viewModel.export(it, AccountRepository.Format.Json, exportDiary) } }
    val exportMd = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri -> uri?.let { viewModel.export(it, AccountRepository.Format.Markdown, exportDiary) } }
    val c = QuireTheme.colors
    val s = state.synced
    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            QuireTopBar(stringResource(R.string.settings_title), navigation = { QuireIconButton(QuireIcons.Back, stringResource(R.string.settings_back), navigator::back) })

            SectionHeader(stringResource(R.string.settings_appearance))
            val themes = listOf(ThemePreference.Light, ThemePreference.Dark, ThemePreference.System)
            QuireSegmentedControl(
                listOf(stringResource(R.string.settings_theme_light), stringResource(R.string.settings_theme_dark), stringResource(R.string.settings_theme_system)),
                themes.indexOf(state.preferences.theme), { viewModel.setTheme(themes[it]) },
                Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp),
            )
            FlowRow(Modifier.padding(horizontal = QuireTheme.spacing.screen), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentPreference.entries.forEach { a -> QuireChip(a.name, state.preferences.accent == a, { viewModel.setAccent(a) }) }
            }

            QuireDivider(Modifier.padding(top = 16.dp))
            SectionHeader("Defaults")
            SettingRow("Default reminders", icon = QuireIcons.Bell, subtitle = s.defaultReminderOffsets.sorted().joinToString { Format.offset(it) }.ifEmpty { "None" }, onClick = { sheet = "reminders" })
            SettingRow("Deliver reminders as", icon = QuireIcons.BellRing)
            DeliveryPicker(
                s.defaultDeliveryMode, { m -> viewModel.updateSynced { it.copy(defaultDeliveryMode = m) } },
                Modifier.fillMaxWidth().padding(start = 56.dp, end = QuireTheme.spacing.screen, bottom = 8.dp),
            )
            val weekDays = listOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
            SettingRow("Week starts on", icon = QuireIcons.CalendarDays)
            QuireSegmentedControl(
                listOf("Monday", "Saturday", "Sunday"), weekDays.indexOf(s.weekStart).coerceAtLeast(0),
                { i -> viewModel.updateSynced { it.copy(weekStart = weekDays[i]) } },
                Modifier.fillMaxWidth().padding(start = 56.dp, end = QuireTheme.spacing.screen, bottom = 8.dp),
            )

            QuireDivider(Modifier.padding(top = 8.dp))
            SectionHeader("Notifications")
            SettingRow(
                "Reliability check", icon = if (state.reliabilityIssues > 0) QuireIcons.Warning else QuireIcons.CircleCheck,
                subtitle = when (state.reliabilityIssues) {
                    0 -> "Reminders and alarms will arrive on time"
                    1 -> "1 setting may delay reminders"
                    else -> "${state.reliabilityIssues} settings may delay reminders"
                },
                onClick = { navigator.navigate(ReliabilityKey) },
            )
            SettingRow(
                "Daily brief notification", icon = QuireIcons.Sun, subtitle = s.briefTime?.let { "Every day at ${Format.time(it)}" } ?: "Off",
                onClick = { sheet = "brief" },
                trailing = { QuireSwitch(s.briefTime != null, { on -> viewModel.updateSynced { it.copy(briefTime = if (on) LocalTime.of(7, 30) else null) } }) },
            )

            // Diary section hidden while diary security is off (owner decision 2026-12-09):
            // QuireDivider(Modifier.padding(top = 8.dp))
            // SectionHeader("Diary")
            // Diary security is switched off for now (owner decision 2026-12-09); row returns with it.
            // SettingRow("Diary security", icon = QuireIcons.Lock, subtitle = "Passphrase, fingerprint unlock, auto-lock, recovery key", onClick = { navigator.switchTo(TopLevel.Diary) })

            QuireDivider(Modifier.padding(top = 8.dp))
            SectionHeader("AI (optional)")
            Text(
                "Off by default. When on, only the text you type in quick capture or your rule-based daily brief is sent to Google Gemini through Quire's server. Diary entries are never sent. On Gemini's free tier, Google may use prompts to improve its products and reviewers may read them — leave these off if that isn't acceptable.",
                style = QuireTheme.typography.bodySmall, color = c.textTertiary, modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen),
            )
            SettingRow("Smarter quick capture", icon = QuireIcons.Sparkles, subtitle = "Understands phrasing the built-in parser can't", trailing = {
                QuireSwitch(s.aiCapture, { on -> viewModel.updateSynced { it.copy(aiCapture = on) } })
            })
            SettingRow("Warmer daily brief", icon = QuireIcons.Sparkles, subtitle = "Rewrites the Home brief in natural language", trailing = {
                QuireSwitch(s.aiBrief, { on -> viewModel.updateSynced { it.copy(aiBrief = on) } })
            })

            QuireDivider(Modifier.padding(top = 8.dp))
            SectionHeader(stringResource(R.string.settings_sync))
            val st = state.sync
            SettingRow(
                title = when (st.state) {
                    SyncState.Syncing -> stringResource(R.string.settings_sync_running)
                    SyncState.Offline -> stringResource(R.string.settings_sync_offline)
                    SyncState.Error -> stringResource(R.string.settings_sync_error)
                    SyncState.Idle -> st.lastSuccessAtMillis?.let { stringResource(R.string.settings_sync_last, relativeAgo(it, state.nowMillis)) } ?: stringResource(R.string.settings_sync_never)
                },
                subtitle = if (st.pendingChanges > 0) pluralStringResource(R.plurals.settings_sync_pending, st.pendingChanges, st.pendingChanges) else null,
                icon = when (st.state) { SyncState.Offline -> QuireIcons.CloudOff; SyncState.Error -> QuireIcons.Warning; else -> QuireIcons.Cloud },
            ) { QuireButton(stringResource(R.string.settings_sync_now), viewModel::syncNow, variant = ButtonVariant.Secondary, loading = st.state == SyncState.Syncing) }

            QuireDivider(Modifier.padding(top = 8.dp))
            SectionHeader(stringResource(R.string.settings_account))
            state.email?.let { SettingRow(title = stringResource(R.string.settings_signed_in_as, it), icon = QuireIcons.Account) }
            SettingRow("Export my data", icon = QuireIcons.Download, subtitle = "JSON or Markdown file", onClick = { sheet = "export" })
            SettingRow(stringResource(R.string.settings_sign_out), icon = QuireIcons.SignOut, onClick = if (state.signingOut) null else ({ viewModel.signOut() }))
            SettingRow("Delete account", icon = QuireIcons.Delete, subtitle = "Permanently removes your cloud data", onClick = { confirmDelete = true })

            QuireDivider(Modifier.padding(top = 8.dp))
            SectionHeader(stringResource(R.string.settings_about))
            val context = LocalContext.current
            val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "—"
            SettingRow(stringResource(R.string.settings_version, version), icon = QuireIcons.Info)
            SettingRow("Open-source licences", icon = QuireIcons.Description, onClick = { sheet = "licences" })
            Spacer(Modifier.height(48.dp))
        }
        QuireSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }
    when (sheet) {
        "reminders" -> ReminderSheet(s.defaultReminderOffsets, s.defaultDeliveryMode, { o, m -> viewModel.updateSynced { it.copy(defaultReminderOffsets = o, defaultDeliveryMode = m ?: DeliveryMode.Notification) }; sheet = null }, { sheet = null })
        "brief" -> TimePickerSheet(s.briefTime ?: LocalTime.of(7, 30), { t -> viewModel.updateSynced { it.copy(briefTime = t) }; sheet = null }, { sheet = null })
        "export" -> QuireBottomSheet({ sheet = null }) {
            Text("Export my data", style = QuireTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            SettingRow(
                "Include diary", subtitle = if (state.diaryUnlocked) "Anyone with the file can read it" else "Unlock your diary first to include it",
                icon = QuireIcons.Diary, trailing = { QuireSwitch(exportDiary && state.diaryUnlocked, { exportDiary = it }, enabled = state.diaryUnlocked) },
            )
            Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuireButton("JSON", { sheet = null; exportJson.launch("quire-export.json") }, Modifier.weight(1f), variant = ButtonVariant.Secondary)
                QuireButton("Markdown", { sheet = null; exportMd.launch("quire-export.md") }, Modifier.weight(1f), variant = ButtonVariant.Secondary)
            }
        }
        "licences" -> QuireBottomSheet({ sheet = null }) {
            Text("Open-source licences", style = QuireTheme.typography.titleMedium, color = c.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            LICENCES.forEach { (name, lic) -> SettingRow(name, subtitle = lic) }
            Spacer(Modifier.height(24.dp))
        }
    }
    state.pendingSignOut?.let { count ->
        QuireDialog(
            stringResource(R.string.settings_sign_out_pending_title), pluralStringResource(R.plurals.settings_sign_out_pending_body, count, count),
            stringResource(R.string.settings_sign_out_anyway), { viewModel.signOut(force = true) }, viewModel::dismissSignOut,
            dismissLabel = stringResource(R.string.settings_cancel), destructive = true,
        )
    }
    var deleteStarted by remember { mutableStateOf(false) }
    LaunchedEffect(state.deleting) {
        if (state.deleting) deleteStarted = true
        else if (deleteStarted) {
            deleteStarted = false
            confirmDelete = false
        }
    }
    if (confirmDelete) {
        QuireDialog(
            "Delete your account?", "This permanently deletes your account and everything synced to the cloud, on every device. Export first if you want a copy.",
            if (state.deleting) "Deleting…" else "Delete forever", { if (!state.deleting) viewModel.deleteAccount() }, { if (!state.deleting) confirmDelete = false }, destructive = true,
        )
    }
}

private val LICENCES = listOf(
    "AndroidX, Jetpack Compose, Room, WorkManager, DataStore, Navigation 3, Biometric" to "Apache License 2.0",
    "Kotlin, kotlinx.coroutines, kotlinx.serialization" to "Apache License 2.0",
    "Dagger Hilt" to "Apache License 2.0",
    "supabase-kt, Ktor" to "MIT / Apache License 2.0",
    "Google Tink" to "Apache License 2.0",
    "Bouncy Castle" to "MIT-style Bouncy Castle Licence",
    "Lucide icons" to "ISC License",
    "Inter, Newsreader, EB Garamond, Caveat, Courier Prime" to "SIL Open Font License 1.1",
)

/** Settings › Reliability check (docs/04-reminders.md §8). */
@Composable
fun ReliabilityRoute(viewModel: ReliabilityViewModel = hiltViewModel()) {
    val checks by viewModel.checks.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refresh() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background).verticalScroll(rememberScrollState())) {
        QuireTopBar("Reliability check", subtitle = "Make sure reminders and alarms arrive on time", navigation = { QuireIconButton(QuireIcons.Back, "Back", navigator::back) })
        checks.forEach { ch ->
            SettingRow(
                ch.title, subtitle = ch.detail, icon = if (ch.ok) QuireIcons.CircleCheck else QuireIcons.Warning,
                onClick = if (ch.ok || ch.fix == null) null else ({
                    if (ch.id == ReliabilityChecker.Id.Notifications && Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else runCatching { context.startActivity(ch.fix) }
                }),
                trailing = { if (!ch.ok && ch.fix != null) Text("Fix", style = QuireTheme.typography.labelLarge, color = QuireTheme.colors.accent) else QuireIconImage(QuireIcons.Check, null, tint = QuireTheme.colors.success) },
            )
        }
        Text(
            "Emulators and some phones stop background apps aggressively. If a reminder is late, open this screen and fix anything marked with !.",
            style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(QuireTheme.spacing.screen),
        )
    }
}
