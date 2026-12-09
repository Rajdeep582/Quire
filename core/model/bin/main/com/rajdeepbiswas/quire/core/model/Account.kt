package com.rajdeepbiswas.quire.core.model

sealed interface AuthState {
    data object Initializing : AuthState
    data object SignedOut : AuthState
    data class SignedIn(val userId: String, val email: String?) : AuthState
}

sealed interface AuthResult {
    data object Success : AuthResult
    /** Sign-up succeeded but the backend requires email confirmation before sign-in. */
    data object ConfirmEmail : AuthResult
    data class Failure(val reason: AuthFailure) : AuthResult
}

enum class AuthFailure { InvalidCredentials, WeakPassword, EmailInUse, Network, NotConfigured, Unknown }

data class SyncStatus(
    val state: SyncState = SyncState.Idle,
    val pendingChanges: Int = 0,
    val lastSuccessAtMillis: Long? = null,
    val lastError: String? = null,
)

enum class SyncState { Idle, Syncing, Offline, Error }
