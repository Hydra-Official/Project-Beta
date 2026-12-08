package com.pulse.music.data.repository

import com.pulse.music.data.catalog.CatalogApi
import com.pulse.music.data.catalog.CatalogArtist
import com.pulse.music.data.catalog.CatalogCollection
import com.pulse.music.data.catalog.CatalogTrack
import com.pulse.music.data.catalog.OnlineCatalog
import com.pulse.music.domain.model.Album
import com.pulse.music.domain.model.Artist
import com.pulse.music.domain.model.Track
import kotlinx.coroutines.CancellationException
import java.io.IOException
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

data class CollectionDetails(val album: Album, val tracks: List<Track>)

data class ArtistDetails(val artist: Artist, val topTracks: List<Track>, val releases: List<Album>)

interface CatalogRepository {
    suspend fun getHomeFeed(genre: String? = null): Result<HomeFeed>
    suspend fun search(query: String): SearchResults
    fun searchLocal(query: String): List<Track> = emptyList()
    suspend fun getCollectionDetails(collectionId: String): Result<CollectionDetails>
    suspend fun getArtistDetails(artistId: String): Result<ArtistDetails>
}

@Singleton
class DefaultCatalogRepository @Inject constructor(
    private val online: OnlineCatalog,
    private val libraryRepository: LibraryRepository,
) : CatalogRepository {

    override suspend fun getHomeFeed(genre: String?): Result<HomeFeed> = catalogRequest {
        val page = api().home(genre)
        HomeFeed(
            trendingTracks = page.tracks.mapNotNull(CatalogTrack::toTrack),
            trendingAlbums = page.albums.map(CatalogCollection::toAlbum),
            featuredPlaylists = page.playlists.map(CatalogCollection::toAlbum),
        )
    }

    override fun searchLocal(query: String): List<Track> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return libraryRepository.localTracks.value.filter { track ->
            track.title.contains(trimmed, ignoreCase = true) ||
                track.artistName.contains(trimmed, ignoreCase = true) ||
                track.albumTitle?.contains(trimmed, ignoreCase = true) == true
        }
    }

    override suspend fun search(query: String): SearchResults {
        val normalized = query.trim().replace(WHITESPACE, " ").take(160)
        if (normalized.isBlank()) return SearchResults()
        val local = searchLocal(normalized)
        if (normalized.length < 2) return SearchResults(localTracks = local)
        return catalogRequest {
            val page = api().search(normalized)
            SearchResults(
                tracks = page.tracks.mapNotNull(CatalogTrack::toTrack),
                artists = page.artists.map(CatalogArtist::toArtist),
                albums = page.collections.map(CatalogCollection::toAlbum),
                localTracks = local,
            )
        }.getOrElse { SearchResults(localTracks = local, onlineError = ONLINE_UNAVAILABLE) }
    }

    override suspend fun getCollectionDetails(collectionId: String): Result<CollectionDetails> = catalogRequest {
        val details = api().collection(collectionId)
        val tracks = details.tracks.mapNotNull(CatalogTrack::toTrack)
        CollectionDetails(details.collection.toAlbum().copy(trackCount = tracks.size), tracks)
    }

    override suspend fun getArtistDetails(artistId: String): Result<ArtistDetails> = catalogRequest {
        val details = api().artist(artistId)
        ArtistDetails(
            artist = details.artist.toArtist(),
            topTracks = details.tracks.mapNotNull(CatalogTrack::toTrack),
            releases = details.collections.map(CatalogCollection::toAlbum),
        )
    }

    private fun api(): CatalogApi = online.api ?: throw IOException(ONLINE_UNAVAILABLE)

    private companion object {
        private const val ONLINE_UNAVAILABLE = "The online catalog is unavailable"
        private val WHITESPACE = Regex("\\s+")
    }
}

private inline fun <T> catalogRequest(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (canceled: CancellationException) {
    throw canceled
} catch (_: Exception) {
    Result.failure(IOException("The online catalog is unavailable"))
}
