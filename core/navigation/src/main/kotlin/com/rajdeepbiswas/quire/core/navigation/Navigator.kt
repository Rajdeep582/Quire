package com.rajdeepbiswas.quire.core.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Navigation actions available to feature screens. Implemented by the app shell. */
interface Navigator {
    fun navigate(key: NavKey)
    fun switchTo(destination: TopLevel, key: NavKey = destination.root)
    fun back()

    /** Opens the universal quick-capture sheet, optionally prefilled (docs/03-screens.md §15). */
    fun capture(text: String = "", kind: CaptureKind = CaptureKind.Auto)
}

enum class CaptureKind { Auto, Task, Event, Note }

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No Navigator provided") }

/**
 * False while a tab is only composed off-screen (the tab pager pre-builds neighbours for swiping).
 * Screens with window-level side effects (e.g. the diary's FLAG_SECURE) apply them only when true.
 */
val LocalTabActive = androidx.compose.runtime.compositionLocalOf { true }

/** Each feature contributes its entries through a Hilt @IntoSet binding (ADR-0008). */
fun interface EntryProviderInstaller {
    fun install(scope: EntryProviderScope<NavKey>)
}
