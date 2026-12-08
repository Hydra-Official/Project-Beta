package com.pulse.music.data.remote

import com.pulse.music.data.local.db.ArtworkCacheDao
import com.pulse.music.data.local.db.ArtworkCacheEntity
import com.pulse.music.data.local.db.LibraryDao
import com.pulse.music.data.local.db.LikedTrackEntity
import com.pulse.music.data.local.db.TrackEntity
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtworkEnricherTest {

    @Test
    fun `resolves official release cover art url and caches lookup`() = runTest {
        val cacheDao = InMemoryArtworkCacheDao()
        val libraryDao = StubLibraryDao()
        val mbApi = FakeMusicBrainzApiService(
            MusicBrainzRecordingResponse(
                recordings = listOf(
                    MusicBrainzRecordingDto(
                        id = "rec-1",
                        title = "Midnight City",
                        releases = listOf(
                            MusicBrainzReleaseDto(id = "rel-bootleg", title = "Bootleg", status = "Bootleg"),
                            MusicBrainzReleaseDto(id = "rel-official", title = "Hurry Up", status = "Official"),
                        ),
                    ),
                ),
            ),
        )
        val enricher = DefaultArtworkEnricher(
            musicBrainzApi = mbApi,
            artworkCacheDao = cacheDao,
            libraryDao = libraryDao,
        )

        val localTrack = Track(
            id = "local:7",
            title = "Midnight City.mp3",
            artistName = "M83",
            artworkUrl = null,
            streamUrl = "content://media/external/audio/media/7",
            source = TrackSource.LOCAL,
        )

        val url = enricher.resolveFallbackArtwork(localTrack)
        assertEquals("https://coverartarchive.org/release/rel-official/front-500", url)
        assertEquals(1, mbApi.calls)
        assertEquals(url, libraryDao.updatedArtwork["local:7"])

        // Second lookup uses Room cache
        val cachedUrl = enricher.resolveFallbackArtwork(localTrack)
        assertEquals(url, cachedUrl)
        assertEquals(1, mbApi.calls)
    }

    @Test
    fun `skips remote tracks that already have artwork`() = runTest {
        val mbApi = FakeMusicBrainzApiService(MusicBrainzRecordingResponse())
        val enricher = DefaultArtworkEnricher(
            musicBrainzApi = mbApi,
            artworkCacheDao = InMemoryArtworkCacheDao(),
            libraryDao = StubLibraryDao(),
        )

        val onlineTrack = Track(
            id = "youtube-music:abc123DEF45",
            title = "Neon",
            artistName = "Nova",
            artworkUrl = "https://cdn.example/art.jpg",
            streamUrl = "pulsemusic://catalog/abc123DEF45",
            source = TrackSource.ONLINE,
        )

        assertNull(enricher.resolveFallbackArtwork(onlineTrack))
        assertEquals(0, mbApi.calls)
    }

    private class FakeMusicBrainzApiService(
        private val response: MusicBrainzRecordingResponse,
    ) : MusicBrainzApiService {
        var calls = 0
        override suspend fun searchRecordings(query: String, fmt: String, limit: Int): MusicBrainzRecordingResponse {
            calls++
            return response
        }
    }

    private class InMemoryArtworkCacheDao : ArtworkCacheDao {
        private val map = mutableMapOf<String, ArtworkCacheEntity>()
        override suspend fun getArtwork(lookupKey: String): ArtworkCacheEntity? = map[lookupKey]
        override suspend fun upsertArtwork(entity: ArtworkCacheEntity) {
            map[entity.lookupKey] = entity
        }
    }

    private class StubLibraryDao : LibraryDao {
        val updatedArtwork = mutableMapOf<String, String>()
        override suspend fun upsertTrack(track: TrackEntity) = Unit
        override suspend fun upsertTracks(tracks: List<TrackEntity>) = Unit
        override fun observeLikedTrackIds(): Flow<List<String>> = emptyFlow()
        override fun observeLikedTracks(): Flow<List<TrackEntity>> = emptyFlow()
        override suspend fun isTrackLiked(trackId: String): Boolean = false
        override suspend fun insertLiked(entity: LikedTrackEntity) = Unit
        override suspend fun deleteLiked(trackId: String) = Unit
        override suspend fun updateArtworkIfMissing(trackId: String, artworkUrl: String) {
            updatedArtwork[trackId] = artworkUrl
        }
    }
}
