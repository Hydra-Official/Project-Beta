package com.pulse.music.data.catalog

import com.pulse.music.domain.model.Album
import com.pulse.music.domain.model.Artist
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.catalogTrackId
import com.pulse.music.domain.model.catalogTrackUri
import com.pulse.music.domain.model.isCatalogTrackId
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException

class OnlineCatalog(internal val api: CatalogApi?, private val baseUrl: HttpUrl?) {
    fun audioUrl(trackId: String): String {
        if (!isCatalogTrackId(trackId)) throw IOException("Invalid track reference")
        return baseUrl?.newBuilder()
            ?.addPathSegments("v1/catalog/tracks")
            ?.addPathSegment(trackId)
            ?.addPathSegment("stream")
            ?.build()?.toString()
            ?: throw IOException("The audio bridge is unavailable")
    }
}

interface CatalogApi {
    @GET("v1/catalog/search")
    suspend fun search(@Query("q") query: String): CatalogSearch

    @GET("v1/catalog/home")
    suspend fun home(@Query("genre") genre: String?): CatalogHome

    @GET("v1/catalog/collections/{id}")
    suspend fun collection(@Path("id") id: String): CatalogCollectionDetails

    @GET("v1/catalog/artists/{id}")
    suspend fun artist(@Path("id") id: String): CatalogArtistDetails

    @POST("v1/imports/spotify")
    suspend fun spotifyPlaylist(@Body request: SpotifyPlaylistLink): SpotifyPlaylist

    @POST("v1/catalog/match")
    suspend fun matchTrack(@Body track: ImportTrackMetadata): CatalogTrackMatch
}

@Serializable
data class SpotifyPlaylistLink(val link: String, val offset: Int)

@Serializable
data class SpotifyPlaylist(
    val name: String,
    val tracks: List<ImportTrackMetadata>,
    @SerialName("visible_items") val visibleItems: Int,
    @SerialName("total_items") val totalItems: Int? = null,
    @SerialName("next_offset") val nextOffset: Int? = null,
    @SerialName("playlist_id") val playlistId: String? = null,
    val snapshot: String? = null,
)

@Serializable
data class ImportTrackMetadata(
    val title: String,
    val artist: String,
    @SerialName("duration_ms") val durationMs: Long? = null,
)

@Serializable
data class CatalogTrackMatch(val track: CatalogTrack? = null)

@Serializable
data class CatalogSearch(
    val tracks: List<CatalogTrack> = emptyList(),
    val artists: List<CatalogArtist> = emptyList(),
    val collections: List<CatalogCollection> = emptyList(),
)

@Serializable
data class CatalogHome(
    val tracks: List<CatalogTrack> = emptyList(),
    val albums: List<CatalogCollection> = emptyList(),
    val playlists: List<CatalogCollection> = emptyList(),
)

@Serializable
data class CatalogCollectionDetails(val collection: CatalogCollection, val tracks: List<CatalogTrack> = emptyList())

@Serializable
data class CatalogArtistDetails(
    val artist: CatalogArtist,
    val tracks: List<CatalogTrack> = emptyList(),
    val collections: List<CatalogCollection> = emptyList(),
)

@Serializable
data class CatalogTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    @SerialName("artist_id") val artistId: String? = null,
    @SerialName("album_id") val albumId: String? = null,
    @SerialName("duration_seconds") val duration: Long? = null,
    @SerialName("artwork_url") val artwork: String? = null,
) {
    fun toTrack(): Track? {
        if (!isCatalogTrackId(id) || title.isBlank()) return null
        return Track(
            id = catalogTrackId(id),
            title = title,
            artistName = artist,
            artistId = artistId,
            albumTitle = album,
            albumId = albumId,
            durationMs = duration?.takeIf { it in 1..86_400L }?.times(1_000L) ?: 0L,
            artworkUrl = artwork,
            streamUrl = catalogTrackUri(id),
        )
    }
}

@Serializable
data class CatalogCollection(
    val id: String,
    val title: String,
    val artist: String? = null,
    val description: String? = null,
    @SerialName("artist_id") val artistId: String? = null,
    @SerialName("artwork_url") val artwork: String? = null,
    @SerialName("track_count") val trackCount: Int = 0,
    @SerialName("is_album") val isAlbum: Boolean = true,
) {
    fun toAlbum(): Album = Album(
        id = id,
        title = title,
        artistName = artist.orEmpty(),
        artistId = artistId,
        artworkUrl = artwork,
        description = description,
        trackCount = trackCount,
        isAlbum = isAlbum,
    )
}

@Serializable
data class CatalogArtist(
    val id: String,
    val name: String,
    val description: String? = null,
    @SerialName("artwork_url") val artwork: String? = null,
) {
    fun toArtist(): Artist = Artist(id = id, name = name, handle = "", bio = description, avatarUrl = artwork)
}
