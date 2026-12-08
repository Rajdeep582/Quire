package com.rajdeepbiswas.quire.feature.tasks

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.navigation.TaskDetailKey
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
        with(scope) {
            entry<TasksKey> { key -> TasksRoute(initialFilter = TaskFilter.fromKey(key.filter)) }
            entry<TaskDetailKey> { key ->
                TaskDetailRoute(hiltViewModel<TaskDetailViewModel, TaskDetailViewModel.Factory>(key = key.id) { it.create(key.id) })
            }
        }
    }
}
