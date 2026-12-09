package com.rajdeepbiswas.quire.feature.auth

import com.rajdeepbiswas.quire.core.ui.DeliveryPicker
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.FlowRow
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.data.repository.SettingsRepository
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSegmentedControl
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.SyncedSettings
import com.rajdeepbiswas.quire.core.notifications.ReliabilityChecker
import com.rajdeepbiswas.quire.core.ui.Format
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import javax.inject.Inject

private val SLIDES = listOf(
    "Everything for your day, in one calm place" to "Tasks, calendar, reminders, alarms, notes and a private diary — together, and quiet.",
    "Write it the way you'd say it" to "\"Pay rent every 5th 10am remind 1 day before\" becomes a repeating task with a reminder.",
    "Yours, everywhere — private where it matters" to "Everything syncs to your account, so nothing is lost if you change phones. Your diary is encrypted before it leaves this one.",
)

/** Typographic welcome (3 slides, skippable) shown before sign-in on first launch (docs/03-screens.md §14). */
@Composable
fun WelcomeRoute(onContinue: () -> Unit) {
    val pager = rememberPagerState { SLIDES.size }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background).safeDrawingPadding().padding(QuireTheme.spacing.screen)) {
        Row(Modifier.fillMaxWidth()) {
            Text("Quire", style = QuireTheme.typography.titleLarge, color = QuireTheme.colors.textPrimary)
            Spacer(Modifier.weight(1f))
            QuireButton("Skip", onContinue, variant = ButtonVariant.Ghost)
        }
        HorizontalPager(pager, Modifier.weight(1f)) { i ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                Text(SLIDES[i].first, style = QuireTheme.typography.display, color = QuireTheme.colors.textPrimary)
                Spacer(Modifier.height(16.dp))
                Text(SLIDES[i].second, style = QuireTheme.typography.reading, color = QuireTheme.colors.textSecondary)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(SLIDES.size) { i ->
                Box(Modifier.padding(end = 6.dp).size(if (i == pager.currentPage) 10.dp else 6.dp).clip(CircleShape).background(if (i == pager.currentPage) QuireTheme.colors.accent else QuireTheme.colors.surface3))
            }
            Spacer(Modifier.weight(1f))
            QuireButton(if (pager.currentPage == SLIDES.lastIndex) "Get started" else "Next", {
                if (pager.currentPage == SLIDES.lastIndex) onContinue() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            })
        }
    }
}

@HiltViewModel
class SetupViewModel @Inject constructor(private val settings: SettingsRepository, private val prefs: PreferencesRepository) : ViewModel() {
    val synced: StateFlow<SyncedSettings> = settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, SyncedSettings())
    fun update(change: (SyncedSettings) -> SyncedSettings) = viewModelScope.launch { settings.update(change) }
    fun finish() = viewModelScope.launch { prefs.setOnboarded(true) }
}

/** After first sign-in: defaults → permission rationale → Home. */
@Composable
fun SetupRoute(viewModel: SetupViewModel = hiltViewModel(), checker: ReliabilityCheckerHolder = hiltViewModel()) {
    val s by viewModel.synced.collectAsStateWithLifecycle()
    var step by rememberSaveable { mutableIntStateOf(0) }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { step = 2 }
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background).safeDrawingPadding().padding(QuireTheme.spacing.screen), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(32.dp))
        when (step) {
            0 -> {
                Text("A few defaults", style = QuireTheme.typography.headlineLarge, color = QuireTheme.colors.textPrimary)
                Text("You can change these any time in Settings.", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textSecondary)
                Text("Remind me", style = QuireTheme.typography.labelLarge, color = QuireTheme.colors.textSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 10, 30, 60).forEach { m -> QuireChip(Format.offset(m).removeSuffix(" before"), s.defaultReminderOffsets == listOf(m), { viewModel.update { it.copy(defaultReminderOffsets = listOf(m)) } }) }
                }
                Text("Deliver reminders as", style = QuireTheme.typography.labelLarge, color = QuireTheme.colors.textSecondary)
                DeliveryPicker(s.defaultDeliveryMode, { m -> viewModel.update { it.copy(defaultDeliveryMode = m) } }, Modifier.fillMaxWidth())
                Text("Week starts on", style = QuireTheme.typography.labelLarge, color = QuireTheme.colors.textSecondary)
                val days = listOf(DayOfWeek.MONDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
                QuireSegmentedControl(listOf("Monday", "Saturday", "Sunday"), days.indexOf(s.weekStart).coerceAtLeast(0), { i -> viewModel.update { it.copy(weekStart = days[i]) } })
                Spacer(Modifier.weight(1f))
                val context = LocalContext.current
                // Already allowed (e.g. reinstall with permission kept): skip the permission step.
                val notificationsOn = Build.VERSION.SDK_INT < 33 ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                QuireButton("Continue", { step = if (notificationsOn) 2 else 1 }, Modifier.fillMaxWidth())
            }
            1 -> {
                Text("Never miss a reminder", style = QuireTheme.typography.headlineLarge, color = QuireTheme.colors.textPrimary)
                Text("Quire needs permission to show notifications. Alarms ring full-screen at the exact time, even on silent.", style = QuireTheme.typography.bodyLarge, color = QuireTheme.colors.textSecondary)
                SettingRow("Notifications", icon = QuireIcons.Bell, subtitle = "Task and event reminders, daily brief")
                SettingRow("Exact alarms", icon = QuireIcons.Alarm, subtitle = "Granted automatically for calendar and alarm apps")
                Spacer(Modifier.weight(1f))
                QuireButton("Allow notifications", {
                    if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS) else step = 2
                }, Modifier.fillMaxWidth())
                QuireButton("Not now", { step = 2 }, Modifier.fillMaxWidth(), variant = ButtonVariant.Ghost)
            }
            else -> {
                val issues = checker.checker.run().filter { !it.ok }
                Text("You're all set", style = QuireTheme.typography.headlineLarge, color = QuireTheme.colors.textPrimary)
                Text(
                    when (issues.size) {
                        0 -> "Reminders and alarms will arrive on time."
                        1 -> "1 phone setting may delay reminders — see Settings › Reliability check."
                        else -> "${issues.size} phone settings may delay reminders — see Settings › Reliability check."
                    },
                    style = QuireTheme.typography.bodyLarge, color = QuireTheme.colors.textSecondary,
                )
                Spacer(Modifier.weight(1f))
                QuireButton("Open Quire", viewModel::finish, Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.width(1.dp))
    }
}

/** Gives composables access to the injected checker without a feature → feature dependency. */
@HiltViewModel
class ReliabilityCheckerHolder @Inject constructor(val checker: ReliabilityChecker) : ViewModel()
