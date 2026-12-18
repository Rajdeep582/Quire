package com.rajdeepbiswas.quire.feature.diary

import com.rajdeepbiswas.quire.core.ui.AccountButton
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.data.repository.DiaryLockState
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.JournalDateHeader
import com.rajdeepbiswas.quire.core.designsystem.component.PageSurface
import com.rajdeepbiswas.quire.core.designsystem.component.QuireBottomSheet
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSwitch
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.DiaryFont
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.DiaryEntry
import com.rajdeepbiswas.quire.core.navigation.DiaryEntryKey
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal fun fontOf(name: String) = DiaryFont.entries.firstOrNull { it.name == name } ?: DiaryFont.ModernSerif

@Composable
fun DiaryRoute(viewModel: DiaryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Diary security off (owner decision 2026-12-09) — screenshot block, setup, lock and recovery
    // screens are kept below, commented out, for when security comes back.
    // SecureWindow()
    Box(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
        DiaryHome(state, viewModel)
        /* when {
            // Recovery key screen hidden (owner decision 2026-12-09); account recovery replaces it.
            // state.recoveryKey != null -> RecoveryKeyScreen(state.recoveryKey!!, viewModel::recoveryAcknowledged)
            state.lock == null -> Unit
            state.lock == DiaryLockState.Unlocked && state.mustReset -> ResetPassphraseScreen(state, viewModel)
            state.lock == DiaryLockState.Unlocked && state.offerFingerprint -> FingerprintOffer(state, viewModel)
            state.lock == DiaryLockState.NotSetUp -> SetupFlow(state, viewModel)
            state.lock == DiaryLockState.Locked -> LockScreen(state, viewModel)
            else -> DiaryHome(state, viewModel)
        } */
    }
}

@Composable
private fun SetupFlow(state: DiaryUiState, vm: DiaryViewModel) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(QuireTheme.spacing.screen), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(24.dp))
        QuireIconImage(QuireIcons.Lock, null, tint = QuireTheme.colors.accent, size = 32.dp)
        if (step == 0) {
            Text("A diary only you can read", style = QuireTheme.typography.headlineLarge, color = QuireTheme.colors.textPrimary)
            Text(
                "Entries are locked with a passphrase you choose and backed up as scrambled text.\n\nForgot it later? Unlock with your fingerprint, or confirm your Quire account password and pick a new one — your entries stay.",
                style = QuireTheme.typography.bodyLarge, color = QuireTheme.colors.textSecondary,
            )
            QuireButton("Choose a passphrase", { step = 1 }, Modifier.fillMaxWidth())
        } else {
            Text("Choose a passphrase", style = QuireTheme.typography.headlineLarge, color = QuireTheme.colors.textPrimary)
            Text("Anything you'll remember — a word or a short sentence, 6 to 25 characters.", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textSecondary)
            QuireTextField(pass, { pass = it.take(PASS_RANGE.last); vm.clearError() }, Modifier.fillMaxWidth(), label = "Passphrase", password = true, supportingText = "${pass.length} / ${PASS_RANGE.last}")
            QuireTextField(confirm, { confirm = it.take(PASS_RANGE.last); vm.clearError() }, Modifier.fillMaxWidth(), label = "Confirm passphrase", password = true, errorText = state.error, onImeAction = { vm.setUp(pass, confirm) })
            QuireButton("Create diary", { vm.setUp(pass, confirm) }, Modifier.fillMaxWidth(), enabled = pass.length >= PASS_RANGE.first && confirm.isNotEmpty(), loading = state.busy)
            QuireButton("Back", { step = 0 }, Modifier.fillMaxWidth(), variant = ButtonVariant.Ghost)
        }
    }
}

@Suppress("unused") // Hidden since 2026-12-09 (account recovery); kept so it can come back.
@Composable
private fun RecoveryKeyScreen(key: String, onDone: () -> Unit) {
    var saved by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(QuireTheme.spacing.screen), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("Your recovery key", style = QuireTheme.typography.headlineLarge, color = QuireTheme.colors.textPrimary)
        Text("Write it down or store it in a password manager. It's shown only once and is the only way back in if you forget your passphrase.", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textSecondary)
        PageSurface(Modifier.fillMaxWidth()) {
            Text(key, style = QuireTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace), color = QuireTheme.colors.paperText, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        QuireButton("Copy", { clipboard.setText(AnnotatedString(key)) }, Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { saved = !saved }) {
            Checkbox(saved, { saved = it })
            Text("I saved my recovery key", style = QuireTheme.typography.bodyLarge, color = QuireTheme.colors.textPrimary)
        }
        QuireButton("Continue", onDone, Modifier.fillMaxWidth(), enabled = saved)
    }
}

@Composable
private fun LockScreen(state: DiaryUiState, vm: DiaryViewModel) {
    val activity = LocalActivity.current as? FragmentActivity
    val scope = rememberCoroutineScope()
    var pass by remember { mutableStateOf("") }
    var useRecovery by remember { mutableStateOf(false) }
    var forgot by remember { mutableStateOf(false) }
    var account by remember { mutableStateOf("") }
    var bioError by remember { mutableStateOf<String?>(null) }
    fun bio() = scope.launch {
        val cipher = vm.unlockCipher() ?: return@launch
        activity?.authenticate(cipher, "Unlock diary", "Confirm it's you", vm::completeDeviceUnlock) { bioError = it }
    }
    LaunchedEffect(state.deviceUnlockEnabled) { if (state.deviceUnlockEnabled) bio() }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(QuireTheme.spacing.screen),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(64.dp))
        QuireIconImage(QuireIcons.Lock, null, tint = QuireTheme.colors.textSecondary, size = 40.dp)
        Text("Your diary is locked", style = QuireTheme.typography.headlineMedium, color = QuireTheme.colors.textPrimary)
        if (state.deviceUnlockEnabled) QuireButton("Unlock with fingerprint or PIN", { bio() }, Modifier.fillMaxWidth(), leadingIcon = QuireIcons.Fingerprint)
        bioError?.let { Text(it, style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.overdue) }
        if (forgot) {
            // Account recovery (owner decision 2026-12-09): confirm the Quire account password, then pick a new passphrase.
            Text("Forgot your passphrase?", style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary)
            Text("Confirm your Quire account password. Your entries stay; you'll choose a new passphrase next.", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textSecondary, textAlign = TextAlign.Center)
            QuireTextField(account, { account = it; vm.clearError() }, Modifier.fillMaxWidth(), label = "Account password", password = true, errorText = state.error, onImeAction = { vm.recoverWithAccount(account) })
            QuireButton("Continue", { vm.recoverWithAccount(account) }, Modifier.fillMaxWidth(), enabled = account.isNotBlank(), loading = state.busy)
            QuireButton("Back to passphrase", { forgot = false; account = ""; vm.clearError() }, variant = ButtonVariant.Ghost)
        } else {
            QuireTextField(
                pass, { pass = it; vm.clearError() }, Modifier.fillMaxWidth(), label = if (useRecovery) "Recovery key" else "Passphrase",
                password = !useRecovery, errorText = state.error,
                onImeAction = { if (useRecovery) vm.unlockWithRecovery(pass) else vm.unlock(pass) },
            )
            QuireButton("Unlock", { if (useRecovery) vm.unlockWithRecovery(pass) else vm.unlock(pass) }, Modifier.fillMaxWidth(), enabled = pass.isNotBlank(), loading = state.busy)
            QuireButton("Forgot passphrase?", { forgot = true; pass = ""; vm.clearError() }, variant = ButtonVariant.Ghost)
            // Recovery-key unlock hidden (2026-12-09); older diaries' keys still work in code via vm.unlockWithRecovery.
            // QuireButton(if (useRecovery) "Use passphrase" else "Forgot passphrase? Use recovery key", { useRecovery = !useRecovery; pass = ""; vm.clearError() }, variant = ButtonVariant.Ghost)
        }
    }
}

/** After account recovery: pick a new passphrase before reading. */
@Composable
private fun ResetPassphraseScreen(state: DiaryUiState, vm: DiaryViewModel) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(QuireTheme.spacing.screen), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(24.dp))
        QuireIconImage(QuireIcons.Lock, null, tint = QuireTheme.colors.accent, size = 32.dp)
        Text("Choose a new passphrase", style = QuireTheme.typography.headlineLarge, color = QuireTheme.colors.textPrimary)
        Text("Your diary is back. Pick something you'll remember — 6 to 25 characters.", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textSecondary)
        QuireTextField(pass, { pass = it.take(PASS_RANGE.last); vm.clearError() }, Modifier.fillMaxWidth(), label = "New passphrase", password = true, supportingText = "${pass.length} / ${PASS_RANGE.last}")
        QuireTextField(confirm, { confirm = it.take(PASS_RANGE.last); vm.clearError() }, Modifier.fillMaxWidth(), label = "Confirm", password = true, errorText = state.error, onImeAction = { vm.resetPassphrase(pass, confirm) })
        QuireButton("Save passphrase", { vm.resetPassphrase(pass, confirm) }, Modifier.fillMaxWidth(), enabled = pass.length >= PASS_RANGE.first && confirm.isNotEmpty(), loading = state.busy)
    }
}

/** Right after setup: the easy way back in next time. */
@Composable
private fun FingerprintOffer(state: DiaryUiState, vm: DiaryViewModel) {
    val activity = LocalActivity.current as? FragmentActivity
    var err by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(QuireTheme.spacing.screen),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(64.dp))
        QuireIconImage(QuireIcons.Fingerprint, null, tint = QuireTheme.colors.accent, size = 48.dp)
        Text("Unlock with your fingerprint?", style = QuireTheme.typography.headlineMedium, color = QuireTheme.colors.textPrimary, textAlign = TextAlign.Center)
        Text("Open your diary with a touch on this phone. Your passphrase still works too.", style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textSecondary, textAlign = TextAlign.Center)
        err?.let { Text(it, style = QuireTheme.typography.bodySmall, color = QuireTheme.colors.overdue) }
        QuireButton("Turn on", {
            val cipher = vm.enableCipher()
            if (cipher == null) err = "Couldn't create a secure key on this device"
            else activity?.authenticate(cipher, "Enable quick unlock", "Confirm it's you", { c -> vm.completeEnable(c); vm.fingerprintOfferDone() }) { err = it }
        }, Modifier.fillMaxWidth(), leadingIcon = QuireIcons.Fingerprint, loading = state.busy)
        QuireButton("Not now", vm::fingerprintOfferDone, Modifier.fillMaxWidth(), variant = ButtonVariant.Ghost)
    }
}

@Composable
private fun DiaryHome(state: DiaryUiState, vm: DiaryViewModel) {
    val navigator = LocalNavigator.current
    var security by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        QuireTopBar(
            stringResource(R.string.diary_title), large = true,
            actions = { AccountButton() },
            // Security off: no security sheet or lock button for now.
            // actions = {
            //     QuireIconButton(QuireIcons.Settings, "Diary security", { security = true })
            //     QuireIconButton(QuireIcons.Lock, "Lock diary", vm::lock)
            // },
        )
        if (state.months.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = QuireTheme.spacing.screen, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuireChip("All", state.month == null, { vm.setMonth(null) })
                state.months.forEach { m -> QuireChip(m.format(DateTimeFormatter.ofPattern("MMM yyyy")), state.month == m, { vm.setMonth(m) }) }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = QuireTheme.spacing.screen, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!state.hasToday) {
                item {
                    PageSurface(Modifier.fillMaxWidth().clickable { navigator.navigate(DiaryEntryKey(epochDay = state.today.toEpochDay())) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Write today", style = QuireTheme.typography.headlineMedium, color = QuireTheme.colors.paperText)
                            Text("How was your day?", style = QuireTheme.typography.reading, color = QuireTheme.colors.paperTextSecondary)
                        }
                    }
                }
            } else {
                item { QuireButton("New entry", { navigator.navigate(DiaryEntryKey(epochDay = state.today.toEpochDay())) }, Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary, leadingIcon = QuireIcons.Add) }
            }
            if (state.entries.isEmpty()) {
                item { Text(stringResource(R.string.diary_empty_body), style = QuireTheme.typography.bodyMedium, color = QuireTheme.colors.textTertiary, modifier = Modifier.padding(8.dp)) }
            }
            items(state.visible, key = { it.id }) { e -> EntryCard(e, state.zone) { navigator.navigate(DiaryEntryKey(id = e.id, edit = false)) } }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }
    if (security) SecuritySheet(state, vm) { security = false }
}

@Composable
private fun EntryCard(e: DiaryEntry, zone: java.time.ZoneId, onClick: () -> Unit) {
    val font = fontOf(e.font)
    PageSurface(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            JournalDateHeader(e.date, e.createdAt.atZone(zone).toLocalTime().format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)), mood = e.mood)
            if (e.title.isNotBlank()) Text(e.title, style = QuireTheme.typography.titleMedium.copy(fontFamily = font.family), color = QuireTheme.colors.paperText)
            Text(e.body, style = QuireTheme.typography.reading.copy(fontFamily = font.family), color = QuireTheme.colors.paperText, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${e.words} words", style = QuireTheme.typography.labelSmall, color = QuireTheme.colors.paperTextSecondary)
                if (e.conflictOf != null) Text("Conflicted copy", style = QuireTheme.typography.labelSmall, color = QuireTheme.colors.warning)
            }
        }
    }
}

@Composable
private fun SecuritySheet(state: DiaryUiState, vm: DiaryViewModel, onDismiss: () -> Unit) {
    val activity = LocalActivity.current as? FragmentActivity
    var changing by remember { mutableStateOf(false) }
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    QuireBottomSheet(onDismiss) {
        Text("Diary security", style = QuireTheme.typography.titleMedium, color = QuireTheme.colors.textPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        if (state.deviceUnlockAvailable) {
            SettingRow(
                "Unlock with fingerprint or PIN", icon = QuireIcons.Fingerprint,
                subtitle = "Uses this phone's secure hardware",
                trailing = {
                    QuireSwitch(state.deviceUnlockEnabled, { on ->
                        if (on) {
                            val cipher = vm.enableCipher()
                            if (cipher == null) err = "Couldn't create a secure key on this device" else activity?.authenticate(cipher, "Enable quick unlock", "Confirm it's you", vm::completeEnable) { err = it }
                        } else {
                            vm.disableDeviceUnlock()
                        }
                    })
                },
            )
        } else {
            SettingRow("Fingerprint / PIN unlock", icon = QuireIcons.Fingerprint, subtitle = "Set a screen lock on this phone to enable")
        }
        SectionHeader("Auto-lock")
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Immediately", 60 to "1 min", 300 to "5 min", 900 to "15 min").forEach { (s, l) -> QuireChip(l, state.prefs.diaryLockSeconds == s, { vm.setLockSeconds(s) }) }
        }
        if (changing) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuireTextField(pass, { pass = it.take(PASS_RANGE.last) }, Modifier.fillMaxWidth(), label = "New passphrase (6–25 characters)", password = true)
                QuireTextField(confirm, { confirm = it.take(PASS_RANGE.last) }, Modifier.fillMaxWidth(), label = "Confirm", password = true, errorText = state.error)
                QuireButton("Change passphrase", { vm.changePassphrase(pass, confirm) { changing = false; pass = ""; confirm = "" } }, Modifier.fillMaxWidth(), loading = state.busy)
            }
        } else {
            SettingRow("Change passphrase", icon = QuireIcons.Edit, onClick = { changing = true })
        }
        SettingRow("Forgot passphrase?", subtitle = "Your Quire account password can reset it — entries stay", icon = QuireIcons.Lock)
        // Recovery key hidden since 2026-12-09 (account recovery replaces it):
        // SettingRow("New recovery key", subtitle = "The old key stops working", icon = QuireIcons.Sync, onClick = { vm.regenerateRecovery(); onDismiss() })
        err?.let { Text(it, color = QuireTheme.colors.overdue, style = QuireTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 20.dp)) }
        Spacer(Modifier.height(32.dp))
    }
}

