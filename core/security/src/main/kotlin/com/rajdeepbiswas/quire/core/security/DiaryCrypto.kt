package com.rajdeepbiswas.quire.core.security

import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.generators.HKDFBytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.bouncycastle.crypto.params.HKDFParameters
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Diary end-to-end crypto (docs/04-security.md §5, ADR-0003).
 * - DEK: random 256-bit AES key; entries are AES-256-GCM with AAD = entryId|keyVersion.
 * - PassKEK: Argon2id(passphrase, 16-byte salt, m=64 MiB, t=3, p=1).
 * - RecoveryKEK: HKDF-SHA256(128-bit recovery key).
 * Wrapped blobs are Base64(iv ‖ ciphertext+tag). Pure JVM — unit-tested without Android.
 */
object DiaryCrypto {
    private val random = SecureRandom()
    private const val IV = 12
    private const val TAG_BITS = 128

    data class KdfParams(val memoryKiB: Int = 65_536, val iterations: Int = 3, val parallelism: Int = 1) {
        fun encode() = "{\"alg\":\"argon2id\",\"m\":$memoryKiB,\"t\":$iterations,\"p\":$parallelism}"

        companion object {
            fun decode(json: String?): KdfParams {
                if (json == null) return KdfParams()
                fun int(k: String) = Regex("\"$k\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toInt()
                return KdfParams(int("m") ?: 65_536, int("t") ?: 3, int("p") ?: 1)
            }
        }
    }

    fun newDek(): ByteArray = ByteArray(32).also(random::nextBytes)
    fun newSalt(): ByteArray = ByteArray(16).also(random::nextBytes)

    fun passKek(passphrase: CharArray, salt: ByteArray, params: KdfParams = KdfParams()): ByteArray {
        val p = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withSalt(salt)
            .withMemoryAsKB(params.memoryKiB)
            .withIterations(params.iterations)
            .withParallelism(params.parallelism)
            .build()
        val out = ByteArray(32)
        Argon2BytesGenerator().apply { init(p) }.generateBytes(passphrase, out)
        return out
    }

    fun recoveryKek(recoveryKey: ByteArray): ByteArray {
        val out = ByteArray(32)
        HKDFBytesGenerator(SHA256Digest()).apply {
            init(HKDFParameters(recoveryKey, "quire-diary-recovery".toByteArray(), "kek-v1".toByteArray()))
        }.generateBytes(out, 0, out.size)
        return out
    }

    fun wrap(kek: ByteArray, plain: ByteArray, aad: ByteArray? = null): String = b64(seal(SecretKeySpec(kek, "AES"), plain, aad))
    fun unwrap(kek: ByteArray, wrapped: String, aad: ByteArray? = null): ByteArray = open(SecretKeySpec(kek, "AES"), unb64(wrapped), aad)

    fun encryptEntry(dek: ByteArray, entryId: String, keyVersion: Int, json: String): String =
        wrap(dek, json.toByteArray(Charsets.UTF_8), aad(entryId, keyVersion))

    fun decryptEntry(dek: ByteArray, entryId: String, keyVersion: Int, ciphertext: String): String =
        String(unwrap(dek, ciphertext, aad(entryId, keyVersion)), Charsets.UTF_8)

    private fun aad(entryId: String, keyVersion: Int) = "$entryId|$keyVersion".toByteArray()

    fun seal(key: SecretKey, plain: ByteArray, aad: ByteArray?): ByteArray {
        val iv = ByteArray(IV).also(random::nextBytes)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        aad?.let(c::updateAAD)
        return iv + c.doFinal(plain)
    }

    fun open(key: SecretKey, blob: ByteArray, aad: ByteArray?): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, blob, 0, IV))
        aad?.let(c::updateAAD)
        return c.doFinal(blob, IV, blob.size - IV)
    }

    // Recovery key: 16 random bytes shown as 26 Base32 chars in groups of 4 (XXXX-XXXX-…).
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun newRecoveryKey(): ByteArray = ByteArray(16).also(random::nextBytes)

    fun formatRecoveryKey(bytes: ByteArray): String {
        val sb = StringBuilder()
        var buffer = 0
        var bits = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xff)
            bits += 8
            while (bits >= 5) {
                sb.append(ALPHABET[(buffer shr (bits - 5)) and 31]); bits -= 5
            }
        }
        if (bits > 0) sb.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return sb.chunked(4).joinToString("-")
    }

    fun parseRecoveryKey(text: String): ByteArray? {
        val clean = text.uppercase().filter { it in ALPHABET }
        if (clean.length != 26) return null
        val out = ByteArray(16)
        var buffer = 0
        var bits = 0
        var i = 0
        for (ch in clean) {
            buffer = (buffer shl 5) or ALPHABET.indexOf(ch)
            bits += 5
            if (bits >= 8 && i < 16) {
                out[i++] = (buffer shr (bits - 8)).toByte(); bits -= 8
            }
        }
        return out
    }

    /** Rough strength score 0–4 (length + character classes + no trivial repeats). */
    fun strength(pass: CharArray): Int {
        if (pass.size < 8) return 0
        val s = String(pass)
        var score = 0
        if (s.length >= 10) score++
        if (s.length >= 14) score++
        val classes = listOf(s.any(Char::isLowerCase), s.any(Char::isUpperCase), s.any(Char::isDigit), s.any { !it.isLetterOrDigit() }).count { it }
        if (classes >= 2) score++
        if (classes >= 3 || s.count { it == ' ' } >= 2) score++
        if (s.toSet().size < 5) score = minOf(score, 1)
        return score.coerceIn(0, 4)
    }

    fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    fun unb64(s: String): ByteArray = Base64.getDecoder().decode(s)
}
