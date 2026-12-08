package com.pulse.music.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.domain.model.storedStreamUrl

data class TrackMetadataSnapshot(
    val id: String,
    val title: String,
    val artistName: String,
    val artistId: String?,
    val albumTitle: String?,
    val albumId: String?,
    val durationMs: Long,
    val artworkUrl: String?,
    val streamUrl: String,
    val genre: String?,
    val playCount: Long,
    val sourceName: String,
)

object MediaItemMapper {

    const val EXTRA_SOURCE = "pulse.source"
    const val EXTRA_ARTIST_ID = "pulse.artist_id"
    const val EXTRA_ALBUM_ID = "pulse.album_id"
    const val EXTRA_DURATION_MS = "pulse.duration_ms"
    const val EXTRA_GENRE = "pulse.genre"
    const val EXTRA_PLAY_COUNT = "pulse.play_count"
    const val EXTRA_STREAM_URL = "pulse.stream_url"
    const val EXTRA_ARTWORK_URL = "pulse.artwork_url"

    fun Track.toSnapshot(): TrackMetadataSnapshot = TrackMetadataSnapshot(
        id = id,
        title = title,
        artistName = artistName,
        artistId = artistId,
        albumTitle = albumTitle,
        albumId = albumId,
        durationMs = durationMs,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        genre = genre,
        playCount = playCount,
        sourceName = source.name,
    )

    fun TrackMetadataSnapshot.toTrack(): Track = Track(
        id = id,
        title = title,
        artistName = artistName,
        artistId = artistId,
        albumTitle = albumTitle,
        albumId = albumId,
        durationMs = durationMs.coerceAtLeast(0L),
        artworkUrl = artworkUrl,
        streamUrl = storedStreamUrl(id, streamUrl, TrackSource.fromStored(sourceName)),
        genre = genre,
        playCount = playCount,
        source = TrackSource.fromStored(sourceName),
    )

    fun Track.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_SOURCE, source.name)
            putString(EXTRA_ARTIST_ID, artistId)
            putString(EXTRA_ALBUM_ID, albumId)
            putLong(EXTRA_DURATION_MS, durationMs)
            putString(EXTRA_GENRE, genre)
            putLong(EXTRA_PLAY_COUNT, playCount)
            putString(EXTRA_STREAM_URL, streamUrl)
            putString(EXTRA_ARTWORK_URL, artworkUrl)
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artistName)
            .setAlbumTitle(albumTitle)
            .setArtworkUri(artworkUrl?.let(Uri::parse))
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(streamUrl)
            .setMediaMetadata(metadata)
            .build()
    }

    fun MediaItem.toTrackOrNull(): Track? {
        val id = mediaId.takeIf { it.isNotBlank() } ?: return null
        val meta = mediaMetadata
        val extras = meta.extras
        val resolvedStreamUrl = extras?.getString(EXTRA_STREAM_URL)
            ?: localConfiguration?.uri?.toString()
            ?: return null

        val snapshot = TrackMetadataSnapshot(
            id = id,
            title = meta.title?.toString().orEmpty().ifBlank { "Unknown Track" },
            artistName = meta.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
            artistId = extras?.getString(EXTRA_ARTIST_ID),
            albumTitle = meta.albumTitle?.toString(),
            albumId = extras?.getString(EXTRA_ALBUM_ID),
            durationMs = extras?.getLong(EXTRA_DURATION_MS, 0L) ?: 0L,
            artworkUrl = extras?.getString(EXTRA_ARTWORK_URL) ?: meta.artworkUri?.toString(),
            streamUrl = resolvedStreamUrl,
            genre = extras?.getString(EXTRA_GENRE),
            playCount = extras?.getLong(EXTRA_PLAY_COUNT, 0L) ?: 0L,
            sourceName = extras?.getString(EXTRA_SOURCE) ?: TrackSource.UNAVAILABLE.name,
        )
        return snapshot.toTrack()
    }
}
