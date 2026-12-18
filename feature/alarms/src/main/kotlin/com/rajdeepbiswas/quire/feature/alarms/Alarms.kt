package com.rajdeepbiswas.quire.feature.alarms

import androidx.core.net.toUri
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.FlowRow
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.data.repository.AlarmRepository
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.QuickCaptureButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDivider
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSegmentedControl
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSwitch
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireClockPicker
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.domain.OccurrenceResolver
import com.rajdeepbiswas.quire.core.model.Alarm
import com.rajdeepbiswas.quire.core.navigation.AlarmEditorKey
import com.rajdeepbiswas.quire.core.navigation.AlarmsKey
import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.ui.Format
import dagger.Module
import dagger.Provides
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import javax.inject.Inject

@Module
@InstallIn(SingletonComponent::class)
object AlarmsEntries {
    @Provides
    @IntoSet
    fun entries(): EntryProviderInstaller = EntryProviderInstaller { scope ->
        with(scope) {
            entry<AlarmsKey> { AlarmsRoute() }
            entry<AlarmEditorKey> { key -> AlarmEditorRoute(hiltViewModel<AlarmEditorViewModel, AlarmEditorViewModel.Factory>(key = "alarm-${key.id}") { it.create(key.id) }) }
        }
    }
}

data class AlarmsUiState(val loading: Boolean = true, val alarms: List<Alarm> = emptyList(), val now: ZonedDateTime = Instant.EPOCH.atZone(ZoneId.of("UTC"))) {
    val next: Pair<Alarm, ZonedDateTime>? get() = alarms.mapNotNull { a -> OccurrenceResolver.nextAlarm(a, now)?.let { a to it } }.minByOrNull { it.second }
}

@HiltViewModel
class AlarmsViewModel @Inject constructor(private val repo: AlarmRepository, private val clock: Clock) : ViewModel() {
    private val tick = flow { while (true) { emit(Instant.ofEpochMilli(clock.nowMillis()).atZone(clock.zone())); delay(30_000) } }
    val state: StateFlow<AlarmsUiState> = combine(repo.observeAll(), tick) { a, now -> AlarmsUiState(false, a, now) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlarmsUiState())
    fun setEnabled(a: Alarm, on: Boolean) = viewModelScope.launch { repo.setEnabled(a.id, on) }
    fun skipNext(a: Alarm) = viewModelScope.launch {
        val activeSkip = a.skipNextDate?.takeUnless { it.isBefore(state.value.now.toLocalDate()) }
        val next = OccurrenceResolver.nextAlarm(a, state.value.now)?.toLocalDate()
        repo.skipNext(a.id, if (activeSkip != null) null else next)
    }
    fun delete(a: Alarm) = viewModelScope.launch { repo.delete(a.id) }
    fun restore(id: String) = viewModelScope.launch { repo.restore(id) }
}

private fun until(now: ZonedDateTime, at: ZonedDateTime): String {
    val d = Duration.between(now, at)
    val h = d.toHours()
    val m = d.toMinutes() % 60 // toMinutesPart() is API 31+
    return if (h >= 24) "${h / 24} d ${h % 24} h" else if (h > 0) "$h h $m min" else "$m min"
}

@Composable
fun AlarmsRoute(viewModel: AlarmsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    Box(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
        Column(Modifier.fillMaxSize()) {
            QuireTopBar(
                "Alarms", large = true,
                subtitle = state.next?.let { (_, at) -> "Next alarm in ${until(state.now, at)}" } ?: if (!state.loading && state.alarms.isNotEmpty()) "All alarms off" else null,
                navigation = { QuireIconButton(QuireIcons.Back, "Back", navigator::back) },
            )
            if (!state.loading && state.alarms.isEmpty()) {
                EmptyState(QuireIcons.Alarm, "No alarms", "Alarms ring full-screen, even on silent.", actionLabel = "Add alarm", onAction = { navigator.navigate(AlarmEditorKey()) })
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(state.alarms, key = { it.id }) { a ->
                    Row(
                        Modifier.fillMaxWidth().clickable { navigator.navigate(AlarmEditorKey(a.id)) }.padding(horizontal = QuireTheme.spacing.screen, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                Format.time(a.time), style = QuireTheme.typography.display.copy(fontSize = 40.sp),
                                color = if (a.enabled) QuireTheme.colors.textPrimary else QuireTheme.colors.textTertiary,
                            )
                            val activeSkip = a.skipNextDate?.takeUnless { it.isBefore(state.now.toLocalDate()) }
                            Text(
                                listOf(a.label.ifBlank { null }, AlarmRepository.describeDays(a.days), activeSkip?.let { "skipping ${Format.day(it, state.now.toLocalDate())}" }).filterNotNull().joinToString(" · "),
                                style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textSecondary,
                            )
                            if (a.enabled && a.days.isNotEmpty()) {
                                Text(
                                    if (activeSkip != null) "Undo skip" else "Skip next", style = QuireTheme.typography.labelMedium, color = QuireTheme.colors.accent,
                                    modifier = Modifier.clickable { viewModel.skipNext(a) }.padding(vertical = 4.dp),
                                )
                            }
                        }
                        QuireSwitch(a.enabled, { viewModel.setEnabled(a, it) })
                    }
                    QuireDivider()
                }
                item { Spacer(Modifier.height(96.dp)) }
            }
        }
        QuickCaptureButton({ navigator.navigate(AlarmEditorKey()) }, Modifier.align(Alignment.BottomEnd).padding(20.dp), description = "New alarm")
    }
}

data class AlarmEditorUiState(val loading: Boolean = true, val alarm: Alarm = AlarmRepository.newAlarm(), val isNew: Boolean = true, val done: Boolean = false)

@HiltViewModel(assistedFactory = AlarmEditorViewModel.Factory::class)
class AlarmEditorViewModel @AssistedInject constructor(@Assisted private val id: String?, private val repo: AlarmRepository) : ViewModel() {
    @AssistedFactory
    interface Factory { fun create(id: String?): AlarmEditorViewModel }

    private val _state = MutableStateFlow(AlarmEditorUiState())
    val state: StateFlow<AlarmEditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val a = id?.let { repo.get(it) }
            _state.value = AlarmEditorUiState(false, a ?: AlarmRepository.newAlarm(), a == null)
        }
    }

    fun update(change: (Alarm) -> Alarm) = _state.update { it.copy(alarm = change(it.alarm)) }
    fun save() = viewModelScope.launch { repo.save(_state.value.alarm.copy(enabled = true, skipNextDate = null)); _state.update { it.copy(done = true) } }
    fun delete() = viewModelScope.launch { id?.let { repo.delete(it) }; _state.update { it.copy(done = true) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditorRoute(viewModel: AlarmEditorViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    LaunchedEffect(state.done) { if (state.done) navigator.back() }
    if (state.loading) return
    val a = state.alarm
    val time = rememberTimePickerState(a.time.hour, a.time.minute, android.text.format.DateFormat.is24HourFormat(context))
    LaunchedEffect(time) { snapshotFlow { time.hour to time.minute }.collect { (h, m) -> viewModel.update { it.copy(time = LocalTime.of(h, m)) } } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri = r.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            viewModel.update { it.copy(soundUri = uri?.toString()) }
        }
    }
    val soundName = remember(a.soundUri) {
        a.soundUri?.let { runCatching { RingtoneManager.getRingtone(context, it.toUri())?.getTitle(context) }.getOrNull() } ?: "Default alarm sound"
    }
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background).imePadding()) {
        QuireTopBar(
            if (state.isNew) "New alarm" else "Edit alarm",
            navigation = { QuireIconButton(QuireIcons.Close, "Cancel", navigator::back) },
            actions = {
                if (!state.isNew) QuireIconButton(QuireIcons.Delete, "Delete alarm", viewModel::delete)
                QuireButton("Save", viewModel::save, Modifier.padding(end = 8.dp))
            },
        )
        Column(Modifier.verticalScroll(rememberScrollState())) {
            QuireClockPicker(time.hour, time.minute, { h, m -> time.hour = h; time.minute = m }, Modifier.padding(vertical = 16.dp))
            SectionHeader("Repeat")
            val locale = LocalConfiguration.current.locales[0]
            FlowRow(Modifier.padding(horizontal = QuireTheme.spacing.screen), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { d ->
                    QuireChip(
                        d.getDisplayName(TextStyle.NARROW, locale), d in a.days,
                        { viewModel.update { it.copy(days = if (d in it.days) it.days - d else it.days + d) } },
                        showCheck = false,
                    )
                }
            }
            Text(AlarmRepository.describeDays(a.days), style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(horizontal = QuireTheme.spacing.screen, vertical = 6.dp))
            QuireTextField(a.label, { l -> viewModel.update { it.copy(label = l) } }, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp), placeholder = "Label", leadingIcon = QuireIcons.Tag)
            SettingRow("Sound", icon = QuireIcons.BellRing, subtitle = soundName, onClick = {
                runCatching {
                    picker.launch(
                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, a.soundUri?.let(Uri::parse)),
                    )
                }
            })
            SettingRow("Vibrate", icon = QuireIcons.Adjust, trailing = { QuireSwitch(a.vibrate, { v -> viewModel.update { it.copy(vibrate = v) } }) })
            SectionHeader("Snooze length")
            QuireSegmentedControl(
                listOf("5 min", "10 min", "15 min"), listOf(5, 10, 15).indexOf(a.snoozeMin).coerceAtLeast(0),
                { i -> viewModel.update { it.copy(snoozeMin = listOf(5, 10, 15)[i]) } }, Modifier.padding(horizontal = QuireTheme.spacing.screen),
            )
            Spacer(Modifier.height(48.dp))
        }
    }
}
