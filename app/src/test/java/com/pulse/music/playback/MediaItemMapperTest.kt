package com.pulse.music.playback

import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.playback.MediaItemMapper.toSnapshot
import com.pulse.music.playback.MediaItemMapper.toTrack
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaItemMapperTest {

    @Test
    fun `round-trip snapshot preserves Audius track metadata losslessly`() {
        val original = Track(
            id = "audius:abc123",
            title = "Midnight Velocity",
            artistName = "Aether",
            artistId = "user99",
            albumTitle = "Drive",
            albumId = "alb77",
            durationMs = 245_000L,
            artworkUrl = "https://cdn.example/art.jpg",
            streamUrl = "https://api.audius.co/v1/tracks/abc123/stream",
            genre = "Synthwave",
            playCount = 9981L,
            source = TrackSource.AUDIUS,
        )

        val restored = original.toSnapshot().toTrack()
        assertEquals(original, restored)
    }

    @Test
    fun `round-trip snapshot preserves local MediaStore track metadata`() {
        val original = Track(
            id = "local:404",
            title = "Voice Memo Riff",
            artistName = "Local Artist",
            artistId = null,
            albumTitle = "Recordings",
            albumId = "12",
            durationMs = 93_500L,
            artworkUrl = "content://media/external/audio/albumart/12",
            streamUrl = "content://media/external/audio/media/404",
            genre = "Local",
            playCount = 0L,
            source = TrackSource.LOCAL,
        )

        val restored = original.toSnapshot().toTrack()
        assertEquals(original, restored)
    }
}
