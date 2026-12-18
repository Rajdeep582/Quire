package com.rajdeepbiswas.quire.feature.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.data.repository.CaptureRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.domain.TaskGroup
import com.rajdeepbiswas.quire.core.domain.TaskGrouping
import com.rajdeepbiswas.quire.core.model.Task
import com.rajdeepbiswas.quire.core.model.TaskList
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

enum class TaskFilter(val label: String, val groups: List<TaskGroup>) {
    All("All", listOf(TaskGroup.Overdue, TaskGroup.Today, TaskGroup.Upcoming, TaskGroup.Later, TaskGroup.Unscheduled)),
    Today("Today", listOf(TaskGroup.Overdue, TaskGroup.Today)),
    Upcoming("Upcoming", listOf(TaskGroup.Upcoming, TaskGroup.Later)),
    Unscheduled("Unscheduled", listOf(TaskGroup.Unscheduled)),
    Completed("Completed", listOf(TaskGroup.Completed)),
    ;

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: All
    }
}

enum class TaskSort(val label: String) { Time("Time"), Priority("Priority") }

data class TasksUiState(
    val loading: Boolean = true,
    val filter: TaskFilter = TaskFilter.All,
    val sort: TaskSort = TaskSort.Time,
    val listId: String? = null,
    val lists: List<TaskList> = emptyList(),
    val sections: List<Pair<TaskGroup, List<Task>>> = emptyList(),
    val selection: Set<String> = emptySet(),
    val today: LocalDate = LocalDate.ofEpochDay(0L),
)

sealed interface TasksEffect {
    data class Deleted(val ids: List<String>) : TasksEffect
    data class Completed(val id: String, val rolledTo: LocalDate?) : TasksEffect
}

@HiltViewModel
class TasksViewModel @Inject constructor(
    private val tasks: TaskRepository,
    private val capture: CaptureRepository,
    private val clock: Clock,
) : ViewModel() {
    private val ui = MutableStateFlow(TasksUiState())
    private var appliedInitialFilter: TaskFilter? = null

    val state: StateFlow<TasksUiState> = combine(tasks.observeTasks(), tasks.observeLists(), ui) { all, lists, u ->
        val now = Instant.ofEpochMilli(clock.nowMillis()).atZone(clock.zone()).toLocalDateTime()
        val scoped = if (u.listId == null) all else all.filter { it.listId == u.listId }
        val grouped = TaskGrouping.group(scoped, now)
        val sections = u.filter.groups.map { g ->
            val items = grouped.of(g)
            g to if (u.sort == TaskSort.Priority) items.sortedWith(compareBy<Task> { it.priority.stored }.thenBy(nullsLast()) { it.dueDate }.thenBy(nullsLast()) { it.dueTime }) else items
        }.filter { it.second.isNotEmpty() }
        u.copy(loading = false, lists = lists, sections = sections, today = now.toLocalDate())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TasksUiState())

    private val _effects = Channel<TasksEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun applyInitialFilterIfNeeded(f: TaskFilter) {
        if (appliedInitialFilter == f) return
        appliedInitialFilter = f
        setFilter(f)
    }

    fun setFilter(f: TaskFilter) = ui.update { it.copy(filter = f, selection = emptySet()) }
    fun setSort(s: TaskSort) = ui.update { it.copy(sort = s) }
    fun setList(id: String?) = ui.update { it.copy(listId = id) }

    fun quickAdd(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val listName = ui.value.listId?.let { id -> state.value.lists.firstOrNull { it.id == id }?.name }
            val parsed = capture.parse(text).let { p -> if (p.list == null && listName != null) p.copy(list = listName) else p }
            val withDate = if (ui.value.filter == TaskFilter.Today && parsed.date == null) parsed.copy(date = capture.today()) else parsed
            capture.save(withDate, CaptureRepository.Kind.Task, text)
        }
    }

    fun setDone(id: String, done: Boolean) = viewModelScope.launch {
        val rolled = tasks.setDone(id, done)
        if (done) _effects.send(TasksEffect.Completed(id, rolled))
    }

    fun reschedule(id: String, date: LocalDate?) = viewModelScope.launch {
        val t = tasks.get(id) ?: return@launch
        tasks.setDue(id, date, if (date == null) null else t.dueTime)
    }

    fun toggleSelect(id: String) = ui.update { s -> s.copy(selection = if (id in s.selection) s.selection - id else s.selection + id) }
    fun clearSelection() = ui.update { it.copy(selection = emptySet()) }

    fun completeSelected() = bulk { ids -> ids.forEach { tasks.setDone(it, true) } }
    fun dateSelected(date: LocalDate?) = bulk { ids -> ids.forEach { id -> tasks.setDue(id, date, if (date == null) null else tasks.get(id)?.dueTime) } }
    fun moveSelected(listId: String?) = bulk { ids -> ids.forEach { tasks.setList(it, listId) } }
    fun deleteSelected() = bulk { ids ->
        ids.forEach { tasks.delete(it) }
        _effects.send(TasksEffect.Deleted(ids))
    }

    fun undoDelete(ids: List<String>) = viewModelScope.launch { ids.forEach { tasks.restore(it) } }
    fun undoComplete(id: String) = viewModelScope.launch { tasks.setDone(id, false) }

    private fun bulk(block: suspend (List<String>) -> Unit) {
        val ids = ui.value.selection.toList()
        clearSelection()
        viewModelScope.launch { block(ids) }
    }
}
