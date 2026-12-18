package com.rajdeepbiswas.quire.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.common.Clock
import com.rajdeepbiswas.quire.core.common.Ids
import com.rajdeepbiswas.quire.core.data.repository.NoteRepository
import com.rajdeepbiswas.quire.core.data.repository.SearchRepository
import com.rajdeepbiswas.quire.core.model.Note
import com.rajdeepbiswas.quire.core.model.NoteBlock
import com.rajdeepbiswas.quire.core.model.SearchResult
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotesUiState(
    val loading: Boolean = true,
    val query: String = "",
    val pinned: List<Note> = emptyList(),
    val others: List<Note> = emptyList(),
    val nowMillis: Long = 0L,
)

@HiltViewModel
class NotesViewModel @Inject constructor(private val notes: NoteRepository, private val clock: Clock) : ViewModel() {
    private val query = MutableStateFlow("")
    val state: StateFlow<NotesUiState> = combine(notes.observeAll(), query) { all, q ->
        val filtered = if (q.isBlank()) all else all.filter { n -> n.title.contains(q, true) || n.blocks.any { it.text.contains(q, true) } }
        NotesUiState(false, q, filtered.filter { it.pinned }, filtered.filterNot { it.pinned }, clock.nowMillis())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    private val _created = Channel<String>(Channel.BUFFERED)
    val created = _created.receiveAsFlow()

    fun setQuery(q: String) { query.value = q }
    fun create() = viewModelScope.launch { _created.send(notes.create(blocks = listOf(NoteBlock(Ids.newId(), NoteBlock.Type.Paragraph)))) }
    fun togglePin(n: Note) = viewModelScope.launch { notes.setPinned(n.id, !n.pinned) }
    fun delete(n: Note) = viewModelScope.launch { notes.delete(n.id) }
    fun restore(id: String) = viewModelScope.launch { notes.restore(id) }
}

data class NoteEditorUiState(
    val loading: Boolean = true,
    val missing: Boolean = false,
    val title: String = "",
    val blocks: List<NoteBlock> = emptyList(),
    val pinned: Boolean = false,
    val saved: Boolean = true,
    val mentionResults: List<SearchResult> = emptyList(),
)

@HiltViewModel(assistedFactory = NoteEditorViewModel.Factory::class)
class NoteEditorViewModel @AssistedInject constructor(
    @Assisted private val id: String,
    private val notes: NoteRepository,
    private val search: SearchRepository,
    @com.rajdeepbiswas.quire.core.common.ApplicationScope private val appScope: kotlinx.coroutines.CoroutineScope,
) : ViewModel() {
    @AssistedFactory
    interface Factory {
        fun create(id: String): NoteEditorViewModel
    }

    private val _state = MutableStateFlow(NoteEditorUiState())
    val state: StateFlow<NoteEditorUiState> = _state.asStateFlow()
    private var saveJob: Job? = null
    @Volatile private var deleted = false

    init {
        viewModelScope.launch {
            val note = notes.observe(id).first()
            _state.value = if (note == null) {
                NoteEditorUiState(loading = false, missing = true)
            } else {
                NoteEditorUiState(
                    loading = false, title = note.title, pinned = note.pinned,
                    blocks = note.blocks.ifEmpty { listOf(NoteBlock(Ids.newId(), NoteBlock.Type.Paragraph)) },
                )
            }
        }
    }

    fun setTitle(t: String) = edit { it.copy(title = t) }
    fun setBlocks(b: List<NoteBlock>) = edit { it.copy(blocks = b.ifEmpty { listOf(NoteBlock(Ids.newId(), NoteBlock.Type.Paragraph)) }) }
    fun togglePin() = viewModelScope.launch {
        val p = !_state.value.pinned
        _state.update { it.copy(pinned = p) }
        notes.setPinned(id, p)
    }
    fun delete() {
        deleted = true
        saveJob?.cancel()
        appScope.launch { notes.delete(id) }
    }

    fun searchMentions(q: String) = viewModelScope.launch {
        val r = (if (q.trim().length < 2) search.suggestions() else search.search(q)).filter { it.kind == SearchResult.Kind.Task || it.kind == SearchResult.Kind.Event }
        _state.update { it.copy(mentionResults = r.take(20)) }
    }

    private fun edit(change: (NoteEditorUiState) -> NoteEditorUiState) {
        if (deleted) return
        _state.update { change(it).copy(saved = false) }
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(700)
            flush()
        }
    }

    private suspend fun flush() {
        if (deleted) return
        val s = _state.value
        notes.save(id, s.title, s.blocks)
        _state.update { it.copy(saved = true) }
    }

    override fun onCleared() {
        // Persist any pending edit even if the screen closes within the debounce window.
        if (!deleted && !_state.value.saved && !_state.value.missing) {
            val s = _state.value
            appScope.launch { notes.save(id, s.title, s.blocks) }
        }
    }

}
