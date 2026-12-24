package com.pulse.music.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.pulse.music.data.repository.ArtistDetails
import com.pulse.music.data.repository.CatalogRepository
import com.pulse.music.data.repository.LibraryRepository
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.UserPlaylist
import com.pulse.music.ui.navigation.ArtistDetailRoute
import com.pulse.music.ui.navigation.CatalogCollectionRoute
import com.pulse.music.ui.navigation.UserPlaylistRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class CollectionHeaderStyle {
    ARTWORK,
    MOSAIC,
    LIKED,
    LOCAL,
    HISTORY,
}

data class CollectionUiState(
    val title: String = "",
    val subtitle: String = "",
    val description: String? = null,
    val artworkUrl: String? = null,
    val mosaicUrls: List<String> = emptyList(),
    val headerStyle: CollectionHeaderStyle = CollectionHeaderStyle.ARTWORK,
    val tracks: List<Track> = emptyList(),
    val missingTracks: List<Track> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isEditableUserPlaylist: Boolean = false,
    val playlistDeleted: Boolean = false,
    val needsAudioPermission: Boolean = false,
    val artistId: String? = null,
    val artistName: String? = null,
)

@HiltViewModel
class CatalogCollectionViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<CatalogCollectionRoute>()

    private val _uiState = MutableStateFlow(
        CollectionUiState(
            title = route.title.ifBlank { if (route.isAlbum) "Album" else "Playlist" },
            subtitle = if (route.isAlbum) "Album" else "Playlist",
            isLoading = true,
        ),
    )
    val uiState: StateFlow<CollectionUiState> = _uiState.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            catalogRepository.getCollectionDetails(route.collectionId)
                .onSuccess { details ->
                    val typeLabel = if (details.album.isAlbum) "Album" else "Playlist"
                    _uiState.value = CollectionUiState(
                        title = details.album.title,
                        subtitle = listOf(typeLabel, details.album.artistName, "${details.tracks.size} songs").filter(String::isNotBlank).joinToString(" • "),
                        description = details.album.description,
                        artworkUrl = details.album.artworkUrl,
                        headerStyle = CollectionHeaderStyle.ARTWORK,
                        tracks = details.tracks,
                        isLoading = false,
                        artistId = details.album.artistId,
                        artistName = details.album.artistName,
                    )
                }
                .onFailure { throwable ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = throwable.localizedMessage ?: "Failed to load collection",
                    )
                }
        }
    }
}

internal fun playlistContent(playlist: UserPlaylist?, tracks: List<Track>, deleted: Boolean = false): CollectionUiState {
    val (songs, unavailable) = tracks.partition(Track::isPlayable)
    return CollectionUiState(
        title = playlist?.name ?: "Playlist",
        subtitle = "Your playlist • ${songs.size} ${if (songs.size == 1) "song" else "songs"}",
        description = playlist?.description?.takeIf { it.isNotBlank() },
        mosaicUrls = playlist?.coverArtworkUrls.orEmpty(),
        headerStyle = CollectionHeaderStyle.MOSAIC,
        tracks = songs,
        missingTracks = unavailable.filter { it.id.startsWith("unmatched:") },
        isEditableUserPlaylist = true,
        playlistDeleted = deleted,
    )
}

@HiltViewModel
class UserPlaylistDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val libraryRepository: LibraryRepository,
    private val catalog: CatalogRepository,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<UserPlaylistRoute>()
    val playlistId: Long = route.playlistId

    private val deletedFlow = MutableStateFlow(false)

    val uiState: StateFlow<CollectionUiState> = combine(
        libraryRepository.observePlaylist(playlistId),
        libraryRepository.observePlaylistTracks(playlistId),
        deletedFlow,
    ) { playlist, tracks, deleted ->
        playlistContent(playlist, tracks, deleted)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CollectionUiState(isLoading = true, isEditableUserPlaylist = true),
    )

    private val _match = MutableStateFlow<MatchState?>(null)
    val match = _match.asStateFlow()

    fun showMissing() {
        if (match.value?.saving != true && uiState.value.missingTracks.isNotEmpty()) {
            _match.value = MatchState()
        }
    }

    fun openMatch(track: Track) {
        if (match.value?.saving == false && track in uiState.value.missingTracks) {
            _match.value = MatchState(track)
        }
    }

    fun closeMatch() {
        if (match.value?.saving != true) _match.value = null
    }

    suspend fun searchMatches(query: String) = catalog.search(query)

    fun chooseMatch(result: Track) {
        val state = match.value ?: return
        val missing = state.missing ?: return
        if (state.saving) return
        _match.value = state.copy(saving = true, error = false)
        viewModelScope.launch {
            try {
                libraryRepository.matchPlaylistTrack(playlistId, missing.id, result)
                // Wait for Room so the previous selection cannot flash back into the list.
                val updated = uiState.first { content -> content.missingTracks.none { it.id == missing.id } }
                _match.value = if (updated.missingTracks.isEmpty()) null else MatchState()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                _match.value = state.copy(error = true)
            }
        }
    }

    fun rename(name: String, description: String) {
        viewModelScope.launch {
            libraryRepository.renamePlaylist(playlistId, name, description)
        }
    }

    fun delete() {
        viewModelScope.launch {
            libraryRepository.deletePlaylist(playlistId)
            deletedFlow.value = true
        }
    }

    fun removeTrack(trackId: String) {
        viewModelScope.launch {
            libraryRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }
}

@HiltViewModel
class LikedSongsViewModel @Inject constructor(
    libraryRepository: LibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<CollectionUiState> = libraryRepository.observeLikedTracks()
        .combine(MutableStateFlow(Unit)) { tracks, _ ->
            CollectionUiState(
                title = "Liked Songs",
                subtitle = "${tracks.size} ${if (tracks.size == 1) "song" else "songs"} saved",
                headerStyle = CollectionHeaderStyle.LIKED,
                tracks = tracks,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CollectionUiState(
                title = "Liked Songs",
                headerStyle = CollectionHeaderStyle.LIKED,
                isLoading = true,
            ),
        )
}

@HiltViewModel
class LocalMusicViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val hasPermFlow = MutableStateFlow(libraryRepository.hasLocalAudioPermission())
    private val scanningFlow = MutableStateFlow(false)

    val uiState: StateFlow<CollectionUiState> = combine(
        libraryRepository.localTracks,
        hasPermFlow,
        scanningFlow,
    ) { tracks, hasPerm, scanning ->
        CollectionUiState(
            title = "On This Device",
            subtitle = if (hasPerm) {
                "${tracks.size} local ${if (tracks.size == 1) "audio file" else "audio files"}"
            } else {
                "Permission required to scan audio"
            },
            headerStyle = CollectionHeaderStyle.LOCAL,
            tracks = tracks,
            isLoading = scanning,
            needsAudioPermission = !hasPerm,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CollectionUiState(
            title = "On This Device",
            headerStyle = CollectionHeaderStyle.LOCAL,
            needsAudioPermission = !libraryRepository.hasLocalAudioPermission(),
        ),
    )

    init {
        rescan()
    }

    fun rescan() {
        hasPermFlow.value = libraryRepository.hasLocalAudioPermission()
        viewModelScope.launch {
            scanningFlow.value = true
            libraryRepository.refreshLocalTracks()
            scanningFlow.value = false
        }
    }
}

@HiltViewModel
class RecentlyPlayedViewModel @Inject constructor(
    libraryRepository: LibraryRepository,
) : ViewModel() {

    val uiState: StateFlow<CollectionUiState> = libraryRepository.observeRecentlyPlayed(limit = 30)
        .combine(MutableStateFlow(Unit)) { tracks, _ ->
            CollectionUiState(
                title = "Recently Played",
                subtitle = "${tracks.size} recent ${if (tracks.size == 1) "track" else "tracks"}",
                headerStyle = CollectionHeaderStyle.HISTORY,
                tracks = tracks,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CollectionUiState(
                title = "Recently Played",
                headerStyle = CollectionHeaderStyle.HISTORY,
            ),
        )
}

data class ArtistDetailUiState(
    val fallbackName: String = "",
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val details: ArtistDetails? = null,
)

@HiltViewModel
class ArtistDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<ArtistDetailRoute>()

    private val _uiState = MutableStateFlow(
        ArtistDetailUiState(fallbackName = route.artistName, isLoading = true),
    )
    val uiState: StateFlow<ArtistDetailUiState> = _uiState.asStateFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            catalogRepository.getArtistDetails(route.artistId)
                .onSuccess { details ->
                    _uiState.value = ArtistDetailUiState(
                        fallbackName = details.artist.name,
                        isLoading = false,
                        details = details,
                    )
                }
                .onFailure { throwable ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = throwable.localizedMessage ?: "Failed to load artist",
                    )
                }
        }
    }
}
