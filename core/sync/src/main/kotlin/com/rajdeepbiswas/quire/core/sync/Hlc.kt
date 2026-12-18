package com.rajdeepbiswas.quire.core.sync

/**
 * Hybrid Logical Clock value (docs/04-sync.md §2). String form sorts lexicographically:
 * `0001733650000000-00003-<node>`.
 */
data class Hlc(val wallMillis: Long, val counter: Int, val node: String) : Comparable<Hlc> {
    override fun compareTo(other: Hlc): Int =
        compareValuesBy(this, other, Hlc::wallMillis, Hlc::counter, Hlc::node)

    override fun toString(): String =
        "${wallMillis.toString().padStart(16, '0')}-${counter.toString().padStart(5, '0')}-$node"

    companion object {
        fun parse(value: String): Hlc {
            val parts = value.split('-', limit = 3)
            require(parts.size == 3) { "Bad HLC" }
            return Hlc(parts[0].toLong(), parts[1].toInt(), parts[2])
        }
    }
}

/** Issues monotonic HLCs for this device and absorbs remote ones (skew protection). */
class HlcGenerator(private val node: String, private val wallClock: () -> Long, initial: Hlc? = null) {
    private var last: Hlc = initial ?: Hlc(0, 0, node)
    private var maxRemoteWall: Long = 0L

    @Synchronized
    fun next(): Hlc {
        val now = wallClock()
        // If local wall clock was far ahead (>5 min) and was corrected back without remote confirmation,
        // re-anchor instead of pinning all future writes in the rejected future window.
        val floor = if (last.wallMillis - now > MAX_LOCAL_BACKWARD_DRIFT_MS && last.wallMillis > maxRemoteWall) {
            maxRemoteWall
        } else {
            last.wallMillis
        }
        last = if (now > floor) {
            Hlc(now, 0, node)
        } else {
            Hlc(floor, if (floor == last.wallMillis) last.counter + 1 else 0, node)
        }
        return last
    }

    @Synchronized
    fun receive(remote: Hlc) {
        val now = wallClock()
        maxRemoteWall = maxOf(maxRemoteWall, remote.wallMillis)
        val wall = maxOf(now, last.wallMillis, remote.wallMillis)
        val counter = when {
            wall == last.wallMillis && wall == remote.wallMillis -> maxOf(last.counter, remote.counter) + 1
            wall == last.wallMillis -> last.counter + 1
            wall == remote.wallMillis -> remote.counter + 1
            else -> 0
        }
        last = Hlc(wall, counter, node)
    }

    @Synchronized
    fun current(): Hlc = last

    private companion object {
        const val MAX_LOCAL_BACKWARD_DRIFT_MS = 300_000L
    }
}
