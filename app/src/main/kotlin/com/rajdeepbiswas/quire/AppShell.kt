package com.rajdeepbiswas.quire

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.rajdeepbiswas.quire.core.designsystem.component.NavDestination
import com.rajdeepbiswas.quire.core.designsystem.component.QuireNavBar
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.navigation.CalendarKey
import com.rajdeepbiswas.quire.core.navigation.DiaryKey
import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.navigation.HomeKey
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.Navigator
import com.rajdeepbiswas.quire.core.navigation.NotesKey
import com.rajdeepbiswas.quire.core.navigation.TasksKey
import com.rajdeepbiswas.quire.core.navigation.TopLevel

/**
 * Signed-in shell: bottom bar + one Nav3 back stack per tab (state kept when switching tabs).
 * Back on a tab root returns to Home; back on Home leaves the app (predictive back via NavDisplay).
 */
@Composable
fun AppShell(installers: Set<EntryProviderInstaller>) {
    val stacks: Map<TopLevel, NavBackStack<NavKey>> = mapOf(
        TopLevel.Home to rememberNavBackStack(HomeKey),
        TopLevel.Tasks to rememberNavBackStack(TasksKey),
        TopLevel.Calendar to rememberNavBackStack(CalendarKey()),
        TopLevel.Notes to rememberNavBackStack(NotesKey),
        TopLevel.Diary to rememberNavBackStack(DiaryKey),
    )
    var current by rememberSaveable { mutableStateOf(TopLevel.Home) }
    val activity = LocalActivity.current
    val stack = stacks.getValue(current)

    val navigator = remember(stacks) {
        object : Navigator {
            override fun navigate(key: NavKey) {
                stacks.getValue(current).add(key)
            }

            override fun switchTo(destination: TopLevel, key: NavKey) {
                current = destination
                val target = stacks.getValue(destination)
                if (key != destination.root && target.lastOrNull() != key) target.add(key)
            }

            override fun back() {
                val s = stacks.getValue(current)
                when {
                    s.size > 1 -> s.removeAt(s.lastIndex)
                    current != TopLevel.Home -> current = TopLevel.Home
                    else -> activity?.finish()
                }
            }
        }
    }

    CompositionLocalProvider(LocalNavigator provides navigator) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).windowInsetsPadding(WindowInsets.statusBars)) {
                NavDisplay(
                    backStack = stack,
                    onBack = navigator::back,
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    entryProvider = entryProvider {
                        installers.forEach { it.install(this) }
                    },
                )
            }
            QuireNavBar(
                destinations = listOf(
                    NavDestination(stringResource(R.string.nav_home), QuireIcons.Home),
                    NavDestination(stringResource(R.string.nav_tasks), QuireIcons.Tasks),
                    NavDestination(stringResource(R.string.nav_calendar), QuireIcons.Calendar),
                    NavDestination(stringResource(R.string.nav_notes), QuireIcons.Notes),
                    NavDestination(stringResource(R.string.nav_diary), QuireIcons.Diary),
                ),
                selectedIndex = current.ordinal,
                onSelect = { index ->
                    val selected = TopLevel.entries[index]
                    if (selected == current) {
                        // Re-tap pops to the tab root.
                        val s = stacks.getValue(selected)
                        while (s.size > 1) s.removeAt(s.lastIndex)
                    } else {
                        current = selected
                    }
                },
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
            )
        }
    }
}
