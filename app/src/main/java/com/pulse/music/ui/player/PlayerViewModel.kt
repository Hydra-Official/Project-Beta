package com.pulse.music.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.music.data.repository.LibraryRepository
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.UserPlaylist
import com.pulse.music.playback.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playbackController: PlaybackController,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    val playbackState: StateFlow<PlaybackState> = playbackController.playbackState

    val likedTrackIds: StateFlow<Set<String>> = libraryRepository.observeLikedTrackIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val playlists: StateFlow<List<UserPlaylist>> = libraryRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        val index = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.playTrack(track = track, queue = queue, startIndex = index)
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        playbackController.playQueue(tracks = tracks, startIndex = startIndex, shuffle = shuffle)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()
    fun clearError() = playbackController.clearError()

    fun playNext(track: Track) {
        playbackController.playNext(track)
        _messages.tryEmit("Playing next: ${track.title}")
    }

    fun addToQueue(track: Track) {
        playbackController.addToQueue(track)
        _messages.tryEmit("Added to queue: ${track.title}")
    }

    fun jumpToQueueIndex(index: Int) = playbackController.jumpToQueueIndex(index)
    fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)
    fun moveQueueItem(from: Int, to: Int) = playbackController.moveQueueItem(from, to)

    fun toggleLike(track: Track) {
        viewModelScope.launch {
            val nowLiked = libraryRepository.toggleLike(track)
            _messages.tryEmit(if (nowLiked) "Saved to Liked Songs" else "Removed from Liked Songs")
        }
    }

    fun addTrackToPlaylist(playlist: UserPlaylist, track: Track) {
        viewModelScope.launch {
            libraryRepository.addTrackToPlaylist(playlist.id, track)
            _messages.tryEmit("Added to ${playlist.name}")
        }
    }

    fun createPlaylistAndAddTrack(name: String, description: String, track: Track) {
        viewModelScope.launch {
            val id = libraryRepository.createPlaylist(name, description)
            libraryRepository.addTrackToPlaylist(id, track)
            _messages.tryEmit("Created \"$name\" and added track")
        }
    }

    fun refreshLocalAudio() {
        viewModelScope.launch {
            libraryRepository.refreshLocalTracks()
        }
    }
}
