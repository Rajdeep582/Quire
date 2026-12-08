package com.rajdeepbiswas.quire.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rajdeepbiswas.quire.core.designsystem.component.ButtonVariant
import com.rajdeepbiswas.quire.core.designsystem.component.QuireButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme

@Composable
fun SignInRoute(viewModel: SignInViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (viewModel.needsProjectUrl) {
        ConnectProjectScreen(viewModel::saveProjectUrl)
        return
    }
    SignInScreen(state, viewModel::onEmail, viewModel::onPassword, viewModel::submit, viewModel::toggleMode)
}

@Composable
fun SignInScreen(
    state: SignInUiState,
    onEmail: (String) -> Unit,
    onPassword: (String) -> Unit,
    onSubmit: () -> Unit,
    onToggleMode: () -> Unit,
) {
    val c = QuireTheme.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("QUIRE", style = QuireTheme.typography.overline, color = c.textTertiary)
            Text(
                stringResource(if (state.signUp) R.string.auth_title_sign_up else R.string.auth_title_sign_in),
                style = QuireTheme.typography.display,
                color = c.textPrimary,
            )
            Text(stringResource(R.string.auth_subtitle), style = QuireTheme.typography.bodyMedium, color = c.textSecondary)
            Spacer(Modifier.height(8.dp))
            QuireTextField(
                value = state.email,
                onValueChange = onEmail,
                label = stringResource(R.string.auth_email),
                leadingIcon = QuireIcons.Mention,
                errorText = state.emailError?.let { stringResource(it) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
            QuireTextField(
                value = state.password,
                onValueChange = onPassword,
                label = stringResource(R.string.auth_password),
                leadingIcon = QuireIcons.Lock,
                supportingText = if (state.signUp) stringResource(R.string.auth_password_hint) else null,
                errorText = state.passwordError?.let { stringResource(it) },
                password = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                onImeAction = onSubmit,
            )
            state.formError?.let { Text(stringResource(it), style = QuireTheme.typography.bodySmall, color = c.danger) }
            state.info?.let { Text(stringResource(it), style = QuireTheme.typography.bodySmall, color = c.success) }
            QuireButton(
                text = stringResource(if (state.signUp) R.string.auth_sign_up else R.string.auth_sign_in),
                onClick = onSubmit,
                loading = state.loading,
                modifier = Modifier.fillMaxWidth(),
            )
            QuireButton(
                text = stringResource(if (state.signUp) R.string.auth_switch_to_sign_in else R.string.auth_switch_to_sign_up),
                onClick = onToggleMode,
                variant = ButtonVariant.Ghost,
                enabled = !state.loading,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** One-time Supabase Project URL entry (Supabase → Project Settings → API → Project URL). */
@Composable
private fun ConnectProjectScreen(onSave: (android.content.Context, String) -> Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var url by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var error by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val c = QuireTheme.colors
    Column(
        Modifier.fillMaxSize().background(c.background).safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("QUIRE", style = QuireTheme.typography.overline, color = c.textTertiary)
        Text("Connect your cloud", style = QuireTheme.typography.display, color = c.textPrimary)
        Text(
            "Paste your Supabase Project URL (Project Settings → API). It looks like https://abcd1234.supabase.co. You only do this once on this phone.",
            style = QuireTheme.typography.bodyMedium, color = c.textSecondary,
        )
        QuireTextField(
            value = url, onValueChange = { url = it.trim(); error = null }, label = "Project URL", leadingIcon = QuireIcons.Cloud,
            errorText = error, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
        )
        QuireButton(
            text = "Save and restart",
            onClick = {
                if (onSave(context, url)) {
                    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                        ?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    context.startActivity(intent)
                    Runtime.getRuntime().exit(0)
                } else {
                    error = "Enter the full https:// address"
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
