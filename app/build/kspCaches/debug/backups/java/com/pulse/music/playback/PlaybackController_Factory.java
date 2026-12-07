package com.pulse.music.playback;

import android.content.Context;
import com.pulse.music.data.repository.LibraryRepository;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata("dagger.hilt.android.qualifiers.ApplicationContext")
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
public final class PlaybackController_Factory implements Factory<PlaybackController> {
  private final Provider<Context> contextProvider;

  private final Provider<LibraryRepository> libraryRepositoryProvider;

  private PlaybackController_Factory(Provider<Context> contextProvider,
      Provider<LibraryRepository> libraryRepositoryProvider) {
    this.contextProvider = contextProvider;
    this.libraryRepositoryProvider = libraryRepositoryProvider;
  }

  @Override
  public PlaybackController get() {
    return newInstance(contextProvider.get(), libraryRepositoryProvider.get());
  }

  public static PlaybackController_Factory create(Provider<Context> contextProvider,
      Provider<LibraryRepository> libraryRepositoryProvider) {
    return new PlaybackController_Factory(contextProvider, libraryRepositoryProvider);
  }

  public static PlaybackController newInstance(Context context,
      LibraryRepository libraryRepository) {
    return new PlaybackController(context, libraryRepository);
  }
}
