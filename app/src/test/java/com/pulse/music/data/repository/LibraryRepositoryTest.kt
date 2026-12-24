package com.pulse.music.data.repository

import com.pulse.music.data.local.db.HistoryDao
import com.pulse.music.data.local.db.LibraryDao
import com.pulse.music.data.local.db.LikedTrackEntity
import com.pulse.music.data.local.db.PlaylistArtworkRow
import com.pulse.music.data.local.db.PlaylistDao
import com.pulse.music.data.local.db.PlaylistEntity
import com.pulse.music.data.local.db.PlaylistTrackEntity
import com.pulse.music.data.local.db.RecentlyPlayedEntity
import com.pulse.music.data.local.db.TrackEntity
import com.pulse.music.data.local.mediastore.LocalAudioSource
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryRepositoryTest {

    private val trackA = Track(
        id = "audius:a",
        title = "Track A",
        artistName = "Artist A",
        artworkUrl = "https://cdn.example/a.jpg",
        streamUrl = "https://api.audius.co/v1/tracks/a/stream",
        source = TrackSource.ONLINE,
    )

    private val trackB = Track(
        id = "audius:b",
        title = "Track B",
        artistName = "Artist B",
        artworkUrl = "https://cdn.example/b.jpg",
        streamUrl = "https://api.audius.co/v1/tracks/b/stream",
        source = TrackSource.ONLINE,
    )

    @Test
    fun `toggleLike saves and removes track cleanly`() = runTest {
        val store = InMemoryStore()
        val repo = DefaultLibraryRepository(
            libraryDao = store,
            playlistDao = store,
            historyDao = store,
            localAudioSource = object : LocalAudioSource {
                override fun hasAudioPermission(): Boolean = false
                override suspend fun scanTracks(): List<Track> = emptyList()
            },
        )

        val liked = repo.toggleLike(trackA)
        assertTrue(liked)
        assertFalse(repo.saveLiked(trackA))
        assertEquals(setOf("audius:a"), repo.observeLikedTrackIds().first())
        assertEquals(listOf("audius:a"), repo.observeLikedTracks().first().map { it.id })

        val stillLiked = repo.toggleLike(trackA)
        assertFalse(stillLiked)
        assertTrue(repo.observeLikedTrackIds().first().isEmpty())
    }

    @Test
    fun `playlist CRUD maintains track order and mosaic cover artworks`() = runTest {
        val store = InMemoryStore()
        val repo = DefaultLibraryRepository(
            libraryDao = store,
            playlistDao = store,
            historyDao = store,
            localAudioSource = object : LocalAudioSource {
                override fun hasAudioPermission(): Boolean = false
                override suspend fun scanTracks(): List<Track> = emptyList()
            },
        )

        val playlistId = repo.createPlaylist("Focus Flow", "Deep work")
        repo.addTrackToPlaylist(playlistId, trackA)
        repo.addTrackToPlaylist(playlistId, trackB)

        val playlists = repo.observePlaylists().first()
        assertEquals(1, playlists.size)
        assertEquals("Focus Flow", playlists.first().name)
        assertEquals(2, playlists.first().trackCount)
        assertEquals(listOf("https://cdn.example/a.jpg", "https://cdn.example/b.jpg"), playlists.first().coverArtworkUrls)

        val ordered = repo.observePlaylistTracks(playlistId).first()
        assertEquals(listOf("audius:a", "audius:b"), ordered.map { it.id })

        repo.renamePlaylist(playlistId, "Deep Focus", "Updated")
        assertEquals("Deep Focus", repo.observePlaylist(playlistId).first()?.name)

        repo.removeTrackFromPlaylist(playlistId, "audius:a")
        assertEquals(listOf("audius:b"), repo.observePlaylistTracks(playlistId).first().map { it.id })

        val newPlaylist = repo.createPlaylistWithTracks("Imported", listOf(trackB, trackA, trackB))
        assertEquals(listOf("audius:b", "audius:a", "audius:b"), repo.observePlaylistTracks(newPlaylist).first().map { it.id })
        assertEquals(listOf("audius:b"), repo.observePlaylistTracks(playlistId).first().map { it.id })

        repo.deletePlaylist(playlistId)
        repo.deletePlaylist(newPlaylist)
        assertTrue(repo.observePlaylists().first().isEmpty())
    }

    @Test
    fun `matching a saved import preserves position and other copies`() = runTest {
        val store = InMemoryStore()
        val repo = DefaultLibraryRepository(store, store, store, object : LocalAudioSource {
            override fun hasAudioPermission() = false
            override suspend fun scanTracks() = emptyList<Track>()
        })
        val gap = trackA.copy(id = "unmatched:1", source = TrackSource.UNAVAILABLE, streamUrl = "")
        val other = gap.copy(id = "unmatched:2")
        val id = repo.createPlaylistWithTracks("Import", listOf(trackA, gap, trackB, other))
        repo.matchPlaylistTrack(id, gap.id, trackA)
        assertTrue(runCatching { repo.matchPlaylistTrack(id, gap.id, trackB) }.isFailure)
        assertTrue(runCatching { repo.matchPlaylistTrack(id, other.id, gap) }.isFailure)
        assertEquals(listOf(trackA.id, trackA.id, trackB.id, other.id),
            repo.observePlaylistTracks(id).first().map { it.id })
    }

    private class InMemoryStore : LibraryDao, PlaylistDao, HistoryDao {
        private val tracks = MutableStateFlow<Map<String, TrackEntity>>(emptyMap())
        private val likes = MutableStateFlow<Map<String, LikedTrackEntity>>(emptyMap())
        private val playlists = MutableStateFlow<Map<Long, PlaylistEntity>>(emptyMap())
        private val playlistTracks = MutableStateFlow<List<PlaylistTrackEntity>>(emptyList())
        private val history = MutableStateFlow<Map<String, RecentlyPlayedEntity>>(emptyMap())
        private var nextPlaylistId = 1L

        override suspend fun upsertTrack(track: TrackEntity) {
            tracks.value = tracks.value + (track.id to track)
        }

        override suspend fun upsertTracks(tracks: List<TrackEntity>) {
            this.tracks.value = this.tracks.value + tracks.associateBy { it.id }
        }

        override fun observeLikedTrackIds(): Flow<List<String>> = likes.map { it.keys.toList() }

        override fun observeLikedTracks(): Flow<List<TrackEntity>> =
            likes.map { map ->
                map.values.sortedByDescending { it.likedAt }.mapNotNull { tracks.value[it.trackId] }
            }

        override suspend fun isTrackLiked(trackId: String): Boolean = trackId in likes.value

        override suspend fun insertLiked(entity: LikedTrackEntity) {
            likes.value = likes.value + (entity.trackId to entity)
        }

        override suspend fun deleteLiked(trackId: String) {
            likes.value = likes.value - trackId
        }

        override suspend fun updateArtworkIfMissing(trackId: String, artworkUrl: String) {
            val existing = tracks.value[trackId] ?: return
            if (existing.artworkUrl.isNullOrBlank()) {
                tracks.value = tracks.value + (trackId to existing.copy(artworkUrl = artworkUrl))
            }
        }

        override fun observePlaylists(): Flow<List<PlaylistEntity>> =
            playlists.map { it.values.sortedByDescending { p -> p.updatedAt } }

        override fun observePlaylist(playlistId: Long): Flow<PlaylistEntity?> =
            playlists.map { it[playlistId] }

        override fun observePlaylistArtworks(): Flow<List<PlaylistArtworkRow>> =
            playlistTracks.map { rows ->
                rows.sortedBy { it.position }.map {
                    PlaylistArtworkRow(it.playlistId, tracks.value[it.trackId]?.artworkUrl)
                }
            }

        override fun observeTracksForPlaylist(playlistId: Long): Flow<List<TrackEntity>> =
            playlistTracks.map { rows ->
                rows.filter { it.playlistId == playlistId }
                    .sortedBy { it.position }
                    .mapNotNull { tracks.value[it.trackId] }
            }

        override suspend fun insertPlaylist(playlist: PlaylistEntity): Long {
            val id = nextPlaylistId++
            playlists.value = playlists.value + (id to playlist.copy(id = id))
            return id
        }

        override suspend fun insertMissingTracks(tracks: List<TrackEntity>) {
            this.tracks.value = tracks.associateBy { it.id } + this.tracks.value
        }

        override suspend fun insertPlaylistTracks(entries: List<PlaylistTrackEntity>) {
            playlistTracks.value += entries
        }

        override suspend fun replacePlaceholder(playlistId: Long, missingId: String, newId: String): Int {
            val rows = playlistTracks.value
            val index = rows.indexOfFirst { it.playlistId == playlistId && it.trackId == missingId }
            if (index == -1) return 0
            val copies = rows.count { it.playlistId == playlistId && it.trackId == newId }
            playlistTracks.value = rows.toMutableList().apply {
                this[index] = rows[index].copy(trackId = newId, occurrence = copies)
            }
            return 1
        }

        override suspend fun updatePlaylist(playlistId: Long, name: String, description: String, updatedAt: Long) {
            val existing = playlists.value[playlistId] ?: return
            playlists.value = playlists.value + (
                playlistId to existing.copy(name = name, description = description, updatedAt = updatedAt)
                )
        }

        override suspend fun touchPlaylist(playlistId: Long, updatedAt: Long) {
            val existing = playlists.value[playlistId] ?: return
            playlists.value = playlists.value + (playlistId to existing.copy(updatedAt = updatedAt))
        }

        override suspend fun deletePlaylist(playlistId: Long) {
            playlists.value = playlists.value - playlistId
            playlistTracks.value = playlistTracks.value.filterNot { it.playlistId == playlistId }
        }

        override suspend fun getMaxPosition(playlistId: Long): Int =
            playlistTracks.value.filter { it.playlistId == playlistId }.maxOfOrNull { it.position } ?: -1

        override suspend fun insertPlaylistTrack(crossRef: PlaylistTrackEntity) {
            if (playlistTracks.value.none { it.playlistId == crossRef.playlistId && it.trackId == crossRef.trackId }) {
                playlistTracks.value = playlistTracks.value + crossRef
            }
        }

        override suspend fun deletePlaylistTrack(playlistId: Long, trackId: String) {
            playlistTracks.value = playlistTracks.value.filterNot {
                it.playlistId == playlistId && it.trackId == trackId
            }
        }

        override suspend fun upsertRecentlyPlayed(entity: RecentlyPlayedEntity) {
            history.value = history.value + (entity.trackId to entity)
        }

        override fun observeRecentlyPlayed(limit: Int): Flow<List<TrackEntity>> =
            history.map { map ->
                map.values.sortedByDescending { it.playedAt }.take(limit).mapNotNull { tracks.value[it.trackId] }
            }

        override suspend fun trimHistory() = Unit
    }
}
