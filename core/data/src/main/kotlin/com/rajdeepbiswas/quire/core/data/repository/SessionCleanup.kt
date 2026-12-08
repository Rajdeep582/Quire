package com.rajdeepbiswas.quire.core.data.repository

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

/** Runs on sign-out so nothing of the previous account survives (alarms, keys, caches). */
fun interface SessionCleanup {
    suspend fun onSignOut()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class SessionCleanupModule {
    @Multibinds abstract fun cleanups(): Set<SessionCleanup>
}
