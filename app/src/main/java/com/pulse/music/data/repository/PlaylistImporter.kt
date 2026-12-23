package com.pulse.music.data.repository

import com.pulse.music.data.catalog.CatalogApi
import com.pulse.music.data.catalog.ImportTrackMetadata
import com.pulse.music.data.catalog.OnlineCatalog
import com.pulse.music.data.catalog.PublicPlaylistReader
import com.pulse.music.data.catalog.SpotifyPlaylist
import com.pulse.music.data.catalog.SpotifyPlaylistLink
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

data class MatchedPlaylist(
    val name: String,
    val tracks: List<Track>,
    val unmatched: Int,
    val unsupported: Int,
    val inaccessible: Int?,
)

class PlaylistImportException(message: String) : IOException(message)

class PlaylistImporter internal constructor(
    private val online: OnlineCatalog,
    private val completePublicPlaylist: suspend (SpotifyPlaylist) -> SpotifyPlaylist,
) {
    @Inject constructor(online: OnlineCatalog, reader: PublicPlaylistReader) : this(online, reader::complete)

    suspend fun matchSpotifyPlaylist(link: String, onProgress: (Int, Int) -> Unit): MatchedPlaylist {
        val api = online.api ?: throw PlaylistImportException("Connect to the catalog bridge to import a playlist.")
        val playlist = try {
            readPlaylist(api, link.trim())
        } catch (canceled: CancellationException) {
            throw canceled
        } catch (error: PlaylistImportException) {
            throw error
        } catch (error: HttpException) {
            throw PlaylistImportException(
                when (error.code()) {
                    400, 422 -> "Paste a Spotify playlist link."
                    401 -> "Reconnect Spotify on the laptop and try again."
                    404 -> "Pulse couldn't open this playlist. Check that the link works without signing in."
                    429 -> "Spotify is busy. Try again in a moment."
                    else -> "Pulse couldn't read the playlist. Try again in a moment."
                },
            )
        } catch (_: IOException) {
            throw PlaylistImportException("Pulse couldn't reach the catalog bridge.")
        }
        if (playlist.tracks.isEmpty()) throw PlaylistImportException("This playlist has no available songs to import.")

        val matches = mutableListOf<Track>()
        val total = playlist.tracks.size
        var processed = 0
        onProgress(processed, total)
        try {
            for (batch in playlist.tracks.chunked(4)) {
                matches += coroutineScope {
                    batch.map { metadata -> async { matchSong(api, metadata) } }.awaitAll()
                }
                processed += batch.size
                onProgress(processed, total)
            }
        } catch (canceled: CancellationException) {
            throw canceled
        } catch (_: HttpException) {
            throw PlaylistImportException("The catalog couldn't finish matching songs. Try importing again.")
        } catch (_: IOException) {
            throw PlaylistImportException("The catalog connection dropped. Try importing again.")
        }

        return MatchedPlaylist(
            name = playlist.name,
            tracks = matches,
            unmatched = matches.count { !it.isPlayable },
            unsupported = (playlist.visibleItems - total).coerceAtLeast(0),
            inaccessible = playlist.totalItems?.let { (it - playlist.visibleItems).coerceAtLeast(0) },
        )
    }

    private suspend fun readPlaylist(api: CatalogApi, link: String): SpotifyPlaylist {
        val first = api.spotifyPlaylist(SpotifyPlaylistLink(link, 0))
        if (first.snapshot == null && first.nextOffset == null &&
            (first.totalItems == null || first.totalItems > first.visibleItems)
        ) {
            return completePublicPlaylist(first)
        }
        val tracks = first.tracks.toMutableList()
        var visible = first.visibleItems
        var page = first
        while (page.nextOffset != null) {
            val offset = requireNotNull(page.nextOffset)
            if (offset != visible || page.visibleItems <= 0) {
                throw PlaylistImportException("Spotify returned an incomplete page. Try again.")
            }
            val canonicalLink = first.playlistId?.let { "spotify:playlist:$it" } ?: link
            page = api.spotifyPlaylist(SpotifyPlaylistLink(canonicalLink, offset))
            if (page.snapshot != first.snapshot || page.totalItems != first.totalItems ||
                page.playlistId != first.playlistId || page.visibleItems <= 0
            ) {
                throw PlaylistImportException("The playlist changed during import. Try again.")
            }
            tracks += page.tracks
            visible += page.visibleItems
        }
        if (first.snapshot != null && visible != first.totalItems) {
            throw PlaylistImportException("Spotify returned an incomplete playlist. Try again.")
        }
        return first.copy(tracks = tracks, visibleItems = visible, nextOffset = null)
    }

    private suspend fun matchSong(api: CatalogApi, song: ImportTrackMetadata): Track {
        val result = try {
            api.matchTrack(song)
        } catch (error: Exception) {
            if (error !is IOException && (error !is HttpException || error.code() < 500)) throw error
            delay(600)
            api.matchTrack(song)
        }
        return result.track?.toTrack() ?: Track(
            id = "unmatched:${UUID.randomUUID()}",
            title = song.title,
            artistName = song.artist,
            durationMs = song.durationMs ?: 0,
            source = TrackSource.UNAVAILABLE,
            streamUrl = "",
        )
    }
}
