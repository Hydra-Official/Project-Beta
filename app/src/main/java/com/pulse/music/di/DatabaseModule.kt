package com.pulse.music.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pulse.music.data.local.db.ArtworkCacheDao
import com.pulse.music.data.local.db.HistoryDao
import com.pulse.music.data.local.db.LibraryDao
import com.pulse.music.data.local.db.LyricsDao
import com.pulse.music.data.local.db.PlaylistDao
import com.pulse.music.data.local.db.PulseDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `lyrics_cache` (
                    `trackId` TEXT NOT NULL,
                    `syncedLyrics` TEXT,
                    `plainLyrics` TEXT,
                    `isInstrumental` INTEGER NOT NULL,
                    `found` INTEGER NOT NULL,
                    `fetchedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`trackId`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `artwork_cache` (
                    `lookupKey` TEXT NOT NULL,
                    `artworkUrl` TEXT,
                    `fetchedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`lookupKey`)
                )
                """.trimIndent(),
            )
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""
                CREATE TABLE playlist_tracks_new (
                    playlistId INTEGER NOT NULL, trackId TEXT NOT NULL,
                    position INTEGER NOT NULL, addedAt INTEGER NOT NULL, occurrence INTEGER NOT NULL,
                    PRIMARY KEY (playlistId, trackId, occurrence),
                    FOREIGN KEY (playlistId) REFERENCES playlists(id) ON DELETE CASCADE,
                    FOREIGN KEY (trackId) REFERENCES tracks(id) ON DELETE CASCADE
                )
            """.trimIndent())
            db.execSQL("INSERT INTO playlist_tracks_new SELECT playlistId, trackId, position, addedAt, 0 FROM playlist_tracks")
            db.execSQL("DROP TABLE playlist_tracks")
            db.execSQL("ALTER TABLE playlist_tracks_new RENAME TO playlist_tracks")
            db.execSQL("CREATE INDEX index_playlist_tracks_playlistId ON playlist_tracks(playlistId)")
            db.execSQL("CREATE INDEX index_playlist_tracks_trackId ON playlist_tracks(trackId)")
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PulseDatabase =
        Room.databaseBuilder(
            context,
            PulseDatabase::class.java,
            "pulse_music.db",
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()

    @Provides
    fun provideLibraryDao(database: PulseDatabase): LibraryDao = database.libraryDao()

    @Provides
    fun providePlaylistDao(database: PulseDatabase): PlaylistDao = database.playlistDao()

    @Provides
    fun provideHistoryDao(database: PulseDatabase): HistoryDao = database.historyDao()

    @Provides
    fun provideLyricsDao(database: PulseDatabase): LyricsDao = database.lyricsDao()

    @Provides
    fun provideArtworkCacheDao(database: PulseDatabase): ArtworkCacheDao = database.artworkCacheDao()
}
