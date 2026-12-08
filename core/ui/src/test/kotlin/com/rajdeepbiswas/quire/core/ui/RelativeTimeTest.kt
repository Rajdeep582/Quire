package com.rajdeepbiswas.quire.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RelativeTimeTest {
    @Test
    fun formats() {
        val now = 10_000_000_000L
        assertEquals("just now", relativeAgo(now - 10_000, now))
        assertEquals("5 min ago", relativeAgo(now - 5 * 60_000, now))
        assertEquals("3 h ago", relativeAgo(now - 3 * 3_600_000, now))
        assertEquals("yesterday", relativeAgo(now - 30 * 3_600_000L, now))
    }
}
