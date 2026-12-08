package com.rajdeepbiswas.quire

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.AuthState
import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.ui.toAccent
import com.rajdeepbiswas.quire.core.ui.toThemeMode
import com.rajdeepbiswas.quire.feature.auth.SignInRoute
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    @Inject lateinit var entryInstallers: Set<@JvmSuppressWildcards EntryProviderInstaller>

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val auth by viewModel.auth.collectAsStateWithLifecycle()
            val p = prefs ?: return@setContent
            QuireTheme(mode = p.theme.toThemeMode(), accent = p.accent.toAccent()) {
                Box(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
                    when (auth) {
                        AuthState.Initializing -> Unit
                        AuthState.SignedOut -> SignInRoute()
                        is AuthState.SignedIn -> AppShell(entryInstallers)
                    }
                }
            }
        }
    }
}
