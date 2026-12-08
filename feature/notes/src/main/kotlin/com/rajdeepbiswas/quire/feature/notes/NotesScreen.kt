package com.rajdeepbiswas.quire.feature.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

/** Designed empty state for the Phase 5 shell. Real content arrives with its Phase 6 slice. */
@Composable
fun NotesRoute() {
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background)) {
        QuireTopBar(stringResource(R.string.notes_title), large = true)
        EmptyState(
            icon = QuireIcons.Notes,
            title = stringResource(R.string.notes_empty_title),
            body = stringResource(R.string.notes_empty_body),
        )
    }
}
