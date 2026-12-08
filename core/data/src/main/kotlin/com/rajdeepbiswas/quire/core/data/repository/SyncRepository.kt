package com.rajdeepbiswas.quire.core.data.repository

import com.rajdeepbiswas.quire.core.model.SyncStatus
import com.rajdeepbiswas.quire.core.sync.SyncEngine
import com.rajdeepbiswas.quire.core.sync.work.SyncScheduler
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class SyncRepository @Inject constructor(private val engine: SyncEngine, private val scheduler: SyncScheduler) {
    val status: Flow<SyncStatus> = engine.status
    fun syncNow() = scheduler.syncNow()
}
