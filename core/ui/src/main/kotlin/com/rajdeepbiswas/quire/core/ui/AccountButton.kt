package com.rajdeepbiswas.quire.core.ui

import androidx.compose.runtime.Composable
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.SettingsKey

/**
 * The one way into Account & Settings, at the same spot (last top-bar action) on every tab's main
 * screen. Settings opens full-screen over the current tab; Back returns to that tab.
 */
@Composable
fun AccountButton() {
    val navigator = LocalNavigator.current
    QuireIconButton(QuireIcons.Account, "Account and settings", { navigator.navigate(SettingsKey) })
}
