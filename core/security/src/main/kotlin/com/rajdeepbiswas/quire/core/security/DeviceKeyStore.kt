package com.rajdeepbiswas.quire.core.security

import android.app.KeyguardManager
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DeviceKEK: Android Keystore AES-256-GCM key that needs biometric/credential auth per use and is
 * invalidated when biometrics change (docs/04-security.md §5). Wraps the local DEK cache.
 */
@Singleton
class DeviceKeyStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: SecureStore,
) {
    private val keyStore: KeyStore get() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    /** Device has a screen lock, so an auth-bound key can exist. */
    fun isDeviceSecure(): Boolean = context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    suspend fun hasWrappedDek(): Boolean = store.get(WRAPPED) != null && keyStore.containsAlias(ALIAS)

    /** Cipher to pass to BiometricPrompt for enabling (encrypt) — creates the key if needed. */
    fun encryptCipher(): Cipher? = runCatching {
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
    }.getOrElse { if (it is KeyPermanentlyInvalidatedException) reset(); null }

    /** Cipher for unlocking; null when the key was invalidated (biometric enrolment changed). */
    suspend fun decryptCipher(): Cipher? {
        val blob = store.get(WRAPPED) ?: return null
        if (!keyStore.containsAlias(ALIAS)) return null
        return runCatching {
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, keyStore.getKey(ALIAS, null) as SecretKey, GCMParameterSpec(128, blob, 0, 12))
            }
        }.getOrElse {
            if (it is KeyPermanentlyInvalidatedException) clear()
            null
        }
    }

    /** After successful auth with [encryptCipher]. */
    suspend fun storeDek(authorized: Cipher, dek: ByteArray) {
        store.put(WRAPPED, authorized.iv + authorized.doFinal(dek))
    }

    /** After successful auth with [decryptCipher]. */
    suspend fun readDek(authorized: Cipher): ByteArray? {
        val blob = store.get(WRAPPED) ?: return null
        return runCatching { authorized.doFinal(blob, 12, blob.size - 12) }.getOrNull()
    }

    suspend fun clear() {
        store.remove(WRAPPED)
        reset()
    }

    private fun reset() = runCatching { keyStore.deleteEntry(ALIAS) }

    private fun key(): SecretKey {
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL)
            .setInvalidatedByBiometricEnrollment(true)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply { init(spec) }.generateKey()
    }

    private companion object {
        const val ALIAS = "quire_diary_device_kek"
        const val WRAPPED = "diary_dek_device"
    }
}
