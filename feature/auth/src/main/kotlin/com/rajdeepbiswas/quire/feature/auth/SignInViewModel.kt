package com.rajdeepbiswas.quire.feature.auth

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.data.repository.AuthRepository
import com.rajdeepbiswas.quire.core.model.AuthFailure
import com.rajdeepbiswas.quire.core.model.AuthResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SignInUiState(
    val signUp: Boolean = false,
    val email: String = "",
    val password: String = "",
    val loading: Boolean = false,
    @StringRes val emailError: Int? = null,
    @StringRes val passwordError: Int? = null,
    @StringRes val formError: Int? = null,
    @StringRes val info: Int? = null,
)

@HiltViewModel
class SignInViewModel @Inject constructor(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(
        SignInUiState(formError = if (auth.isBackendConfigured) null else R.string.auth_error_not_configured),
    )
    val state: StateFlow<SignInUiState> = _state

    /** Prebuilt APK without a Project URL: ask for it once on this screen. */
    val needsProjectUrl: Boolean get() = !auth.isBackendConfigured && auth.backendHasKey

    fun saveProjectUrl(context: android.content.Context, url: String): Boolean = auth.saveBackendUrl(context, url)

    fun onEmail(value: String) = _state.update { it.copy(email = value, emailError = null, formError = null) }
    fun onPassword(value: String) = _state.update { it.copy(password = value, passwordError = null, formError = null) }
    fun toggleMode() = _state.update { it.copy(signUp = !it.signUp, formError = null, info = null) }

    fun submit() {
        val s = _state.value
        if (s.loading) return
        val emailError = if (EMAIL.matches(s.email.trim())) null else R.string.auth_error_invalid_email
        val passwordError = if (s.password.length >= 8) null else R.string.auth_error_short_password
        if (emailError != null || passwordError != null) {
            _state.update { it.copy(emailError = emailError, passwordError = passwordError) }
            return
        }
        _state.update { it.copy(loading = true, formError = null, info = null) }
        viewModelScope.launch {
            val result = if (s.signUp) auth.signUp(s.email, s.password) else auth.signIn(s.email, s.password)
            _state.update {
                when (result) {
                    AuthResult.Success -> it.copy(loading = false)
                    AuthResult.ConfirmEmail -> it.copy(loading = false, signUp = false, info = R.string.auth_confirm_email)
                    is AuthResult.Failure -> it.copy(loading = false, formError = result.reason.message())
                }
            }
        }
    }

    private fun AuthFailure.message() = when (this) {
        AuthFailure.InvalidCredentials -> R.string.auth_error_invalid_credentials
        AuthFailure.WeakPassword -> R.string.auth_error_weak_password
        AuthFailure.EmailInUse -> R.string.auth_error_email_in_use
        AuthFailure.Network -> R.string.auth_error_network
        AuthFailure.NotConfigured -> R.string.auth_error_not_configured
        AuthFailure.Unknown -> R.string.auth_error_unknown
    }

    private companion object {
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
