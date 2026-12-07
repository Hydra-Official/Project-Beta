package com.pulse.music.ui.player;

import com.pulse.music.data.repository.LibraryRepository;
import com.pulse.music.playback.PlaybackController;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata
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
public final class PlayerViewModel_Factory implements Factory<PlayerViewModel> {
  private final Provider<PlaybackController> playbackControllerProvider;

  private final Provider<LibraryRepository> libraryRepositoryProvider;

  private PlayerViewModel_Factory(Provider<PlaybackController> playbackControllerProvider,
      Provider<LibraryRepository> libraryRepositoryProvider) {
    this.playbackControllerProvider = playbackControllerProvider;
    this.libraryRepositoryProvider = libraryRepositoryProvider;
  }

  @Override
  public PlayerViewModel get() {
    return newInstance(playbackControllerProvider.get(), libraryRepositoryProvider.get());
  }

  public static PlayerViewModel_Factory create(
      Provider<PlaybackController> playbackControllerProvider,
      Provider<LibraryRepository> libraryRepositoryProvider) {
    return new PlayerViewModel_Factory(playbackControllerProvider, libraryRepositoryProvider);
  }

  public static PlayerViewModel newInstance(PlaybackController playbackController,
      LibraryRepository libraryRepository) {
    return new PlayerViewModel(playbackController, libraryRepository);
  }
}
