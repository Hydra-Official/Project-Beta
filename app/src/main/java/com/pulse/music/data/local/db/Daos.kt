package com.pulse.music.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {

    @Upsert
    suspend fun upsertTrack(track: TrackEntity)

    @Upsert
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("SELECT trackId FROM liked_tracks")
    fun observeLikedTrackIds(): Flow<List<String>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN liked_tracks l ON t.id = l.trackId
        ORDER BY l.likedAt DESC
        """,
    )
    fun observeLikedTracks(): Flow<List<TrackEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM liked_tracks WHERE trackId = :trackId)")
    suspend fun isTrackLiked(trackId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLiked(entity: LikedTrackEntity)

    @Query("DELETE FROM liked_tracks WHERE trackId = :trackId")
    suspend fun deleteLiked(trackId: String)

    @Query("UPDATE tracks SET artworkUrl = :artworkUrl WHERE id = :trackId AND (artworkUrl IS NULL OR artworkUrl = '')")
    suspend fun updateArtworkIfMissing(trackId: String, artworkUrl: String)
}

@Dao
interface PlaylistDao {

    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :playlistId")
    fun observePlaylist(playlistId: Long): Flow<PlaylistEntity?>

    @Query(
        """
        SELECT pt.playlistId AS playlistId, t.artworkUrl AS artworkUrl
        FROM playlist_tracks pt
        INNER JOIN tracks t ON pt.trackId = t.id
        ORDER BY pt.position ASC
        """,
    )
    fun observePlaylistArtworks(): Flow<List<PlaylistArtworkRow>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.position ASC
        """,
    )
    fun observeTracksForPlaylist(playlistId: Long): Flow<List<TrackEntity>>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissingTracks(tracks: List<TrackEntity>)

    @Insert
    suspend fun insertPlaylistTracks(entries: List<PlaylistTrackEntity>)

    @Transaction
    suspend fun insertPlaylistWithTracks(playlist: PlaylistEntity, tracks: List<TrackEntity>): Long {
        insertMissingTracks(tracks)
        val id = insertPlaylist(playlist)
        val occurrences = mutableMapOf<String, Int>()
        insertPlaylistTracks(tracks.mapIndexed { index, track ->
            val occurrence = occurrences.getOrDefault(track.id, 0)
            occurrences[track.id] = occurrence + 1
            PlaylistTrackEntity(
                playlistId = id,
                trackId = track.id,
                position = index,
                occurrence = occurrence,
                addedAt = playlist.createdAt,
            )
        })
        return id
    }

    // Imported placeholders have a unique UUID. Update that row without renumbering
    // the playlist, even when the replacement already occurs elsewhere.
    @Query("""
        UPDATE playlist_tracks SET trackId = :newId, occurrence = (
            SELECT COALESCE(MAX(occurrence), -1) + 1 FROM playlist_tracks
            WHERE playlistId = :playlistId AND trackId = :newId
        ) WHERE playlistId = :playlistId AND trackId = :missingId AND occurrence = 0
    """)
    suspend fun replacePlaceholder(playlistId: Long, missingId: String, newId: String): Int

    @Transaction
    suspend fun matchPlaylistTrack(playlistId: Long, missingId: String, track: TrackEntity) {
        insertMissingTracks(listOf(track))
        check(replacePlaceholder(playlistId, missingId, track.id) == 1)
        touchPlaylist(playlistId, System.currentTimeMillis())
    }

    @Query("UPDATE playlists SET name = :name, description = :description, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun updatePlaylist(playlistId: Long, name: String, description: String, updatedAt: Long)

    @Query("UPDATE playlists SET updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: Long, updatedAt: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getMaxPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrack(crossRef: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun deletePlaylistTrack(playlistId: Long, trackId: String)
}

@Dao
interface HistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentlyPlayed(entity: RecentlyPlayedEntity)

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN recently_played rp ON t.id = rp.trackId
        ORDER BY rp.playedAt DESC
        LIMIT :limit
        """,
    )
    fun observeRecentlyPlayed(limit: Int = 30): Flow<List<TrackEntity>>

    @Query(
        """
        DELETE FROM recently_played
        WHERE trackId NOT IN (
            SELECT trackId FROM recently_played ORDER BY playedAt DESC LIMIT 50
        )
        """,
    )
    suspend fun trimHistory()
}

@Dao
interface LyricsDao {

    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId")
    suspend fun getLyrics(trackId: String): LyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(entity: LyricsEntity)

    @Query("DELETE FROM lyrics_cache WHERE trackId = :trackId")
    suspend fun deleteLyrics(trackId: String)
}

@Dao
interface ArtworkCacheDao {

    @Query("SELECT * FROM artwork_cache WHERE lookupKey = :lookupKey")
    suspend fun getArtwork(lookupKey: String): ArtworkCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertArtwork(entity: ArtworkCacheEntity)
}
