package com.pulse.music.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.music.data.repository.CatalogRepository
import com.pulse.music.data.repository.SearchResults
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class SearchFilter(val label: String) {
    ALL("All"),
    TRACKS("Tracks"),
    ARTISTS("Artists"),
    ALBUMS("Albums & Playlists"),
    LOCAL("On Device"),
}

data class SearchUiState(
    val query: String = "",
    val selectedFilter: SearchFilter = SearchFilter.ALL,
    val isSearching: Boolean = false,
    val results: SearchResults = SearchResults(),
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(SearchFilter.ALL)

    private val searchOutputFlow = queryFlow
        .debounce(350L)
        .distinctUntilChanged()
        .flatMapLatest { rawQuery ->
            val trimmed = rawQuery.trim()
            if (trimmed.isEmpty()) {
                flow { emit(SearchExecution(isSearching = false, results = SearchResults())) }
            } else {
                flow {
                    emit(SearchExecution(isSearching = true, results = SearchResults()))
                    val result = catalogRepository.search(trimmed)
                    emit(SearchExecution(isSearching = false, results = result))
                }
            }
        }

    val uiState: StateFlow<SearchUiState> = combine(
        queryFlow,
        filterFlow,
        searchOutputFlow,
    ) { query, filter, output ->
        SearchUiState(
            query = query,
            selectedFilter = filter,
            isSearching = output.isSearching && query.isNotBlank(),
            results = if (query.isBlank()) SearchResults() else output.results,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState(),
    )

    fun onQueryChange(newQuery: String) {
        queryFlow.value = newQuery
    }

    fun selectFilter(filter: SearchFilter) {
        filterFlow.value = filter
    }

    fun clearQuery() {
        queryFlow.value = ""
    }

    private data class SearchExecution(
        val isSearching: Boolean,
        val results: SearchResults,
    )

    companion object {
        val BROWSE_GENRES = listOf(
            "Electronic",
            "Hip-Hop/Rap",
            "Lo-Fi",
            "Pop",
            "Rock",
            "R&B/Soul",
            "Ambient",
            "Jazz",
        )
    }
}
