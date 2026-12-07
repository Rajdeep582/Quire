package com.rajdeepbiswas.quire.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimeInputDefaults
import androidx.compose.material3.TimePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIconImage
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuireBottomSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = QuireTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
        shape = QuireTheme.shapes.sheet,
        containerColor = c.surface1,
        contentColor = c.textPrimary,
        scrimColor = c.scrim,
        tonalElevation = 0.dp,
        dragHandle = { SheetHandle() },
        content = content,
    )
}

@Composable
fun SheetHandle(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.width(36.dp).height(4.dp).clip(QuireTheme.shapes.full).background(QuireTheme.colors.outlineStrong.copy(alpha = 0.5f)))
    }
}

/** Static sheet surface (used in catalog/screenshot and inside custom hosts). */
@Composable
fun SheetSurface(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(QuireTheme.shapes.sheet).background(QuireTheme.colors.surface1),
    ) {
        SheetHandle()
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuireDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
    destructive: Boolean = false,
) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        DialogSurface(title, body, confirmLabel, onConfirm, dismissLabel, onDismiss, destructive)
    }
}

@Composable
fun DialogSurface(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String,
    onDismiss: () -> Unit,
    destructive: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = QuireTheme.colors
    Column(
        modifier.clip(QuireTheme.shapes.xl).background(c.surface1).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = QuireTheme.typography.headlineMedium, color = c.textPrimary)
        Text(body, style = QuireTheme.typography.bodyMedium, color = c.textSecondary)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            QuireButton(dismissLabel, onDismiss, variant = ButtonVariant.Ghost)
            QuireButton(confirmLabel, onConfirm, variant = if (destructive) ButtonVariant.Destructive else ButtonVariant.Primary)
        }
    }
}

/** Snackbar with optional Undo. Inverse surface for contrast against any screen. */
@Composable
fun QuireSnackbar(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = QuireTheme.colors
    Row(
        modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .clip(QuireTheme.shapes.md)
            .background(c.inverseSurface)
            .padding(start = 16.dp, end = 4.dp)
            .height(52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, style = QuireTheme.typography.bodyMedium, color = c.onInverseSurface, modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) {
            Row(
                Modifier
                    .height(48.dp)
                    .clip(QuireTheme.shapes.sm)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tint = c.accentOnInverse
                if (actionLabel == "Undo") QuireIconImage(QuireIcons.Undo, null, tint = tint, size = 16.dp)
                Text(actionLabel, style = QuireTheme.typography.labelLarge, color = tint)
            }
        }
    }
}

@Composable
fun QuireSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState, modifier) { data: SnackbarData ->
        QuireSnackbar(
            message = data.visuals.message,
            actionLabel = data.visuals.actionLabel,
            onAction = { data.performAction() },
        )
    }
}

/** Custom-styled time entry (re-skinned M3 TimeInput with Quire tokens). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuireTimeInput(state: TimePickerState, modifier: Modifier = Modifier) {
    val c = QuireTheme.colors
    TimeInput(
        state = state,
        modifier = modifier,
        colors = TimeInputDefaults.colors(
            containerColor = c.surface1,
            periodSelectorBorderColor = c.outline,
            periodSelectorSelectedContainerColor = c.inverseSurface,
            periodSelectorContainerColor = c.surface1,
            periodSelectorSelectedContentColor = c.onInverseSurface,
            periodSelectorContentColor = c.textSecondary,
        ),
    )
}
