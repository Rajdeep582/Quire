package com.rajdeepbiswas.quire.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.QuireCard
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SkeletonTaskRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.SettingsKey
import com.rajdeepbiswas.quire.core.navigation.TopLevel
import java.time.format.DateTimeFormatter

@Composable
fun HomeRoute(viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    HomeScreen(
        state = state,
        onOpenSettings = { navigator.navigate(SettingsKey) },
        onOpenTasks = { navigator.switchTo(TopLevel.Tasks) },
    )
}

@Composable
fun HomeScreen(state: HomeUiState, onOpenSettings: () -> Unit, onOpenTasks: () -> Unit) {
    val c = QuireTheme.colors
    val greeting = stringResource(
        when (state.now.hour) {
            in 5..11 -> R.string.home_greeting_morning
            in 12..16 -> R.string.home_greeting_afternoon
            else -> R.string.home_greeting_evening
        },
    )
    Column(Modifier.fillMaxSize().background(c.background).verticalScroll(rememberScrollState())) {
        QuireTopBar(
            title = state.now.format(DateTimeFormatter.ofPattern("EEEE, d MMM")),
            subtitle = greeting,
            large = true,
        ) {
            QuireIconButton(QuireIcons.Account, stringResource(R.string.home_account), onOpenSettings)
        }
        when {
            state.loading -> repeat(3) { SkeletonTaskRow() }
            state.openTasks == 0 && state.doneTasks == 0 -> EmptyState(
                icon = QuireIcons.Inbox,
                title = stringResource(R.string.home_empty_title),
                body = stringResource(R.string.home_empty_body),
                actionLabel = stringResource(R.string.home_empty_action),
                onAction = onOpenTasks,
            )
            else -> Row(
                Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryCard(stringResource(R.string.home_open_tasks_label), state.openTasks, onOpenTasks, Modifier.weight(1f))
                SummaryCard(stringResource(R.string.home_done_label), state.doneTasks, onOpenTasks, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SummaryCard(label: String, value: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    QuireCard(modifier, onClick = onClick) {
        Text(label, style = QuireTheme.typography.overline, color = QuireTheme.colors.textTertiary)
        Text("$value", style = QuireTheme.typography.display, color = QuireTheme.colors.textPrimary)
        Text(stringResource(R.string.home_view_tasks), style = QuireTheme.typography.labelMedium, color = QuireTheme.colors.accent)
    }
}
