package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

/** Visible keyboard/D-pad focus ring in accent. Invisible for touch. */
fun Modifier.focusRing(shape: Shape): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val color = QuireTheme.colors.accent
    this
        .onFocusChanged { focused = it.isFocused }
        .border(2.dp, if (focused) color else Color.Transparent, shape)
}

