package com.pulse.music.data.remote

import com.pulse.music.data.remote.AudiusMapper.toDomainOrNull
import com.pulse.music.domain.model.TrackSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AudiusMapperTest {

    @Test
    fun `maps valid streamable track with canonical stream url and artwork fallback`() {
        val dto = AudiusTrackDto(
            id = "ZRRBr6",
            title = "  Neon Dreams  ",
            duration = 215,
            genre = "Electronic",
            playCount = 12345L,
            artwork = AudiusArtworkDto(
                small = "https://cdn.example/150.jpg",
                medium = "https://cdn.example/480.jpg",
                large = "https://cdn.example/1000.jpg",
            ),
            user = AudiusUserDto(id = "u42", name = "Nova"),
            isStreamable = true,
            isStreamGated = false,
        )

        val track = dto.toDomainOrNull(albumTitle = "Night Tape", albumId = "pl1")

        assertNotNull(track)
        requireNotNull(track)
        assertEquals("audius:ZRRBr6", track.id)
        assertEquals("Neon Dreams", track.title)
        assertEquals("Nova", track.artistName)
        assertEquals("u42", track.artistId)
        assertEquals("Night Tape", track.albumTitle)
        assertEquals(215_000L, track.durationMs)
        assertEquals("https://cdn.example/480.jpg", track.artworkUrl)
        assertEquals("https://api.audius.co/v1/tracks/ZRRBr6/stream", track.streamUrl)
        assertEquals(TrackSource.AUDIUS, track.source)
    }

    @Test
    fun `filters out stream-gated and non-streamable tracks`() {
        val gated = AudiusTrackDto(
            id = "gated1",
            title = "Exclusive Track",
            isStreamable = true,
            isStreamGated = true,
        )
        val unstreamable = AudiusTrackDto(
            id = "blocked1",
            title = "Unavailable Track",
            isStreamable = false,
            isStreamGated = false,
        )

        assertNull(gated.toDomainOrNull())
        assertNull(unstreamable.toDomainOrNull())
    }

    @Test
    fun `maps playlist and artist dtos cleanly`() {
        val playlistDto = AudiusPlaylistDto(
            id = "Nl4akp4",
            playlistName = "Paperboys",
            isAlbum = true,
            trackCount = 12,
            user = AudiusUserDto(id = "u1", name = "Creator"),
            artwork = AudiusArtworkDto(large = "https://cdn.example/1000.jpg"),
        )
        val album = playlistDto.toDomainOrNull()
        assertNotNull(album)
        assertEquals("Paperboys", album?.title)
        assertEquals(true, album?.isAlbum)
        assertEquals("https://cdn.example/1000.jpg", album?.artworkUrl)

        val userDto = AudiusUserDto(
            id = "zZR8pvZ",
            name = "GeEk MyTh",
            handle = "geekmyth",
            followerCount = 500,
            trackCount = 25,
            isVerified = true,
            profilePicture = AudiusArtworkDto(medium = "https://cdn.example/avatar.jpg"),
            coverPhoto = AudiusCoverPhotoDto(small = "https://cdn.example/cover640.jpg"),
        )
        val artist = userDto.toDomainOrNull()
        assertNotNull(artist)
        assertEquals("GeEk MyTh", artist?.name)
        assertEquals("https://cdn.example/avatar.jpg", artist?.avatarUrl)
        assertEquals("https://cdn.example/cover640.jpg", artist?.coverUrl)
        assertEquals(true, artist?.isVerified)
    }
}
