package com.rajdeepbiswas.quire.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDateTime
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val now: LocalDateTime,
    val openTasks: Int = 0,
    val doneTasks: Int = 0,
)

/** Phase 5 home: real counts from the local DB. Full dashboard (agenda, week strip, events) is slice 6.2. */
@HiltViewModel
class HomeViewModel @Inject constructor(tasks: TaskRepository, clock: Clock) : ViewModel() {
    private val initial = HomeUiState(now = LocalDateTime.ofInstant(clock.now(), clock.zone()))

    val state: StateFlow<HomeUiState> = tasks.observeTasks().map { list ->
        initial.copy(
            loading = false,
            now = LocalDateTime.ofInstant(clock.now(), clock.zone()),
            openTasks = list.count { !it.isDone },
            doneTasks = list.count { it.isDone },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)
}
