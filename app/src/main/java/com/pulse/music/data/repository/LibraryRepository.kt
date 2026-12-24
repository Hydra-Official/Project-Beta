package com.pulse.music.data.repository

import com.pulse.music.data.local.db.HistoryDao
import com.pulse.music.data.local.db.LibraryDao
import com.pulse.music.data.local.db.LikedTrackEntity
import com.pulse.music.data.local.db.PlaylistDao
import com.pulse.music.data.local.db.PlaylistEntity
import com.pulse.music.data.local.db.PlaylistTrackEntity
import com.pulse.music.data.local.db.RecentlyPlayedEntity
import com.pulse.music.data.local.db.toDomain
import com.pulse.music.data.local.db.toEntity
import com.pulse.music.data.local.mediastore.LocalAudioSource
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.UserPlaylist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface LibraryRepository {
    val localTracks: StateFlow<List<Track>>
    fun hasLocalAudioPermission(): Boolean
    suspend fun refreshLocalTracks(): List<Track>

    fun observeLikedTrackIds(): Flow<Set<String>>
    fun observeLikedTracks(): Flow<List<Track>>
    suspend fun saveLiked(track: Track): Boolean
    suspend fun toggleLike(track: Track): Boolean

    fun observePlaylists(): Flow<List<UserPlaylist>>
    fun observePlaylist(playlistId: Long): Flow<UserPlaylist?>
    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>>
    suspend fun createPlaylist(name: String, description: String = ""): Long
    suspend fun createPlaylistWithTracks(name: String, tracks: List<Track>): Long
    suspend fun renamePlaylist(playlistId: Long, name: String, description: String = "")
    suspend fun deletePlaylist(playlistId: Long)
    suspend fun addTrackToPlaylist(playlistId: Long, track: Track)
    suspend fun matchPlaylistTrack(playlistId: Long, missingId: String, track: Track)
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    fun observeRecentlyPlayed(limit: Int = 30): Flow<List<Track>>
    suspend fun recordPlayed(track: Track)
}

@Singleton
class DefaultLibraryRepository @Inject constructor(
    private val libraryDao: LibraryDao,
    private val playlistDao: PlaylistDao,
    private val historyDao: HistoryDao,
    private val localAudioSource: LocalAudioSource,
) : LibraryRepository {

    private val _localTracks = MutableStateFlow<List<Track>>(emptyList())
    override val localTracks: StateFlow<List<Track>> = _localTracks.asStateFlow()

    override fun hasLocalAudioPermission(): Boolean = localAudioSource.hasAudioPermission()

    override suspend fun refreshLocalTracks(): List<Track> {
        val scanned = localAudioSource.scanTracks()
        _localTracks.value = scanned
        return scanned
    }

    override fun observeLikedTrackIds(): Flow<Set<String>> =
        libraryDao.observeLikedTrackIds().map { it.toSet() }

    override fun observeLikedTracks(): Flow<List<Track>> =
        libraryDao.observeLikedTracks().map { rows -> rows.map { it.toDomain() } }

    override suspend fun saveLiked(track: Track): Boolean {
        if (libraryDao.isTrackLiked(track.id)) return false
        libraryDao.upsertTrack(track.toEntity())
        libraryDao.insertLiked(LikedTrackEntity(trackId = track.id, likedAt = System.currentTimeMillis()))
        return true
    }

    override suspend fun toggleLike(track: Track): Boolean {
        libraryDao.upsertTrack(track.toEntity())
        return if (libraryDao.isTrackLiked(track.id)) {
            libraryDao.deleteLiked(track.id)
            false
        } else {
            libraryDao.insertLiked(
                LikedTrackEntity(
                    trackId = track.id,
                    likedAt = System.currentTimeMillis(),
                ),
            )
            true
        }
    }

    override fun observePlaylists(): Flow<List<UserPlaylist>> =
        combine(
            playlistDao.observePlaylists(),
            playlistDao.observePlaylistArtworks(),
        ) { playlists, artworks ->
            val grouped = artworks.groupBy { it.playlistId }
            playlists.map { entity ->
                val rows = grouped[entity.id].orEmpty()
                UserPlaylist(
                    id = entity.id,
                    name = entity.name,
                    description = entity.description,
                    trackCount = rows.size,
                    coverArtworkUrls = rows.mapNotNull { it.artworkUrl }.distinct().take(4),
                    createdAt = entity.createdAt,
                )
            }
        }

    override fun observePlaylist(playlistId: Long): Flow<UserPlaylist?> =
        combine(
            playlistDao.observePlaylist(playlistId),
            playlistDao.observeTracksForPlaylist(playlistId),
        ) { entity, tracks ->
            entity?.let {
                UserPlaylist(
                    id = it.id,
                    name = it.name,
                    description = it.description,
                    trackCount = tracks.size,
                    coverArtworkUrls = tracks.mapNotNull { t -> t.artworkUrl }.distinct().take(4),
                    createdAt = it.createdAt,
                )
            }
        }

    override fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        playlistDao.observeTracksForPlaylist(playlistId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun createPlaylist(name: String, description: String): Long {
        return playlistDao.insertPlaylist(newPlaylist(name, description))
    }

    override suspend fun createPlaylistWithTracks(name: String, tracks: List<Track>): Long =
        playlistDao.insertPlaylistWithTracks(newPlaylist(name, ""), tracks.map(Track::toEntity))

    private fun newPlaylist(name: String, description: String): PlaylistEntity {
        val now = System.currentTimeMillis()
        return PlaylistEntity(
            name = name.trim().ifEmpty { "My Playlist" },
            description = description.trim(),
            createdAt = now,
            updatedAt = now,
        )
    }

    override suspend fun renamePlaylist(playlistId: Long, name: String, description: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        playlistDao.updatePlaylist(
            playlistId = playlistId,
            name = cleanName,
            description = description.trim(),
            updatedAt = System.currentTimeMillis(),
        )
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    override suspend fun addTrackToPlaylist(playlistId: Long, track: Track) {
        val now = System.currentTimeMillis()
        libraryDao.upsertTrack(track.toEntity())
        val nextPosition = playlistDao.getMaxPosition(playlistId) + 1
        playlistDao.insertPlaylistTrack(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = track.id,
                position = nextPosition,
                addedAt = now,
            ),
        )
        playlistDao.touchPlaylist(playlistId, now)
    }

    override suspend fun matchPlaylistTrack(playlistId: Long, missingId: String, track: Track) {
        require(missingId.startsWith("unmatched:") && track.isPlayable && track.id != missingId)
        playlistDao.matchPlaylistTrack(playlistId, missingId, track.toEntity())
    }

    override suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        playlistDao.deletePlaylistTrack(playlistId, trackId)
        playlistDao.touchPlaylist(playlistId, System.currentTimeMillis())
    }

    override fun observeRecentlyPlayed(limit: Int): Flow<List<Track>> =
        historyDao.observeRecentlyPlayed(limit).map { rows -> rows.map { it.toDomain() } }

    override suspend fun recordPlayed(track: Track) {
        libraryDao.upsertTrack(track.toEntity())
        historyDao.upsertRecentlyPlayed(
            RecentlyPlayedEntity(
                trackId = track.id,
                playedAt = System.currentTimeMillis(),
            ),
        )
        historyDao.trimHistory()
    }
}
