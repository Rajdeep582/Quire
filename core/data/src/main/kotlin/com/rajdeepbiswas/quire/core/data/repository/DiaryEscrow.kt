package com.rajdeepbiswas.quire.core.data.repository

import androidx.core.content.edit
import android.content.Context
import android.util.Base64
import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.network.RemoteFunctions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

sealed interface EscrowRecovery {
    data class Key(val dek: ByteArray) : EscrowRecovery
    data object NeedsPassword : EscrowRecovery
    data object NoBackup : EscrowRecovery
    data object Offline : EscrowRecovery
}

/**
 * Account recovery for the diary (owner decision 2026-12-09; docs/04-security.md §5a).
 * After any unlock the diary key is backed up once through the `diary-escrow` Edge Function, which
 * stores it encrypted with a per-user server key. If the passphrase is forgotten, the user confirms
 * their account password and the function hands the key back.
 *
 * Trade-off (accepted by the owner): the diary is no longer zero-knowledge to the project owner.
 */
@Singleton
class DiaryEscrow @Inject constructor(
    private val functions: RemoteFunctions,
    @ApplicationContext context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val prefs = context.getSharedPreferences("quire_diary_escrow", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    /** Fire-and-forget; retried on the next unlock until the server confirms. */
    fun backUp(userId: String, dek: ByteArray) {
        if (prefs.getBoolean(userId, false)) return
        val copy = dek.copyOf()
        scope.launch {
            mutex.withLock {
                if (prefs.getBoolean(userId, false)) return@withLock
                val body = buildJsonObject {
                    put("action", "store")
                    put("dek", Base64.encodeToString(copy, Base64.NO_WRAP))
                }
                val (status, json) = functions.call(FUNCTION, body)
                if (status == 200 && json?.get("stored")?.jsonPrimitive?.booleanOrNull == true) prefs.edit { putBoolean(userId, true) }
            }
            copy.fill(0)
        }
    }

    suspend fun recover(): EscrowRecovery {
        val (status, json) = functions.call(FUNCTION, buildJsonObject { put("action", "recover") })
        return when (status) {
            200 -> json?.get("dek")?.jsonPrimitive?.contentOrNull
                ?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
                ?.takeIf { it.size == 32 }
                ?.let { EscrowRecovery.Key(it) } ?: EscrowRecovery.Offline
            403 -> EscrowRecovery.NeedsPassword
            // 404 also means "function not deployed"; only the function's own answer counts as no backup.
            404 -> if (json?.get("error")?.jsonPrimitive?.contentOrNull == "no_backup") EscrowRecovery.NoBackup else EscrowRecovery.Offline
            else -> EscrowRecovery.Offline
        }
    }

    fun clear() = prefs.edit { clear() }

    private companion object { const val FUNCTION = "diary-escrow" }
}
