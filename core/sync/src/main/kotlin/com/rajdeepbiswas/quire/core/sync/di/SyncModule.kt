package com.rajdeepbiswas.quire.core.sync.di

import com.rajdeepbiswas.quire.core.sync.DeviceIdProvider
import com.rajdeepbiswas.quire.core.sync.PrefsDeviceId
import com.rajdeepbiswas.quire.core.sync.SyncAdapter
import com.rajdeepbiswas.quire.core.sync.SyncBackend
import com.rajdeepbiswas.quire.core.sync.SyncTrigger
import com.rajdeepbiswas.quire.core.sync.adapter.TaskSyncAdapter
import com.rajdeepbiswas.quire.core.sync.remote.SupabaseSyncBackend
import com.rajdeepbiswas.quire.core.sync.work.SyncScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncModule {
    @Binds abstract fun backend(impl: SupabaseSyncBackend): SyncBackend
    @Binds abstract fun trigger(impl: SyncScheduler): SyncTrigger
    @Binds abstract fun deviceId(impl: PrefsDeviceId): DeviceIdProvider
    @Binds @IntoSet abstract fun taskAdapter(impl: TaskSyncAdapter): SyncAdapter<*>
}
