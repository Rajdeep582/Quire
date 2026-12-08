package com.rajdeepbiswas.quire.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class IdsTest {
    @Test
    fun `uuid v7 has version 7 and RFC variant`() {
        val uuid = UUID.fromString(Ids.newId(1_733_650_000_000))
        assertEquals(7, uuid.version())
        assertEquals(2, uuid.variant())
    }

    @Test
    fun `ids are time ordered`() {
        val a = Ids.newId(1_000)
        val b = Ids.newId(2_000)
        assertTrue(a < b)
    }
}
