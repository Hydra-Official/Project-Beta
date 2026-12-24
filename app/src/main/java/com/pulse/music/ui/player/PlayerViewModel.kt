package com.pulse.music.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.music.data.remote.ArtworkEnricher
import com.pulse.music.data.repository.LibraryRepository
import com.pulse.music.data.repository.LyricsRepository
import com.pulse.music.domain.model.LyricsUiState
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.UserPlaylist
import com.pulse.music.playback.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playbackController: PlaybackController,
    private val libraryRepository: LibraryRepository,
    private val lyricsRepository: LyricsRepository,
    private val artworkEnricher: ArtworkEnricher,
) : ViewModel() {

    val jam = playbackController.jam
    fun joinJam(code: String) = playbackController.joinJam(code)

    val playbackState: StateFlow<PlaybackState> = playbackController.playbackState

    val likedTrackIds: StateFlow<Set<String>> = libraryRepository.observeLikedTrackIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val playlists: StateFlow<List<UserPlaylist>> = libraryRepository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val lyricsRefreshTick = MutableStateFlow(0)

    val lyricsState: StateFlow<LyricsUiState> = combine(
        playbackState.map { it.currentTrack }.distinctUntilChanged { old, new -> old?.id == new?.id },
        lyricsRefreshTick,
    ) { track, tick -> track to tick }
        .flatMapLatest { (track, tick) ->
            if (track == null || track.isJam) {
                flow { emit(LyricsUiState.Idle) }
            } else {
                flow {
                    emit(LyricsUiState.Loading)
                    emit(lyricsRepository.getLyrics(track = track, forceRefresh = tick > 0))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LyricsUiState.Idle)

    val enrichedArtworkUrl: StateFlow<String?> = playbackState
        .map { it.currentTrack }
        .distinctUntilChanged { old, new -> old?.id == new?.id }
        .flatMapLatest { track ->
            flow {
                emit(null)
                if (track != null && !track.isJam) {
                    emit(artworkEnricher.resolveFallbackArtwork(track))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun retryLyrics() {
        lyricsRefreshTick.value += 1
    }

    fun playTrack(track: Track, queue: List<Track> = listOf(track)) {
        val index = queue.indexOfFirst { it === track }.takeIf { it >= 0 }
            ?: queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.playTrack(track = track, queue = queue, startIndex = index)
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        playbackController.playQueue(tracks = tracks, startIndex = startIndex, shuffle = shuffle)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun swipePrevious() = playbackController.skipPrevious(restartIfElapsed = false)
    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()
    fun clearError() = playbackController.clearError()

    fun playNext(track: Track) {
        if (jam.state.value.guest) {
            _messages.tryEmit("The host chooses songs during a Jam.")
            return
        }
        playbackController.playNext(track)
        if (track.isPlayable) _messages.tryEmit("Playing next: ${track.title}")
    }

    fun addToQueue(track: Track) {
        if (jam.state.value.guest) {
            _messages.tryEmit("The host chooses songs during a Jam.")
            return
        }
        playbackController.addToQueue(track)
        if (track.isPlayable) _messages.tryEmit("Added to queue: ${track.title}")
    }

    fun jumpToQueueIndex(index: Int) = playbackController.jumpToQueueIndex(index)
    fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)
    fun moveQueueItem(from: Int, to: Int) = playbackController.moveQueueItem(from, to)

    fun saveLiked(track: Track) {
        if (track.isJam) return
        viewModelScope.launch {
            _messages.tryEmit(if (libraryRepository.saveLiked(track)) "Saved to Liked Songs" else "Already in Liked Songs")
        }
    }

    fun toggleLike(track: Track) {
        if (track.isJam) {
            _messages.tryEmit("Jam audio is available only during the session.")
            return
        }
        viewModelScope.launch {
            val nowLiked = libraryRepository.toggleLike(track)
            _messages.tryEmit(if (nowLiked) "Saved to Liked Songs" else "Removed from Liked Songs")
        }
    }

    fun addTrackToPlaylist(playlist: UserPlaylist, track: Track) {
        if (track.isJam) return
        viewModelScope.launch {
            libraryRepository.addTrackToPlaylist(playlist.id, track)
            _messages.tryEmit("Added to ${playlist.name}")
        }
    }

    fun createPlaylistAndAddTrack(name: String, description: String, track: Track) {
        if (track.isJam) return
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
