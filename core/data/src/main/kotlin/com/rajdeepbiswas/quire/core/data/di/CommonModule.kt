package com.rajdeepbiswas.quire.core.data.di

import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Dispatcher
import com.rajdeepbiswas.quire.core.common.QuireDispatcher
import com.rajdeepbiswas.quire.core.common.SystemClock
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CommonModule {
    @Binds abstract fun clock(impl: SystemClock): Clock

    companion object {
        @Provides @Dispatcher(QuireDispatcher.IO) fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO
        @Provides @Dispatcher(QuireDispatcher.Default) fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

        @Provides
        @Singleton
        @ApplicationScope
        fun appScope(@Dispatcher(QuireDispatcher.Default) dispatcher: CoroutineDispatcher): CoroutineScope =
            CoroutineScope(SupervisorJob() + dispatcher)
    }
}
