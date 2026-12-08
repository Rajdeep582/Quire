package com.rajdeepbiswas.quire.core.ui

import java.time.Duration

/** "just now", "5 min ago", "3 h ago", "2 days ago". */
fun relativeAgo(fromMillis: Long, nowMillis: Long): String {
    val d = Duration.ofMillis((nowMillis - fromMillis).coerceAtLeast(0))
    return when {
        d.toMinutes() < 1 -> "just now"
        d.toHours() < 1 -> "${d.toMinutes()} min ago"
        d.toDays() < 1 -> "${d.toHours()} h ago"
        d.toDays() == 1L -> "yesterday"
        else -> "${d.toDays()} days ago"
    }
}
