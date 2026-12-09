package com.rajdeepbiswas.quire.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

/** Single source of time (docs/04-architecture.md §1.5). Inject; never call System time directly. */
interface Clock {
    fun nowMillis(): Long
    fun zone(): ZoneId
    fun now(): Instant = Instant.ofEpochMilli(nowMillis())
    fun localNow(): LocalDateTime = LocalDateTime.ofInstant(now(), zone())
    fun today(): LocalDate = localNow().toLocalDate()
}

class SystemClock @Inject constructor() : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}
