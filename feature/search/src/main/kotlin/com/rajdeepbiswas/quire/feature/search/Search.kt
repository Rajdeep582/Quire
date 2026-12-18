package com.rajdeepbiswas.quire.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.rajdeepbiswas.quire.core.data.repository.DiaryRepository
import com.rajdeepbiswas.quire.core.data.repository.PreferencesRepository
import com.rajdeepbiswas.quire.core.data.repository.SearchRepository
import com.rajdeepbiswas.quire.core.designsystem.component.EmptyState
import com.rajdeepbiswas.quire.core.designsystem.component.QuireIconButton
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTextField
import com.rajdeepbiswas.quire.core.designsystem.component.QuireTopBar
import com.rajdeepbiswas.quire.core.designsystem.component.SectionHeader
import com.rajdeepbiswas.quire.core.designsystem.component.SettingRow
import com.rajdeepbiswas.quire.core.designsystem.icon.QuireIcons
import com.rajdeepbiswas.quire.core.designsystem.theme.QuireTheme
import com.rajdeepbiswas.quire.core.model.SearchResult
import com.rajdeepbiswas.quire.core.navigation.DiaryEntryKey
import com.rajdeepbiswas.quire.core.navigation.EntryProviderInstaller
import com.rajdeepbiswas.quire.core.navigation.EventDetailKey
import com.rajdeepbiswas.quire.core.navigation.LocalNavigator
import com.rajdeepbiswas.quire.core.navigation.NoteEditorKey
import com.rajdeepbiswas.quire.core.navigation.SearchKey
import com.rajdeepbiswas.quire.core.navigation.TaskDetailKey
import com.rajdeepbiswas.quire.core.ui.Format
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Module
@InstallIn(SingletonComponent::class)
object SearchEntries {
    @Provides
    @IntoSet
    fun entries(): EntryProviderInstaller = EntryProviderInstaller { scope -> with(scope) { entry<SearchKey> { SearchRoute() } } }
}

data class SearchUiState(val query: String = "", val results: List<SearchResult> = emptyList(), val recent: List<String> = emptyList(), val searched: Boolean = false)

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val search: SearchRepository,
    private val diary: DiaryRepository,
    private val prefs: PreferencesRepository,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val results = query.debounce(200).mapLatest { q ->
        if (q.trim().length < 2) null else {
            // Diary is only searched while unlocked, in memory (never indexed at rest).
            val d = diary.search(q.trim()).map { SearchResult(SearchResult.Kind.Diary, it.id, it.title.ifBlank { Format.fullDate(it.date) }, it.body.take(80)) }
            search.search(q) + d
        }
    }
    val state: StateFlow<SearchUiState> = combine(query, results, prefs.preferences) { q, r, p ->
        SearchUiState(q, r.orEmpty(), p.recentSearches, r != null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun setQuery(q: String) { query.value = q }
    fun remember() = viewModelScope.launch { if (query.value.trim().length >= 2) prefs.addRecentSearch(query.value.trim()) }
    fun clearRecent() = viewModelScope.launch { prefs.clearRecentSearches() }
}

@Composable
fun SearchRoute(viewModel: SearchViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxSize().background(QuireTheme.colors.background).imePadding()) {
        QuireTopBar("Search", navigation = { QuireIconButton(QuireIcons.Back, "Back", navigator::back) })
        QuireTextField(
            state.query, viewModel::setQuery, Modifier.fillMaxWidth().padding(horizontal = QuireTheme.spacing.screen).focusRequester(focus),
            placeholder = "Search tasks, events and notes", leadingIcon = QuireIcons.Search, onImeAction = viewModel::remember,
        )
        when {
            state.query.isBlank() && state.recent.isNotEmpty() -> LazyColumn {
                item { SectionHeader("Recent") }
                items(state.recent) { r -> SettingRow(r, icon = QuireIcons.Clock, onClick = { viewModel.setQuery(r) }) }
                item { SettingRow("Clear recent searches", icon = QuireIcons.Close, onClick = viewModel::clearRecent) }
            }
            state.query.isBlank() -> EmptyState(QuireIcons.Search, "Search everything", "Tasks, events, notes and diary entries.")
            state.searched && state.results.isEmpty() -> EmptyState(QuireIcons.Search, "No results", "Try a different word.")
            else -> LazyColumn {
                SearchResult.Kind.entries.forEach { kind ->
                    val group = state.results.filter { it.kind == kind }
                    if (group.isNotEmpty()) {
                        val header = when (kind) {
                            SearchResult.Kind.Task -> "Tasks"
                            SearchResult.Kind.Event -> "Events"
                            SearchResult.Kind.Note -> "Notes"
                            SearchResult.Kind.Diary -> "Diaries"
                        }
                        item(key = "h$kind") { SectionHeader(header, count = group.size) }
                        items(group, key = { "${it.kind}${it.id}" }) { r ->
                            SettingRow(
                                r.title, subtitle = r.subtitle,
                                icon = when (kind) {
                                    SearchResult.Kind.Task -> QuireIcons.Tasks
                                    SearchResult.Kind.Event -> QuireIcons.Calendar
                                    SearchResult.Kind.Note -> QuireIcons.Notes
                                    SearchResult.Kind.Diary -> QuireIcons.Diary
                                },
                                onClick = {
                                    viewModel.remember()
                                    navigator.navigate(
                                        when (kind) {
                                            SearchResult.Kind.Task -> TaskDetailKey(r.id)
                                            SearchResult.Kind.Event -> EventDetailKey(r.id)
                                            SearchResult.Kind.Note -> NoteEditorKey(r.id)
                                            SearchResult.Kind.Diary -> DiaryEntryKey(id = r.id, edit = false)
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(48.dp)) }
            }
        }
    }
}
