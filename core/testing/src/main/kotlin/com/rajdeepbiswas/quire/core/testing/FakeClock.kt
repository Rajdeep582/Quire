package com.rajdeepbiswas.quire.core.testing

import com.rajdeepbiswas.quire.core.common.Clock
import java.time.ZoneId

class FakeClock(var millis: Long = 1_733_650_000_000, var zoneId: ZoneId = ZoneId.of("Asia/Kolkata")) : Clock {
    override fun nowMillis(): Long = millis
    override fun zone(): ZoneId = zoneId
    fun advance(ms: Long) { millis += ms }
}
