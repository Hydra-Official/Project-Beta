package com.pulse.music.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.music.data.repository.LibraryRepository
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.UserPlaylist
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryFilter(val label: String) {
    ALL("All"),
    PLAYLISTS("Playlists"),
    LOCAL("On Device"),
}

data class LibraryUiState(
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val playlists: List<UserPlaylist> = emptyList(),
    val likedCount: Int = 0,
    val recentCount: Int = 0,
    val localTracks: List<Track> = emptyList(),
    val hasAudioPermission: Boolean = false,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val filterFlow = MutableStateFlow(LibraryFilter.ALL)
    private val permissionFlow = MutableStateFlow(libraryRepository.hasLocalAudioPermission())

    private val countsFlow = combine(
        libraryRepository.observeLikedTrackIds(),
        libraryRepository.observeRecentlyPlayed(limit = 30),
        libraryRepository.localTracks,
    ) { likedIds, recent, local ->
        Triple(likedIds.size, recent.size, local)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        filterFlow,
        permissionFlow,
        libraryRepository.observePlaylists(),
        countsFlow,
    ) { filter, hasPerm, playlists, (likedCount, recentCount, localTracks) ->
        LibraryUiState(
            selectedFilter = filter,
            playlists = playlists,
            likedCount = likedCount,
            recentCount = recentCount,
            localTracks = localTracks,
            hasAudioPermission = hasPerm,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(hasAudioPermission = libraryRepository.hasLocalAudioPermission()),
    )

    init {
        refreshLocalAudio()
    }

    fun selectFilter(filter: LibraryFilter) {
        filterFlow.value = filter
    }

    fun refreshLocalAudio() {
        permissionFlow.value = libraryRepository.hasLocalAudioPermission()
        viewModelScope.launch {
            libraryRepository.refreshLocalTracks()
        }
    }

    fun createPlaylist(name: String, description: String) {
        viewModelScope.launch {
            libraryRepository.createPlaylist(name, description)
        }
    }

    fun renamePlaylist(playlistId: Long, name: String, description: String) {
        viewModelScope.launch {
            libraryRepository.renamePlaylist(playlistId, name, description)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlistId)
        }
    }
}
