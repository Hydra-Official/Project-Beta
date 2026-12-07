package com.pulse.music.data.repository

import com.pulse.music.data.local.mediastore.LocalAudioSource
import com.pulse.music.data.remote.AudiusApiService
import com.pulse.music.data.remote.AudiusPlaylistDto
import com.pulse.music.data.remote.AudiusResponse
import com.pulse.music.data.remote.AudiusTrackDto
import com.pulse.music.data.remote.AudiusUserDto
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class CatalogRepositoryTest {

    private val localTracks = listOf(
        Track(
            id = "local:1",
            title = "Midnight Lo-Fi Beat",
            artistName = "Local Producer",
            durationMs = 180_000L,
            streamUrl = "content://media/external/audio/media/1",
            source = TrackSource.LOCAL,
        ),
        Track(
            id = "local:2",
            title = "Morning Acoustic",
            artistName = "Solo Guitar",
            durationMs = 150_000L,
            streamUrl = "content://media/external/audio/media/2",
            source = TrackSource.LOCAL,
        ),
    )

    @Test
    fun `search merges online Audius results and matching local tracks`() = runTest {
        val repo = DefaultCatalogRepository(
            api = FakeAudiusApiService(failNetwork = false),
            localAudioSource = FakeLocalAudioSource(localTracks),
        )

        val results = repo.search("Midnight")

        assertNull(results.onlineError)
        assertEquals(1, results.tracks.size)
        assertEquals("audius:t1", results.tracks.first().id)
        assertEquals(1, results.localTracks.size)
        assertEquals("local:1", results.localTracks.first().id)
        assertEquals(1, results.artists.size)
        assertEquals(1, results.albums.size)
    }

    @Test
    fun `search still returns matching local tracks when network fails`() = runTest {
        val repo = DefaultCatalogRepository(
            api = FakeAudiusApiService(failNetwork = true),
            localAudioSource = FakeLocalAudioSource(localTracks),
        )

        val results = repo.search("Midnight")

        assertNotNull(results.onlineError)
        assertEquals(0, results.tracks.size)
        assertEquals(1, results.localTracks.size)
        assertEquals("local:1", results.localTracks.first().id)
    }

    private class FakeLocalAudioSource(private val tracks: List<Track>) : LocalAudioSource {
        override fun hasAudioPermission(): Boolean = true
        override suspend fun scanTracks(): List<Track> = tracks
    }

    private class FakeAudiusApiService(private val failNetwork: Boolean) : AudiusApiService {
        private fun maybeFail() {
            if (failNetwork) throw IOException("No internet connection")
        }

        override suspend fun getTrendingTracks(genre: String?, time: String, limit: Int): AudiusResponse<List<AudiusTrackDto>> {
            maybeFail()
            return AudiusResponse(emptyList())
        }

        override suspend fun searchTracks(query: String, limit: Int): AudiusResponse<List<AudiusTrackDto>> {
            maybeFail()
            return AudiusResponse(
                listOf(
                    AudiusTrackDto(
                        id = "t1",
                        title = "Midnight Synth",
                        duration = 200,
                        user = AudiusUserDto(id = "u1", name = "Pulse Artist"),
                        isStreamable = true,
                    ),
                ),
            )
        }

        override suspend fun getTrendingPlaylists(type: String, time: String, limit: Int) =
            AudiusResponse<List<AudiusPlaylistDto>>(emptyList())

        override suspend fun searchPlaylists(query: String, limit: Int): AudiusResponse<List<AudiusPlaylistDto>> {
            maybeFail()
            return AudiusResponse(
                listOf(
                    AudiusPlaylistDto(
                        id = "p1",
                        playlistName = "Midnight Mix",
                        isAlbum = true,
                        trackCount = 8,
                        user = AudiusUserDto(id = "u1", name = "Pulse Artist"),
                    ),
                ),
            )
        }

        override suspend fun getPlaylist(playlistId: String) =
            AudiusResponse<List<AudiusPlaylistDto>>(emptyList())

        override suspend fun getPlaylistTracks(playlistId: String) =
            AudiusResponse<List<AudiusTrackDto>>(emptyList())

        override suspend fun searchUsers(query: String, limit: Int): AudiusResponse<List<AudiusUserDto>> {
            maybeFail()
            return AudiusResponse(
                listOf(AudiusUserDto(id = "u1", name = "Midnight DJ", handle = "midnightdj")),
            )
        }

        override suspend fun getUser(userId: String) =
            AudiusResponse(AudiusUserDto(id = userId, name = "Artist"))

        override suspend fun getUserTracks(userId: String, limit: Int) =
            AudiusResponse<List<AudiusTrackDto>>(emptyList())

        override suspend fun getUserAlbums(userId: String, limit: Int) =
            AudiusResponse<List<AudiusPlaylistDto>>(emptyList())

        override suspend fun getUserPlaylists(userId: String, limit: Int) =
            AudiusResponse<List<AudiusPlaylistDto>>(emptyList())
    }
}
