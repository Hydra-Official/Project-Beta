package com.pulse.music.data.repository;

import com.pulse.music.data.local.db.HistoryDao;
import com.pulse.music.data.local.db.LibraryDao;
import com.pulse.music.data.local.db.PlaylistDao;
import com.pulse.music.data.local.mediastore.LocalAudioSource;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata
@DaggerGenerated
@Generated(
    value = "dagger.internal.codegen.ComponentProcessor",
    comments = "https://dagger.dev"
)
@SuppressWarnings({
    "unchecked",
    "rawtypes",
    "KotlinInternal",
    "KotlinInternalInJava",
    "cast",
    "deprecation",
    "nullness:initialization.field.uninitialized"
})
public final class DefaultLibraryRepository_Factory implements Factory<DefaultLibraryRepository> {
  private final Provider<LibraryDao> libraryDaoProvider;

  private final Provider<PlaylistDao> playlistDaoProvider;

  private final Provider<HistoryDao> historyDaoProvider;

  private final Provider<LocalAudioSource> localAudioSourceProvider;

  private DefaultLibraryRepository_Factory(Provider<LibraryDao> libraryDaoProvider,
      Provider<PlaylistDao> playlistDaoProvider, Provider<HistoryDao> historyDaoProvider,
      Provider<LocalAudioSource> localAudioSourceProvider) {
    this.libraryDaoProvider = libraryDaoProvider;
    this.playlistDaoProvider = playlistDaoProvider;
    this.historyDaoProvider = historyDaoProvider;
    this.localAudioSourceProvider = localAudioSourceProvider;
  }

  @Override
  public DefaultLibraryRepository get() {
    return newInstance(libraryDaoProvider.get(), playlistDaoProvider.get(), historyDaoProvider.get(), localAudioSourceProvider.get());
  }

  public static DefaultLibraryRepository_Factory create(Provider<LibraryDao> libraryDaoProvider,
      Provider<PlaylistDao> playlistDaoProvider, Provider<HistoryDao> historyDaoProvider,
      Provider<LocalAudioSource> localAudioSourceProvider) {
    return new DefaultLibraryRepository_Factory(libraryDaoProvider, playlistDaoProvider, historyDaoProvider, localAudioSourceProvider);
  }

  public static DefaultLibraryRepository newInstance(LibraryDao libraryDao, PlaylistDao playlistDao,
      HistoryDao historyDao, LocalAudioSource localAudioSource) {
    return new DefaultLibraryRepository(libraryDao, playlistDao, historyDao, localAudioSource);
  }
}
