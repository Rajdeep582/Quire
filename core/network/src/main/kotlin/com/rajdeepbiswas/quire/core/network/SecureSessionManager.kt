package com.rajdeepbiswas.quire.core.network

import com.rajdeepbiswas.quire.core.security.SecureStore
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.serialization.json.Json
import javax.inject.Inject

/** Persists the Supabase session encrypted at rest (ADR-0009) instead of plain SharedPreferences. */
class SecureSessionManager @Inject constructor(private val store: SecureStore) : SessionManager {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun saveSession(session: UserSession) {
        store.put(KEY, json.encodeToString(UserSession.serializer(), session).encodeToByteArray())
    }

    override suspend fun loadSession(): UserSession =
        store.get(KEY)?.decodeToString()
            ?.let { runCatching { json.decodeFromString(UserSession.serializer(), it) }.getOrNull() }
            ?: throw NoSessionFoundException()

    override suspend fun deleteSession() {
        store.remove(KEY)
    }

    private companion object {
        const val KEY = "supabase_session"
    }
}
