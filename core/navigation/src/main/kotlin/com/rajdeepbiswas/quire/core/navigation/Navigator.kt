package com.rajdeepbiswas.quire.core.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey

/** Navigation actions available to feature screens. Implemented by the app shell. */
interface Navigator {
    fun navigate(key: NavKey)
    fun switchTo(destination: TopLevel, key: NavKey = destination.root)
    fun back()
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No Navigator provided") }

/** Each feature contributes its entries through a Hilt @IntoSet binding (ADR-0008). */
fun interface EntryProviderInstaller {
    fun install(scope: EntryProviderScope<NavKey>)
}
