package com.rajdeepbiswas.quire

import androidx.core.content.edit
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.AuthState
import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.notifications.Intents
import com.rajdeepbiswas.quire.core.ui.toAccent
import com.rajdeepbiswas.quire.core.ui.toThemeMode
import com.rajdeepbiswas.quire.feature.auth.SetupRoute
import com.rajdeepbiswas.quire.feature.auth.SignInRoute
import com.rajdeepbiswas.quire.feature.auth.WelcomeRoute
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** FragmentActivity so the diary can use BiometricPrompt. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val viewModel: MainViewModel by viewModels()

    @Inject lateinit var entryInstallers: Set<@JvmSuppressWildcards EntryProviderInstaller>
    @Inject lateinit var clock: Clock

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        publishShortcuts()
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val auth by viewModel.auth.collectAsStateWithLifecycle()
            val awaitingCloudSetup by viewModel.awaitingCloudSetup.collectAsStateWithLifecycle()
            val p = prefs ?: return@setContent
            val uiPrefs = getSharedPreferences("quire_ui", MODE_PRIVATE)
            var welcomed by rememberSaveable { mutableStateOf(uiPrefs.getBoolean("welcomed", false)) }
            QuireTheme(mode = p.theme.toThemeMode(), accent = p.accent.toAccent()) {
                Box(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
                    when (auth) {
                        AuthState.Initializing -> Unit
                        AuthState.SignedOut -> if (!p.onboarded && !welcomed) WelcomeRoute { uiPrefs.edit { putBoolean("welcomed", true) }; welcomed = true } else SignInRoute()
                        is AuthState.SignedIn -> when {
                            !p.onboarded && awaitingCloudSetup -> Unit
                            !p.onboarded -> SetupRoute()
                            else -> AppShell(entryInstallers, viewModel.launch) { clock.today().toEpochDay() }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        intent ?: return
        when {
            intent.action == ACTION_CAPTURE -> when (intent.getStringExtra(EXTRA_KIND)) {
                "task" -> ShortcutManagerCompat.reportShortcutUsed(this, "task")
                "event" -> ShortcutManagerCompat.reportShortcutUsed(this, "event")
            }
            intent.getStringExtra(Intents.EXTRA_OPEN) == "home" -> ShortcutManagerCompat.reportShortcutUsed(this, "today")
            intent.getStringExtra(Intents.EXTRA_OPEN) == "search" -> ShortcutManagerCompat.reportShortcutUsed(this, "search")
        }
        viewModel.launch.value = when {
            intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true -> {
                val text = listOfNotNull(intent.getStringExtra(Intent.EXTRA_SUBJECT), intent.getStringExtra(Intent.EXTRA_TEXT)).joinToString(" ").trim()
                if (text.isBlank()) null else Launch.Capture(text.take(500), "auto")
            }
            intent.action == ACTION_CAPTURE -> Launch.Capture("", intent.getStringExtra(EXTRA_KIND) ?: "auto")
            intent.getStringExtra(Intents.EXTRA_OPEN) != null -> Launch.Open(intent.getStringExtra(Intents.EXTRA_OPEN)!!)
            else -> null
        } ?: viewModel.launch.value
    }

    /** Launcher shortcuts (dynamic, so they follow the debug/release application id). */
    private fun publishShortcuts() {
        fun shortcut(id: String, label: String, icon: Int, intent: Intent) = ShortcutInfoCompat.Builder(this, id)
            .setShortLabel(label).setIcon(IconCompat.createWithResource(this, icon))
            .setIntent(intent.setClass(this, MainActivity::class.java)).build()
        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(
                this,
                listOf(
                    shortcut("task", "New task", com.rajdeepbiswas.quire.core.designsystem.R.drawable.quire_ic_plus, Intent(ACTION_CAPTURE).putExtra(EXTRA_KIND, "task")),
                    shortcut("event", "New event", com.rajdeepbiswas.quire.core.designsystem.R.drawable.quire_ic_calendar, Intent(ACTION_CAPTURE).putExtra(EXTRA_KIND, "event")),
                    shortcut("today", "Today", com.rajdeepbiswas.quire.core.designsystem.R.drawable.quire_ic_sun, Intent(Intent.ACTION_VIEW).putExtra(Intents.EXTRA_OPEN, "home")),
                    shortcut("search", "Search", com.rajdeepbiswas.quire.core.designsystem.R.drawable.quire_ic_search, Intent(Intent.ACTION_VIEW).putExtra(Intents.EXTRA_OPEN, "search")),
                ),
            )
        }
    }

    companion object {
        const val ACTION_CAPTURE = "com.rajdeepbiswas.quire.action.CAPTURE"
        const val EXTRA_KIND = "kind"
    }
}
