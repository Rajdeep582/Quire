package com.rajdeepbiswas.quire.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireChip
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDialog
import com.rajdeepbiswas.quire.core.designsystem.component.QuireDivider
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSegmentedControl
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.AccentPreference
import com.rajdeepbiswas.quire.core.model.SyncState
import com.rajdeepbiswas.quire.core.model.ThemePreference
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.ui.relativeAgo

@Composable
fun SettingsRoute(viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    SettingsScreen(
        state = state,
        onBack = navigator::back,
        onTheme = viewModel::setTheme,
        onAccent = viewModel::setAccent,
        onSyncNow = viewModel::syncNow,
        onSignOut = { viewModel.signOut(force = false) },
    )
    state.pendingSignOut?.let { count ->
        QuireDialog(
            title = stringResource(R.string.settings_sign_out_pending_title),
            body = stringResource(R.string.settings_sign_out_pending_body, count),
            confirmLabel = stringResource(R.string.settings_sign_out_anyway),
            onConfirm = { viewModel.signOut(force = true) },
            onDismiss = viewModel::dismissSignOut,
            dismissLabel = stringResource(R.string.settings_cancel),
            destructive = true,
        )
    }
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onTheme: (ThemePreference) -> Unit,
    onAccent: (AccentPreference) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    val c = QuireTheme.colors
    Column(Modifier.fillMaxSize().background(c.background).verticalScroll(rememberScrollState())) {
        QuireTopBar(
            title = stringResource(R.string.settings_title),
            navigation = { QuireIconButton(QuireIcons.Back, stringResource(R.string.settings_back), onBack) },
        )

        SectionHeader(stringResource(R.string.settings_appearance))
        val themes = listOf(ThemePreference.Light, ThemePreference.Dark, ThemePreference.System)
        QuireSegmentedControl(
            options = listOf(
                stringResource(R.string.settings_theme_light),
                stringResource(R.string.settings_theme_dark),
                stringResource(R.string.settings_theme_system),
            ),
            selectedIndex = themes.indexOf(state.preferences.theme),
            onSelect = { onTheme(themes[it]) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 8.dp),
        )
        Row(
            Modifier.padding(horizontal = QuireTheme.spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AccentPreference.entries.forEach { a ->
                QuireChip(a.name, selected = state.preferences.accent == a, onClick = { onAccent(a) })
            }
        }

        QuireDivider(Modifier.padding(top = 16.dp))
        SectionHeader(stringResource(R.string.settings_sync))
        val s = state.sync
        SettingRow(
            title = when (s.state) {
                SyncState.Syncing -> stringResource(R.string.settings_sync_running)
                SyncState.Offline -> stringResource(R.string.settings_sync_offline)
                SyncState.Error -> stringResource(R.string.settings_sync_error)
                SyncState.Idle -> s.lastSuccessAtMillis?.let { stringResource(R.string.settings_sync_last, relativeAgo(it, state.nowMillis)) }
                    ?: stringResource(R.string.settings_sync_never)
            },
            subtitle = if (s.pendingChanges > 0) stringResource(R.string.settings_sync_pending, s.pendingChanges) else null,
            icon = when (s.state) {
                SyncState.Offline -> QuireIcons.CloudOff
                SyncState.Error -> QuireIcons.Warning
                else -> QuireIcons.Cloud
            },
        ) {
            QuireButton(stringResource(R.string.settings_sync_now), onSyncNow, variant = ButtonVariant.Secondary, loading = s.state == SyncState.Syncing)
        }

        QuireDivider(Modifier.padding(top = 8.dp))
        SectionHeader(stringResource(R.string.settings_account))
        state.email?.let { SettingRow(title = stringResource(R.string.settings_signed_in_as, it), icon = QuireIcons.Account) }
        SettingRow(
            title = stringResource(R.string.settings_sign_out),
            icon = QuireIcons.SignOut,
            onClick = if (state.signingOut) null else onSignOut,
        )

        QuireDivider(Modifier.padding(top = 8.dp))
        SectionHeader(stringResource(R.string.settings_about))
        val context = LocalContext.current
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "—"
        SettingRow(title = stringResource(R.string.settings_version, version), icon = QuireIcons.Info)
    }
}
