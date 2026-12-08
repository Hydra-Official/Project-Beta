package com.pulse.music.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.music.data.repository.CatalogRepository
import com.pulse.music.data.repository.HomeFeed
import com.pulse.music.data.repository.LibraryRepository
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.UserPlaylist
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val selectedGenre: String = "All",
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val feed: HomeFeed = HomeFeed(),
    val recentlyPlayed: List<Track> = emptyList(),
    val likedCount: Int = 0,
    val localTrackCount: Int = 0,
    val userPlaylists: List<UserPlaylist> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val selectedGenre = MutableStateFlow("All")
    private val isLoading = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val feed = MutableStateFlow(HomeFeed())
    private var feedJob: Job? = null

    private val feedState = combine(selectedGenre, isLoading, errorMessage, feed) { genre, loading, err, homeFeed ->
        FeedSnapshot(genre, loading, err, homeFeed)
    }

    private val libraryState = combine(
        libraryRepository.observeRecentlyPlayed(limit = 12),
        libraryRepository.observeLikedTrackIds(),
        libraryRepository.localTracks,
        libraryRepository.observePlaylists(),
    ) { recent, likedIds, local, playlists ->
        LibrarySnapshot(recent, likedIds.size, local.size, playlists)
    }

    val uiState: StateFlow<HomeUiState> = combine(feedState, libraryState) { f, l ->
        HomeUiState(
            selectedGenre = f.genre,
            isLoading = f.isLoading,
            errorMessage = f.errorMessage,
            feed = f.feed,
            recentlyPlayed = l.recentlyPlayed,
            likedCount = l.likedCount,
            localTrackCount = l.localCount,
            userPlaylists = l.playlists,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        refresh()
    }

    fun selectGenre(genre: String) {
        if (selectedGenre.value == genre && feed.value.trendingTracks.isNotEmpty()) return
        selectedGenre.value = genre
        loadFeed(genre)
    }

    fun refresh() {
        viewModelScope.launch { libraryRepository.refreshLocalTracks() }
        loadFeed(selectedGenre.value)
    }

    private fun loadFeed(genre: String) {
        feedJob?.cancel()
        feedJob = viewModelScope.launch {
            isLoading.value = true
            errorMessage.value = null
            catalogRepository.getHomeFeed(genre = genre.takeUnless { it == "All" })
                .onSuccess { result ->
                    feed.value = result
                    isLoading.value = false
                }
                .onFailure { throwable ->
                    errorMessage.value = throwable.localizedMessage ?: "Couldn't load streaming catalog"
                    isLoading.value = false
                }
        }
    }

    private data class FeedSnapshot(
        val genre: String,
        val isLoading: Boolean,
        val errorMessage: String?,
        val feed: HomeFeed,
    )

    private data class LibrarySnapshot(
        val recentlyPlayed: List<Track>,
        val likedCount: Int,
        val localCount: Int,
        val playlists: List<UserPlaylist>,
    )

    companion object {
        val GENRES = listOf(
            "All",
            "Electronic",
            "Hip-Hop/Rap",
            "Pop",
            "Rock",
            "Alternative",
            "Lo-Fi",
            "Jazz",
        )
    }
}
