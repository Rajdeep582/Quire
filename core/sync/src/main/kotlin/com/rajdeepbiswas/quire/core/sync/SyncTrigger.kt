package com.rajdeepbiswas.quire.core.sync

/** Asks for a sync soon (debounced). Implemented by WorkManager scheduling. */
fun interface SyncTrigger {
    fun requestSync()
}
