package com.rajdeepbiswas.quire

import androidx.navigation3.runtime.NavEntryDecorator
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.AnimatedVisibility
import com.rajdeepbiswas.quire.core.navigation.LocalTabActive
import androidx.activity.compose.BackHandler

import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.ui.unit.dp

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut

import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import com.rajdeepbiswas.quire.core.navigation.CaptureKind
import com.rajdeepbiswas.quire.core.navigation.parseTarget
import com.rajdeepbiswas.quire.core.navigation.CreateKey
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Signed-in shell (navigation model, owner request 2026-12-09):
 * - Five tabs, one back stack each; swipe or tap to move between them (tabs slide, bar indicator pops).
 * - The bar shows only on a tab's main screen. Anything opened from it (detail, editor, Search,
 *   Settings…) is full-screen and fades through; Back returns to that tab's main screen.
 * - Leaving a tab resets it, so coming back always lands on its main screen (never a stale Settings).
 * - Account & Settings sits in the same top-bar spot on every tab (core:ui AccountButton).
 * - Back on another tab's main screen goes Home; Back on Home leaves the app.
 */
@Composable
fun AppShell(installers: Set<EntryProviderInstaller>, launch: MutableStateFlow<Launch?>, todayEpochDay: () -> Long) {
    val stacks: Map<TopLevel, NavBackStack<NavKey>> = mapOf(
        TopLevel.Home to rememberNavBackStack(HomeKey),
        TopLevel.Tasks to rememberNavBackStack(TasksKey()),
        TopLevel.Calendar to rememberNavBackStack(CalendarKey()),
        TopLevel.Notes to rememberNavBackStack(NotesKey),
        TopLevel.Diary to rememberNavBackStack(DiaryKey),
    )
    var current by rememberSaveable { mutableStateOf(TopLevel.Home) }
    val activity = LocalActivity.current

    val navigator = remember(stacks) {
        object : Navigator {
            override fun capture(text: String, kind: CaptureKind) {
                val type = when (kind) {
                    CaptureKind.Event -> "event"
                    CaptureKind.Note -> "note"
                    else -> "task"
                }
                // Home's quick add schedules for today by default; elsewhere the user picks.
                navigate(CreateKey(type = type, epochDay = if (current == TopLevel.Home && text.isBlank()) todayEpochDay() else null, text = text))
            }

            override fun navigate(key: NavKey) {
                val s = stacks.getValue(current)
                if (s.lastOrNull() != key) s.add(key) // a double tap must not stack the same screen twice
            }

            override fun switchTo(destination: TopLevel, key: NavKey) {
                val target = stacks.getValue(destination)
                when {
                    key == destination.root -> Unit
                    // Same main screen with a different view (Calendar on a day, Tasks filtered): it *is* the
                    // tab's main screen, so it replaces the root — the bar stays and Back goes home.
                    key::class == destination.root::class -> {
                        while (target.size > 1) target.removeAt(target.lastIndex)
                        target[0] = key
                    }
                    target.lastOrNull() != key -> target.add(key)
                }
                current = destination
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

    val pending by launch.collectAsState()
    LaunchedEffect(pending) {
        when (val l = pending) {
            is Launch.Open -> parseTarget(l.target)?.let { (top, key) -> navigator.switchTo(top, key) }
            is Launch.Capture -> navigator.capture(l.text, CaptureKind.entries.firstOrNull { it.name.equals(l.kind, true) } ?: CaptureKind.Auto)
            null -> Unit
        }
        launch.value = null
    }

    val pager = rememberPagerState(initialPage = current.ordinal) { TopLevel.entries.size }
    /** A tab you leave comes back to its main screen next time (Settings, Search, a detail… never linger). */
    fun resetOtherTabs() = stacks.forEach { (tab, s) ->
        if (tab == current) return@forEach
        while (s.size > 1) s.removeAt(s.lastIndex)
        if (s.firstOrNull() != tab.root) s[0] = tab.root
    }
    val tabStates = rememberSaveableStateHolder()
    var programmatic by remember { mutableStateOf(false) }
    // Tab chosen (bar tap, link, shortcut) → slide there quickly. Far jumps skip the pages in between.
    LaunchedEffect(current) {
        val target = current.ordinal
        if (pager.isScrollInProgress && pager.targetPage == target) return@LaunchedEffect
        if (pager.currentPage == target && pager.currentPageOffsetFraction == 0f) return@LaunchedEffect
        programmatic = true
        try {
            val from = pager.currentPage
            if (kotlin.math.abs(target - from) > 1) pager.scrollToPage(if (target > from) target - 1 else target + 1)
            pager.animateScrollToPage(target, animationSpec = tween(Motion.TAB_MS, easing = Motion.Emphasized))
        } finally {
            programmatic = false
        }
        resetOtherTabs()
    }
    // Swiped to a tab → that tab becomes current once the slide settles (the bar indicator pops there, it doesn't travel).
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { page ->
            if (!programmatic) {
                current = TopLevel.entries[page]
                resetOtherTabs()
            }
        }
    }

    CompositionLocalProvider(LocalNavigator provides navigator) {
        // The bar shows on each tab's main screen only; details, editors and Settings are full-screen
        // (nothing to switch away from mid-task, and Back always leads home within the tab).
        val showBar = stacks.getValue(current).size == 1
        val barSpace = NAV_BAR_HEIGHT + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
                // Tabs slide sideways (swipe or tap); inside a tab, screens fade through.
                HorizontalPager(
                    state = pager,
                    // Neighbours stay built so a swipe never waits on a first composition (no first-frame jank).
                    beyondViewportPageCount = 1,
                    // Only swipe between tabs from a tab's main screen, never from a detail/editor.
                    userScrollEnabled = showBar,
                    key = { it },
                    modifier = Modifier.fillMaxSize(),
                ) { page ->
                    val tab = TopLevel.entries[page]
                    // Off-screen neighbours (pre-built for swiping) must not apply window flags. They can't catch
                    // Back either: other tabs are kept at their root, where NavDisplay's back handler is off.
                    // Don't provide a page-level LocalNavigationEventDispatcherOwner here: sheets and dialogs
                    // open their own window and inherit locals, so their Back would go to the wrong dispatcher.
                    val active = tab == current
                    // Each screen gets fixed bottom space for its whole life: roots leave room for the bar,
                    // others for the gesture bar. Nothing re-lays out while a transition runs.
                    val stack = stacks.getValue(tab)
                    val provider = remember(installers) { entryProvider<NavKey> { installers.forEach { it.install(this) } } }
                    val insets = remember(stack, barSpace, provider) {
                        NavEntryDecorator<NavKey>(onPop = {}) { entry ->
                            // Root test by content key as the provider builds it (not key.toString(), which
                            // never matched and left tab roots without their bar inset: + sat under the bar).
                            val root = stack.firstOrNull()?.let { provider(it).contentKey == entry.contentKey } == true
                            Box(
                                if (root) Modifier.fillMaxSize().padding(bottom = barSpace).consumeWindowInsets(PaddingValues(bottom = barSpace))
                                else Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars),
                            ) { entry.Content() }
                        }
                    }
                    tabStates.SaveableStateProvider(tab.name) {
                        CompositionLocalProvider(LocalTabActive provides active) {
                            NavDisplay(
                                backStack = stacks.getValue(tab),
                                onBack = navigator::back,
                                entryDecorators = listOf(
                                    rememberSaveableStateHolderNavEntryDecorator(),
                                    rememberViewModelStoreNavEntryDecorator(),
                                    insets,
                                ),
                                entryProvider = provider,
                                transitionSpec = { Motion.forward },
                                popTransitionSpec = { Motion.backward },
                                predictivePopTransitionSpec = { Motion.predictiveBack },
                            )
                        }
                    }
                }
            }
            // Back on another tab's main screen returns to Home.
            BackHandler(enabled = current != TopLevel.Home && showBar) { current = TopLevel.Home }
            AnimatedVisibility(
                visible = showBar,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(Motion.IN_MS, Motion.OUT_MS, Motion.Emphasized)) { it } + fadeIn(tween(Motion.IN_MS, Motion.OUT_MS)),
                exit = slideOutVertically(tween(Motion.IN_MS, easing = Motion.Emphasized)) { it } + fadeOut(tween(Motion.OUT_MS)),
            ) {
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
                            val st = stacks.getValue(selected)
                            while (st.size > 1) st.removeAt(st.lastIndex)
                        } else {
                            current = selected
                        }
                    },
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                )
            }
        }
    }
}

/** QuireNavBar: 68 dp row + 1 dp divider (above the gesture-bar inset). */
private val NAV_BAR_HEIGHT = 69.dp
