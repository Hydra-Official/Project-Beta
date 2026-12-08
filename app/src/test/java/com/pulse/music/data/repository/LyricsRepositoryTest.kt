package com.pulse.music.data.repository

import com.pulse.music.data.local.db.LyricsDao
import com.pulse.music.data.local.db.LyricsEntity
import com.pulse.music.data.remote.LrclibApiService
import com.pulse.music.data.remote.LrclibRecordDto
import com.pulse.music.domain.model.LyricsUiState
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class LyricsRepositoryTest {

    private val sampleTrack = Track(
        id = "local:10",
        title = "Midnight City (Official Audio).mp3",
        artistName = "M83",
        albumTitle = "Hurry Up, We're Dreaming",
        durationMs = 243_000L,
        streamUrl = "content://media/external/audio/media/10",
        source = TrackSource.LOCAL,
    )

    @Test
    fun `falls back to search on 404, picks best synced match, and caches result`() = runTest {
        val dao = InMemoryLyricsDao()
        val api = FakeLrclibApiService(
            getResponse = Response.error(404, "Not found".toResponseBody("application/json".toMediaType())),
            searchResults = listOf(
                LrclibRecordDto(
                    id = 1L,
                    trackName = "Midnight City",
                    artistName = "M83",
                    duration = 243.0,
                    plainLyrics = "Waiting in a car",
                    syncedLyrics = null,
                ),
                LrclibRecordDto(
                    id = 2L,
                    trackName = "Midnight City",
                    artistName = "M83",
                    duration = 244.0,
                    plainLyrics = "Waiting in a car",
                    syncedLyrics = "[00:15.00] Waiting in a car\n[00:19.50] Waiting for a ride in the dark",
                ),
            ),
        )
        val repo = DefaultLyricsRepository(api = api, lyricsDao = dao)

        val first = repo.getLyrics(sampleTrack)
        assertTrue(first is LyricsUiState.Loaded)
        val loaded = first as LyricsUiState.Loaded
        assertEquals(2, loaded.lyrics.syncedLines.size)
        assertEquals("Waiting in a car", loaded.lyrics.syncedLines[0].text)
        assertEquals(1, api.searchCalls)

        // Second lookup hits Room cache without calling network again
        val cached = repo.getLyrics(sampleTrack)
        assertTrue(cached is LyricsUiState.Loaded)
        assertEquals(1, api.searchCalls)
    }

    @Test
    fun `returns Instrumental state when track is marked instrumental`() = runTest {
        val dao = InMemoryLyricsDao()
        val api = FakeLrclibApiService(
            getResponse = Response.success(
                LrclibRecordDto(
                    id = 99L,
                    trackName = "Ambient Drift",
                    artistName = "Luma",
                    instrumental = true,
                ),
            ),
        )
        val repo = DefaultLyricsRepository(api = api, lyricsDao = dao)

        val state = repo.getLyrics(
            sampleTrack.copy(id = "local:99", title = "Ambient Drift", artistName = "Luma"),
        )
        assertEquals(LyricsUiState.Instrumental, state)
    }

    @Test
    fun `cleans common noise suffixes and file extensions from track titles`() {
        assertEquals("Midnight City", DefaultLyricsRepository.cleanTrackTitle("Midnight City (Official Audio).mp3"))
        assertEquals("Starlight", DefaultLyricsRepository.cleanTrackTitle("Starlight [Lyrics] (feat. Nova)"))
        assertEquals("Echo", DefaultLyricsRepository.cleanTrackTitle("Echo (Remastered 2024).flac"))
    }

    private class InMemoryLyricsDao : LyricsDao {
        private val map = mutableMapOf<String, LyricsEntity>()
        override suspend fun getLyrics(trackId: String): LyricsEntity? = map[trackId]
        override suspend fun upsertLyrics(entity: LyricsEntity) {
            map[entity.trackId] = entity
        }
        override suspend fun deleteLyrics(trackId: String) {
            map.remove(trackId)
        }
    }

    private class FakeLrclibApiService(
        private val getResponse: Response<LrclibRecordDto>,
        private val searchResults: List<LrclibRecordDto> = emptyList(),
    ) : LrclibApiService {
        var searchCalls = 0

        override suspend fun getLyrics(
            trackName: String,
            artistName: String,
            albumName: String?,
            durationSeconds: Int?,
        ): Response<LrclibRecordDto> = getResponse

        override suspend fun searchLyrics(
            trackName: String?,
            artistName: String?,
            query: String?,
        ): List<LrclibRecordDto> {
            searchCalls++
            return searchResults
        }
    }
}
