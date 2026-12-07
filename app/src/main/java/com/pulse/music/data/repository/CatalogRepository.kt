package com.pulse.music.data.repository

import com.pulse.music.data.local.mediastore.LocalAudioSource
import com.pulse.music.data.remote.AudiusApiService
import com.pulse.music.data.remote.AudiusMapper.toDomainOrNull
import com.pulse.music.domain.model.Album
import com.pulse.music.domain.model.Artist
import com.pulse.music.domain.model.Track
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import javax.inject.Inject
import javax.inject.Singleton

data class HomeFeed(
    val trendingTracks: List<Track> = emptyList(),
    val trendingAlbums: List<Album> = emptyList(),
    val featuredPlaylists: List<Album> = emptyList(),
)

data class SearchResults(
    val tracks: List<Track> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val localTracks: List<Track> = emptyList(),
    val onlineError: String? = null,
)

data class CollectionDetails(
    val album: Album,
    val tracks: List<Track>,
)

data class ArtistDetails(
    val artist: Artist,
    val topTracks: List<Track>,
    val releases: List<Album>,
)

interface CatalogRepository {
    suspend fun getHomeFeed(genre: String? = null): Result<HomeFeed>
    suspend fun search(query: String): SearchResults
    suspend fun getCollectionDetails(collectionId: String): Result<CollectionDetails>
    suspend fun getArtistDetails(artistId: String): Result<ArtistDetails>
}

@Singleton
class DefaultCatalogRepository @Inject constructor(
    private val api: AudiusApiService,
    private val localAudioSource: LocalAudioSource,
) : CatalogRepository {

    override suspend fun getHomeFeed(genre: String?): Result<HomeFeed> = runCatching {
        coroutineScope {
            val tracksDeferred = async {
                api.getTrendingTracks(genre = genre?.takeIf { it.isNotBlank() && it != "All" }, limit = 25)
                    .data
                    .mapNotNull { it.toDomainOrNull() }
            }
            val albumsDeferred = async {
                runCatching {
                    api.getTrendingPlaylists(type = "album", limit = 15)
                        .data
                        .mapNotNull { it.toDomainOrNull() }
                }.getOrDefault(emptyList())
            }
            val playlistsDeferred = async {
                runCatching {
                    api.getTrendingPlaylists(type = "playlist", limit = 15)
                        .data
                        .mapNotNull { it.toDomainOrNull() }
                }.getOrDefault(emptyList())
            }

            HomeFeed(
                trendingTracks = tracksDeferred.await(),
                trendingAlbums = albumsDeferred.await(),
                featuredPlaylists = playlistsDeferred.await(),
            )
        }
    }

    override suspend fun search(query: String): SearchResults {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return SearchResults()

        return coroutineScope {
            val localDeferred = async {
                localAudioSource.scanTracks().filter { track ->
                    track.title.contains(trimmed, ignoreCase = true) ||
                        track.artistName.contains(trimmed, ignoreCase = true) ||
                        (track.albumTitle?.contains(trimmed, ignoreCase = true) == true)
                }
            }
            val tracksDeferred = async {
                runCatching {
                    api.searchTracks(query = trimmed, limit = 25)
                        .data
                        .mapNotNull { it.toDomainOrNull() }
                }
            }
            val usersDeferred = async {
                runCatching {
                    api.searchUsers(query = trimmed, limit = 15)
                        .data
                        .mapNotNull { it.toDomainOrNull() }
                }
            }
            val playlistsDeferred = async {
                runCatching {
                    api.searchPlaylists(query = trimmed, limit = 15)
                        .data
                        .mapNotNull { it.toDomainOrNull() }
                }
            }

            val tracksResult = tracksDeferred.await()
            val usersResult = usersDeferred.await()
            val playlistsResult = playlistsDeferred.await()
            val firstError = tracksResult.exceptionOrNull()
                ?: usersResult.exceptionOrNull()
                ?: playlistsResult.exceptionOrNull()

            SearchResults(
                tracks = tracksResult.getOrDefault(emptyList()),
                artists = usersResult.getOrDefault(emptyList()),
                albums = playlistsResult.getOrDefault(emptyList()),
                localTracks = localDeferred.await(),
                onlineError = if (
                    tracksResult.isFailure && usersResult.isFailure && playlistsResult.isFailure
                ) {
                    firstError?.localizedMessage ?: "Unable to reach Audius catalog"
                } else {
                    null
                },
            )
        }
    }

    override suspend fun getCollectionDetails(collectionId: String): Result<CollectionDetails> =
        runCatching {
            coroutineScope {
                val metaDeferred = async {
                    api.getPlaylist(collectionId).data.firstOrNull()?.toDomainOrNull()
                }
                val tracksDeferred = async {
                    api.getPlaylistTracks(collectionId).data
                }

                val meta = metaDeferred.await()
                val rawTracks = tracksDeferred.await()
                val resolvedTitle = meta?.title ?: "Collection"
                val tracks = rawTracks.mapNotNull { dto ->
                    dto.toDomainOrNull(albumTitle = resolvedTitle, albumId = collectionId)?.let { track ->
                        if (track.artworkUrl.isNullOrBlank()) {
                            track.copy(artworkUrl = meta?.artworkUrl)
                        } else {
                            track
                        }
                    }
                }
                val album = meta ?: Album(
                    id = collectionId,
                    title = resolvedTitle,
                    artistName = tracks.firstOrNull()?.artistName ?: "Audius Creator",
                    artistId = tracks.firstOrNull()?.artistId,
                    artworkUrl = tracks.firstOrNull()?.artworkUrl,
                    trackCount = tracks.size,
                    isAlbum = false,
                )
                CollectionDetails(
                    album = album.copy(trackCount = tracks.size),
                    tracks = tracks,
                )
            }
        }

    override suspend fun getArtistDetails(artistId: String): Result<ArtistDetails> = runCatching {
        coroutineScope {
            val userDeferred = async {
                api.getUser(artistId).data.toDomainOrNull()
                    ?: error("Artist not found")
            }
            val tracksDeferred = async {
                runCatching {
                    api.getUserTracks(artistId, limit = 30)
                        .data
                        .mapNotNull { it.toDomainOrNull() }
                }.getOrDefault(emptyList())
            }
            val albumsDeferred = async {
                runCatching {
                    api.getUserAlbums(artistId, limit = 15)
                        .data
                        .mapNotNull { it.toDomainOrNull() }
                }.getOrDefault(emptyList())
            }
            val playlistsDeferred = async {
                runCatching {
                    api.getUserPlaylists(artistId, limit = 15)
                        .data
                        .mapNotNull { it.toDomainOrNull() }
                }.getOrDefault(emptyList())
            }

            val artist = userDeferred.await()
            val releases = (albumsDeferred.await() + playlistsDeferred.await())
                .distinctBy { it.id }
            ArtistDetails(
                artist = artist,
                topTracks = tracksDeferred.await(),
                releases = releases,
            )
        }
    }
}
