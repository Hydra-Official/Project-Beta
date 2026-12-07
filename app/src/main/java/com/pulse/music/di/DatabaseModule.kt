package com.pulse.music.di

import android.content.Context
import androidx.room.Room
import com.pulse.music.data.local.db.HistoryDao
import com.pulse.music.data.local.db.LibraryDao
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

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PulseDatabase =
        Room.databaseBuilder(
            context,
            PulseDatabase::class.java,
            "pulse_music.db",
        ).build()

    @Provides
    fun provideLibraryDao(database: PulseDatabase): LibraryDao = database.libraryDao()

    @Provides
    fun providePlaylistDao(database: PulseDatabase): PlaylistDao = database.playlistDao()

    @Provides
    fun provideHistoryDao(database: PulseDatabase): HistoryDao = database.historyDao()
}
