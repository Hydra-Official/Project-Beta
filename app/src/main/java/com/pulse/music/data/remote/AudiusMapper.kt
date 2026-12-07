package com.pulse.music.data.remote

import com.pulse.music.domain.model.Album
import com.pulse.music.domain.model.Artist
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource

object AudiusMapper {

    const val BASE_URL = "https://api.audius.co/v1/"

    fun streamUrlFor(rawTrackId: String): String = "${BASE_URL}tracks/$rawTrackId/stream"

    fun domainTrackId(rawTrackId: String): String = "audius:$rawTrackId"

    fun AudiusTrackDto.toDomainOrNull(
        albumTitle: String? = null,
        albumId: String? = null,
    ): Track? {
        if (id.isBlank() || title.isBlank()) return null
        if (!isStreamable || isStreamGated) return null
        return Track(
            id = domainTrackId(id),
            title = title.trim(),
            artistName = user?.name?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
            artistId = user?.id?.takeIf { it.isNotBlank() },
            albumTitle = albumTitle,
            albumId = albumId,
            durationMs = (duration.coerceAtLeast(0)) * 1000L,
            artworkUrl = artwork?.bestUrl() ?: user?.profilePicture?.bestUrl(),
            streamUrl = streamUrlFor(id),
            genre = genre?.takeIf { it.isNotBlank() },
            playCount = playCount,
            source = TrackSource.AUDIUS,
        )
    }

    fun AudiusPlaylistDto.toDomainOrNull(): Album? {
        if (id.isBlank() || playlistName.isBlank()) return null
        return Album(
            id = id,
            title = playlistName.trim(),
            artistName = user?.name?.takeIf { it.isNotBlank() } ?: "Audius Creator",
            artistId = user?.id?.takeIf { it.isNotBlank() },
            artworkUrl = artwork?.bestUrl() ?: user?.profilePicture?.bestUrl(),
            description = description?.takeIf { it.isNotBlank() },
            trackCount = trackCount,
            isAlbum = isAlbum,
        )
    }

    fun AudiusUserDto.toDomainOrNull(): Artist? {
        if (id.isBlank() || name.isBlank()) return null
        return Artist(
            id = id,
            name = name.trim(),
            handle = handle.trim(),
            bio = bio?.takeIf { it.isNotBlank() },
            avatarUrl = profilePicture?.bestUrl(),
            coverUrl = coverPhoto?.bestUrl() ?: profilePicture?.highResUrl(),
            followerCount = followerCount,
            trackCount = trackCount,
            isVerified = isVerified,
        )
    }
}
