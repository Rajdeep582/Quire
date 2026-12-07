package com.rajdeepbiswas.quire.catalog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.catalog.DesignSystemCatalog
import com.rajdeepbiswas.quire.core.designsystem.component.QuireSegmentedControl
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.designsystem.theme.ThemeMode

class CatalogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            var mode by remember { mutableIntStateOf(2) }
            QuireTheme(mode = ThemeMode.entries[mode]) {
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    QuireSegmentedControl(listOf("Light", "Dark", "System"), mode, { mode = it }, Modifier.padding(12.dp))
                    DesignSystemCatalog()
                }
            }
        }
    }
}
