package com.pulse.music.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.domain.model.storedStreamUrl

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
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
    val source: String,
)

@Entity(tableName = "liked_tracks")
data class LikedTrackEntity(
    @PrimaryKey val trackId: String,
    val likedAt: Long,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId", "occurrence"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["trackId"]),
    ],
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val position: Int,
    val addedAt: Long,
    val occurrence: Int = 0,
)

@Entity(tableName = "recently_played")
data class RecentlyPlayedEntity(
    @PrimaryKey val trackId: String,
    val playedAt: Long,
)

@Entity(tableName = "lyrics_cache")
data class LyricsEntity(
    @PrimaryKey val trackId: String,
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val isInstrumental: Boolean,
    val found: Boolean,
    val fetchedAt: Long,
)

@Entity(tableName = "artwork_cache")
data class ArtworkCacheEntity(
    @PrimaryKey val lookupKey: String,
    val artworkUrl: String?,
    val fetchedAt: Long,
)

data class PlaylistArtworkRow(
    val playlistId: Long,
    val artworkUrl: String?,
)

fun Track.toEntity(): TrackEntity = TrackEntity(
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
    source = source.name,
)

fun TrackEntity.toDomain(): Track {
    val trackSource = TrackSource.fromStored(source)
    return Track(
        id = id,
        title = title,
        artistName = artistName,
        artistId = artistId.takeUnless { trackSource == TrackSource.UNAVAILABLE },
        albumTitle = albumTitle,
        albumId = albumId.takeUnless { trackSource == TrackSource.UNAVAILABLE },
        durationMs = durationMs,
        artworkUrl = artworkUrl,
        streamUrl = storedStreamUrl(id, streamUrl, trackSource),
        genre = genre,
        playCount = playCount,
        source = trackSource,
    )
}
