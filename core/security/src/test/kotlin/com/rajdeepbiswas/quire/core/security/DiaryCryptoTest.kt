package com.rajdeepbiswas.quire.core.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryCryptoTest {
    private val fast = DiaryCrypto.KdfParams(memoryKiB = 1024, iterations = 1)

    @Test fun `passphrase wraps and unwraps DEK`() {
        val dek = DiaryCrypto.newDek()
        val salt = DiaryCrypto.newSalt()
        val wrapped = DiaryCrypto.wrap(DiaryCrypto.passKek("correct horse".toCharArray(), salt, fast), dek)
        assertArrayEquals(dek, DiaryCrypto.unwrap(DiaryCrypto.passKek("correct horse".toCharArray(), salt, fast), wrapped))
        assertTrue(runCatching { DiaryCrypto.unwrap(DiaryCrypto.passKek("wrong".toCharArray(), salt, fast), wrapped) }.isFailure)
    }

    @Test fun `recovery key round trip`() {
        val key = DiaryCrypto.newRecoveryKey()
        val text = DiaryCrypto.formatRecoveryKey(key)
        assertEquals(26, text.count { it != '-' })
        assertArrayEquals(key, DiaryCrypto.parseRecoveryKey(text.lowercase()))
        assertNull(DiaryCrypto.parseRecoveryKey("short"))
    }

    @Test fun `entry ciphertext bound to id and version`() {
        val dek = DiaryCrypto.newDek()
        val ct = DiaryCrypto.encryptEntry(dek, "e1", 1, "{\"body\":\"hi\"}")
        assertEquals("{\"body\":\"hi\"}", DiaryCrypto.decryptEntry(dek, "e1", 1, ct))
        assertTrue(runCatching { DiaryCrypto.decryptEntry(dek, "e2", 1, ct) }.isFailure)
    }

    @Test fun `kdf params encode decode`() {
        val p = DiaryCrypto.KdfParams(1234, 4, 2)
        assertEquals(p, DiaryCrypto.KdfParams.decode(p.encode()))
    }

    @Test fun strength() {
        assertEquals(0, DiaryCrypto.strength("abc".toCharArray()))
        assertTrue(DiaryCrypto.strength("Blue-Kettle-Morning-42".toCharArray()) >= 3)
    }
}
