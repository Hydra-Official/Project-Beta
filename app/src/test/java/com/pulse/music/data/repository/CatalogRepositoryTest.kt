package com.pulse.music.data.repository

import com.pulse.music.data.catalog.CatalogApi
import com.pulse.music.data.catalog.CatalogArtist
import com.pulse.music.data.catalog.CatalogArtistDetails
import com.pulse.music.data.catalog.CatalogCollection
import com.pulse.music.data.catalog.CatalogCollectionDetails
import com.pulse.music.data.catalog.CatalogHome
import com.pulse.music.data.catalog.CatalogSearch
import com.pulse.music.data.catalog.CatalogTrack
import com.pulse.music.data.catalog.CatalogTrackMatch
import com.pulse.music.data.catalog.ImportTrackMetadata
import com.pulse.music.data.catalog.OnlineCatalog
import com.pulse.music.data.catalog.SpotifyPlaylist
import com.pulse.music.data.catalog.SpotifyPlaylistLink
import com.pulse.music.data.local.db.toDomain
import com.pulse.music.data.local.db.toEntity
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.domain.model.UserPlaylist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CatalogRepositoryTest {
    private val local = Track("local:1", "Moonlight", "Local artist", streamUrl = "content://media/1", source = TrackSource.LOCAL)
    private val remote = CatalogTrack("abc123DEF45", "Moonlight", "Online artist", duration = 200)

    @Test
    fun `search combines online tracks with on-device results`() = runTest {
        val result = repository(FakeApi()).search("  Moonlight   ")
        assertEquals(listOf(local), result.localTracks)
        assertEquals("pulsemusic://catalog/abc123DEF45", result.tracks.single().streamUrl)
        assertNull(result.onlineError)
    }

    @Test
    fun `local results stay available without a configured bridge`() = runTest {
        val result = repository(null).search("Moonlight")
        assertEquals(listOf(local), result.localTracks)
        assertEquals(emptyList<Track>(), result.tracks)
        assertNotNull(result.onlineError)
    }

    @Test
    fun `collection and artist details use the same track IDs as search`() = runTest {
        val repo = repository(FakeApi())
        val id = repo.search("Moonlight").tracks.single().id
        assertEquals(id, repo.getCollectionDetails("MPREb_abcdef12345").getOrThrow().tracks.single().id)
        assertEquals(id, repo.getArtistDetails("UCartist987654321").getOrThrow().topTracks.single().id)
    }

    @Test
    fun `existing online records keep their library ID and use the stable playback key`() {
        val saved = requireNotNull(remote.toTrack()).toEntity().copy(source = "YOUTUBE_MUSIC", streamUrl = "pulsemusic://youtube-music/abc123DEF45")
        assertEquals(saved.id, saved.toDomain().id)
        assertEquals("pulsemusic://catalog/abc123DEF45", saved.toDomain().streamUrl)
    }

    @Test
    fun `retired source records remain in the library without exposing an old stream`() {
        val saved = local.toEntity().copy(id = "audius:previous", source = "AUDIUS", streamUrl = "https://example.com/retired")
        val migrated = saved.toDomain()
        assertEquals(saved.id, migrated.id)
        assertEquals(saved.title, migrated.title)
        assertFalse(migrated.isPlayable)
        assertEquals("", migrated.streamUrl)
    }

    @Test
    fun `playlist importer keeps playable tracks in order and counts skipped items`() = runTest {
        val importer = PlaylistImporter(OnlineCatalog(FakeApi(), "https://catalog.example.com/".toHttpUrl()))
        val progress = mutableListOf<Pair<Int, Int>>()
        val result = importer.matchSpotifyPlaylist("spotify:playlist:example") { done, total ->
            progress += done to total
        }
        assertEquals("A playlist", result.name)
        assertEquals(listOf("Moonlight", "Another song"), result.tracks.map(Track::title))
        assertEquals("pulsemusic://catalog/abc123DEF45", result.tracks.first().streamUrl)
        assertEquals(1, result.unmatched)
        assertEquals(1, result.duplicates)
        assertEquals(1, result.unsupported)
        assertEquals(4, result.inaccessible)
        assertEquals(listOf(0 to 4, 4 to 4), progress)
    }

    private fun repository(api: CatalogApi?) = DefaultCatalogRepository(
        OnlineCatalog(api, "https://catalog.example.com/".toHttpUrl()),
        FakeLibraryRepository(listOf(local)),
    )

    private inner class FakeApi : CatalogApi {
        override suspend fun search(query: String) = CatalogSearch(tracks = listOf(remote))
        override suspend fun home(genre: String?) = CatalogHome(tracks = listOf(remote))
        override suspend fun artist(id: String) = CatalogArtistDetails(CatalogArtist(id, "Artist"), tracks = listOf(remote))
        override suspend fun collection(id: String) =
            CatalogCollectionDetails(CatalogCollection(id, "Album"), tracks = listOf(remote))

        override suspend fun spotifyPlaylist(request: SpotifyPlaylistLink): SpotifyPlaylist =
            SpotifyPlaylist(
                name = "A playlist",
                tracks = listOf("Moonlight", "Missing", "Another song", "Moonlight")
                    .map { ImportTrackMetadata(it, "Online artist") },
                visibleItems = 5,
                totalItems = 9,
            )

        override suspend fun matchTrack(track: ImportTrackMetadata): CatalogTrackMatch = CatalogTrackMatch(
            when (track.title) {
                "Moonlight" -> remote
                "Another song" -> remote.copy(id = "abc123DEF46", title = track.title)
                else -> null
            },
        )
    }

    private class FakeLibraryRepository(initialLocal: List<Track>) : LibraryRepository {
        private val _local = MutableStateFlow(initialLocal)
        override val localTracks: StateFlow<List<Track>> = _local
        override fun hasLocalAudioPermission(): Boolean = true
        override suspend fun refreshLocalTracks(): List<Track> = _local.value
        override fun observeLikedTrackIds(): Flow<Set<String>> = emptyFlow()
        override fun observeLikedTracks(): Flow<List<Track>> = emptyFlow()
        override suspend fun toggleLike(track: Track): Boolean = false
        override fun observePlaylists(): Flow<List<UserPlaylist>> = emptyFlow()
        override fun observePlaylist(playlistId: Long): Flow<UserPlaylist?> = emptyFlow()
        override fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> = emptyFlow()
        override suspend fun createPlaylist(name: String, description: String): Long = 0L
        override suspend fun createPlaylistWithTracks(name: String, tracks: List<Track>): Long = 0L
        override suspend fun renamePlaylist(playlistId: Long, name: String, description: String) = Unit
        override suspend fun deletePlaylist(playlistId: Long) = Unit
        override suspend fun addTrackToPlaylist(playlistId: Long, track: Track) = Unit
        override suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) = Unit
        override fun observeRecentlyPlayed(limit: Int): Flow<List<Track>> = emptyFlow()
        override suspend fun recordPlayed(track: Track) = Unit
    }

}
