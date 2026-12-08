package com.rajdeepbiswas.quire.feature.tasks

import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.navigation.TasksKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
object TasksEntries {
    @Provides
    @IntoSet
    fun entries(): EntryProviderInstaller = EntryProviderInstaller { scope ->
        with(scope) { entry<TasksKey> { TasksRoute() } }
    }
}
