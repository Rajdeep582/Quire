package com.rajdeepbiswas.quire.feature.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.model.Task
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TasksUiState(
    val loading: Boolean = true,
    val open: ImmutableList<Task> = persistentListOf(),
    val done: ImmutableList<Task> = persistentListOf(),
)

sealed interface TasksEffect {
    data class Deleted(val id: String) : TasksEffect
    data class Completed(val id: String) : TasksEffect
}

@HiltViewModel
class TasksViewModel @Inject constructor(private val tasks: TaskRepository) : ViewModel() {
    val state: StateFlow<TasksUiState> = tasks.observeTasks().map { list ->
        TasksUiState(
            loading = false,
            open = list.filterNot { it.isDone }.toImmutableList(),
            done = list.filter { it.isDone }.toImmutableList(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUiState())

    private val _effects = Channel<TasksEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun add(title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { tasks.add(title) }
    }

    fun setDone(id: String, done: Boolean) = viewModelScope.launch {
        tasks.setDone(id, done)
        if (done) _effects.send(TasksEffect.Completed(id))
    }

    fun rename(id: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { tasks.rename(id, title) }
    }

    fun delete(id: String) = viewModelScope.launch {
        tasks.delete(id)
        _effects.send(TasksEffect.Deleted(id))
    }

    fun undoDelete(id: String) = viewModelScope.launch { tasks.restore(id) }
    fun undoComplete(id: String) = viewModelScope.launch { tasks.setDone(id, false) }
}
