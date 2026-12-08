package com.rajdeepbiswas.quire.core.sync

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Entities this build syncs. Adding an adapter (new Phase 6 slice) must bump [VERSION] so devices
 * re-pull rows they previously skipped (docs/04-architecture.md §10).
 */
@Singleton
class SyncRegistry @Inject constructor(adapters: Set<@JvmSuppressWildcards SyncAdapter<*>>) {
    private val byEntity: Map<String, SyncAdapter<*>> = adapters.associateBy { it.entity }

    operator fun get(entity: String): SyncAdapter<*>? = byEntity[entity]

    companion object {
        const val VERSION = 1
    }
}
