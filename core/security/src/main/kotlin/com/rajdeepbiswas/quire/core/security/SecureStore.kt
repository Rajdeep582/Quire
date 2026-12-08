package com.rajdeepbiswas.quire.core.security

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Small encrypted key-value store for secrets (session tokens). Tink AES-256-GCM keyset wrapped by
 * an Android Keystore master key (ADR-0009). Files live in no-backup storage.
 */
@Singleton
class SecureStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context, KEYSET_NAME, PREFS_NAME)
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    private val dir: File by lazy { File(context.noBackupFilesDir, "secure").apply { mkdirs() } }

    suspend fun put(key: String, value: ByteArray) = withContext(Dispatchers.IO) {
        val file = File(dir, key.fileName())
        val tmp = File(dir, key.fileName() + ".tmp")
        tmp.writeBytes(aead.encrypt(value, key.toByteArray()))
        tmp.renameTo(file)
    }

    suspend fun get(key: String): ByteArray? = withContext(Dispatchers.IO) {
        val file = File(dir, key.fileName())
        if (!file.exists()) return@withContext null
        runCatching { aead.decrypt(file.readBytes(), key.toByteArray()) }.getOrNull()
    }

    suspend fun remove(key: String) = withContext(Dispatchers.IO) {
        File(dir, key.fileName()).delete()
    }

    private fun String.fileName() = "s_" + filter { it.isLetterOrDigit() || it == '_' }

    private companion object {
        const val KEYSET_NAME = "quire_secure_keyset"
        const val PREFS_NAME = "quire_secure_keyset_prefs"
        const val MASTER_KEY_URI = "android-keystore://quire_secure_master"
    }
}
