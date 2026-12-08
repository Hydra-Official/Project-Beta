package com.pulse.music.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class,
        LikedTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        RecentlyPlayedEntity::class,
        LyricsEntity::class,
        ArtworkCacheEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class PulseDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun historyDao(): HistoryDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun artworkCacheDao(): ArtworkCacheDao
}
