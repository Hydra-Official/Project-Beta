package com.pulse.music.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.music.data.local.SearchHistory
import com.pulse.music.data.repository.CatalogRepository
import com.pulse.music.data.repository.SearchResults
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

enum class SearchFilter(val label: String) {
    ALL("All"),
    TRACKS("Tracks"),
    LOCAL("On Device"),
    ARTISTS("Artists"),
    ALBUMS("Albums & Playlists"),
}

data class SearchUiState(
    val query: String = "",
    val selectedFilter: SearchFilter = SearchFilter.ALL,
    val isSearching: Boolean = false,
    val results: SearchResults = SearchResults(),
    val recentQueries: List<String> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val searchHistory: SearchHistory,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow(SearchFilter.ALL)

    private val searchOutput = queryFlow
        .map(String::trim)
        .distinctUntilChanged()
        .flatMapLatest { query ->
            flow {
                if (query.isEmpty()) {
                    emit(SearchExecution(query))
                } else {
                    emit(SearchExecution(
                        query = query,
                        isSearching = true,
                        results = SearchResults(localTracks = catalogRepository.searchLocal(query)),
                    ))
                    delay(300L)
                    val results = catalogRepository.search(query)
                    if (query == queryFlow.value.trim()) searchHistory.record(query)
                    emit(SearchExecution(query, results = results))
                }
            }
        }

    val uiState: StateFlow<SearchUiState> =
        combine(queryFlow, filterFlow, searchOutput, searchHistory.queries) { query, filter, output, recentQueries ->
            val current = output.takeIf { it.query == query.trim() }
            SearchUiState(
                query = query,
                selectedFilter = filter,
                isSearching = query.isNotBlank() && (current?.isSearching ?: true),
                results = current?.results ?: SearchResults(),
                recentQueries = recentQueries,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun onQueryChange(newQuery: String) {
        queryFlow.value = newQuery
    }

    fun selectFilter(filter: SearchFilter) {
        filterFlow.value = filter
    }

    fun clearQuery() {
        queryFlow.value = ""
    }

    fun removeRecentQuery(query: String) {
        searchHistory.remove(query)
    }

    private data class SearchExecution(
        val query: String,
        val isSearching: Boolean = false,
        val results: SearchResults = SearchResults(),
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
