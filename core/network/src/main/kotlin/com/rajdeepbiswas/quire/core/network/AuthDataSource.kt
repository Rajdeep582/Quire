package com.rajdeepbiswas.quire.core.network

import com.rajdeepbiswas.quire.core.model.AuthFailure
import com.rajdeepbiswas.quire.core.model.AuthResult
import com.rajdeepbiswas.quire.core.model.AuthState
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.HttpRequestException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Supabase Auth adapter. Maps SDK types/errors to domain types (no SDK leaks above core:data). */
@Singleton
class AuthDataSource @Inject constructor(private val client: SupabaseClient) {

    val state: Flow<AuthState> = client.auth.sessionStatus.map { status ->
        when (status) {
            is SessionStatus.Authenticated -> {
                val user = status.session.user
                AuthState.SignedIn(userId = user?.id.orEmpty(), email = user?.email)
            }
            is SessionStatus.NotAuthenticated -> AuthState.SignedOut
            is SessionStatus.RefreshFailure -> {
                // Keep the user signed in locally; sync retries once the network is back.
                val session = client.auth.currentSessionOrNull()
                if (session != null) AuthState.SignedIn(session.user?.id.orEmpty(), session.user?.email) else AuthState.SignedOut
            }
            else -> AuthState.Initializing
        }
    }

    suspend fun signIn(email: String, password: String): AuthResult = guard {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        AuthResult.Success
    }

    /** Email of the signed-in account (used to re-confirm the account password). */
    fun currentEmail(): String? = client.auth.currentUserOrNull()?.email

    suspend fun signUp(email: String, password: String): AuthResult = guard {
        client.auth.signUpWith(Email) {
            this.email = email
            this.password = password
        }
        if (client.auth.currentSessionOrNull() != null) AuthResult.Success else AuthResult.ConfirmEmail
    }

    suspend fun signOut() {
        runCatching { client.auth.signOut() }
        client.auth.clearSession()
    }

    private inline fun guard(block: () -> AuthResult): AuthResult {
        if (!BackendConfig.isConfigured) return AuthResult.Failure(AuthFailure.NotConfigured)
        return try {
            block()
        } catch (e: AuthRestException) {
            val code = e.error.lowercase()
            AuthResult.Failure(
                when {
                    "invalid" in code && "credential" in code -> AuthFailure.InvalidCredentials
                    "weak" in code -> AuthFailure.WeakPassword
                    "exists" in code || "already" in code -> AuthFailure.EmailInUse
                    else -> AuthFailure.Unknown
                },
            )
        } catch (e: HttpRequestException) {
            AuthResult.Failure(AuthFailure.Network)
        } catch (e: Exception) {
            AuthResult.Failure(AuthFailure.Unknown)
        }
    }
}
