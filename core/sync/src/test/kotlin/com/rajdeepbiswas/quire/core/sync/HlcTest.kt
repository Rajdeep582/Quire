package com.rajdeepbiswas.quire.core.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HlcTest {
    @Test
    fun `string form round-trips and sorts like the value`() {
        val a = Hlc(1_000, 2, "dev")
        val b = Hlc(1_000, 10, "dev")
        assertEquals(a, Hlc.parse(a.toString()))
        assertTrue(a < b)
        assertTrue(a.toString() < b.toString())
    }

    @Test
    fun `next is monotonic even when wall clock goes backwards`() {
        var wall = 5_000L
        val gen = HlcGenerator("d", { wall })
        val first = gen.next()
        wall = 1_000
        val second = gen.next()
        assertTrue(second > first)
    }

    @Test
    fun `receive jumps ahead of a remote clock from the future`() {
        val gen = HlcGenerator("local", { 1_000 })
        gen.receive(Hlc(9_000, 3, "remote"))
        assertTrue(gen.next() > Hlc(9_000, 3, "remote"))
    }
}
