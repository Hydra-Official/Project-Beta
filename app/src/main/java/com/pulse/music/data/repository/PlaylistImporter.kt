package com.pulse.music.data.repository

import com.pulse.music.data.catalog.OnlineCatalog
import com.pulse.music.data.catalog.SpotifyPlaylistLink
import com.pulse.music.domain.model.Track
import kotlinx.coroutines.CancellationException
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
    val duplicates: Int,
    val inaccessible: Int?,
)

class PlaylistImportException(message: String) : IOException(message)

class PlaylistImporter @Inject constructor(private val online: OnlineCatalog) {

    suspend fun matchSpotifyPlaylist(link: String, onProgress: (Int, Int) -> Unit): MatchedPlaylist {
        val api = online.api ?: throw PlaylistImportException("Connect to the catalog bridge to import a playlist.")
        val playlist = try {
            api.spotifyPlaylist(SpotifyPlaylistLink(link.trim()))
        } catch (canceled: CancellationException) {
            throw canceled
        } catch (error: HttpException) {
            throw PlaylistImportException(
                when (error.code()) {
                    400, 422 -> "Paste a Spotify playlist link."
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
                    batch.map { metadata -> async { api.matchTrack(metadata).track?.toTrack() } }
                        .awaitAll().filterNotNull()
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

        val tracks = matches.distinctBy(Track::id)
        if (tracks.isEmpty()) throw PlaylistImportException("Pulse couldn't match any songs from this playlist.")
        return MatchedPlaylist(
            name = playlist.name,
            tracks = tracks,
            unmatched = total - matches.size,
            unsupported = (playlist.visibleItems - total).coerceAtLeast(0),
            duplicates = matches.size - tracks.size,
            inaccessible = playlist.totalItems?.let { (it - playlist.visibleItems).coerceAtLeast(0) },
        )
    }
}
