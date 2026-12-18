package com.rajdeepbiswas.quire.feature.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.ApplicationScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.data.repository.NoteRepository
import com.rajdeepbiswas.quire.core.data.repository.TaskRepository
import com.rajdeepbiswas.quire.core.model.DeliveryMode
import com.rajdeepbiswas.quire.core.model.Note
import com.rajdeepbiswas.quire.core.model.Tag
import com.rajdeepbiswas.quire.core.model.TaskDetail
import com.rajdeepbiswas.quire.core.model.TaskList
import com.rajdeepbiswas.quire.core.model.TaskPriority
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class TaskDetailUiState(
    val loading: Boolean = true,
    val detail: TaskDetail? = null,
    val lists: List<TaskList> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val backlinks: List<Note> = emptyList(),
    val today: LocalDate = LocalDate.ofEpochDay(0L),
    val nowMillis: Long = 0L,
)

@HiltViewModel(assistedFactory = TaskDetailViewModel.Factory::class)
class TaskDetailViewModel @AssistedInject constructor(
    @Assisted private val id: String,
    private val tasks: TaskRepository,
    notes: NoteRepository,
    private val clock: Clock,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(id: String): TaskDetailViewModel
    }

    val state: StateFlow<TaskDetailUiState> = combine(
        tasks.observeDetail(id), tasks.observeLists(), tasks.observeTags(), notes.observeBacklinks(id), notes.observeAll(),
    ) { d, lists, tags, linkIds, allNotes ->
        TaskDetailUiState(false, d, lists, tags, allNotes.filter { it.id in linkIds }, clock.today(), clock.nowMillis())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskDetailUiState())

    private fun go(block: suspend () -> Unit) { appScope.launch { block() } }

    fun setDone(done: Boolean) = go { tasks.setDone(id, done) }
    fun rename(title: String) = go { if (title.isNotBlank()) tasks.rename(id, title) }
    fun setNotes(text: String) = go { tasks.setNotes(id, text) }
    fun setDate(date: LocalDate?) = go { tasks.setDue(id, date, if (date == null) null else state.value.detail?.task?.dueTime) }
    fun setTime(time: LocalTime?) = go {
        val date = state.value.detail?.task?.dueDate ?: clock.today()
        tasks.setDue(id, date, time)
    }
    fun setReminders(offsets: List<Int>, mode: DeliveryMode?) = go {
        tasks.setReminders(id, offsets)
        tasks.setDeliveryMode(id, if (offsets.isEmpty()) null else mode)
        if (offsets.isNotEmpty() && state.value.detail?.task?.dueDate == null) tasks.setDue(id, clock.today(), null)
    }
    fun setRepeat(rule: String?) = go { tasks.setRecurrence(id, rule) }
    fun setPriority(p: TaskPriority) = go { tasks.setPriority(id, p) }
    fun setList(listId: String?) = go { tasks.setList(id, listId) }
    fun createList(name: String) = go { tasks.setList(id, tasks.createList(name)) }
    fun toggleTag(tagId: String, on: Boolean) = go { tasks.setTag(id, tagId, on) }
    fun createTag(name: String) = go { tasks.setTag(id, tasks.createTag(name), true) }
    fun addSubtask(title: String) = go { tasks.addSubtask(id, title) }
    fun setSubtaskDone(subId: String, done: Boolean) = go { tasks.setSubtaskDone(subId, done) }
    fun renameSubtask(subId: String, title: String) = go { tasks.renameSubtask(subId, title) }
    fun deleteSubtask(subId: String) = go { tasks.deleteSubtask(subId) }
    fun duplicate(onDone: (String) -> Unit) = go { tasks.duplicate(id)?.let(onDone) }
    fun delete() = go { tasks.delete(id) }
}
