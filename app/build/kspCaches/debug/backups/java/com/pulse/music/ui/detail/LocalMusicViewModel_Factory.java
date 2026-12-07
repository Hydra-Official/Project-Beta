package com.pulse.music.ui.detail;

import com.pulse.music.data.repository.LibraryRepository;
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
public final class LocalMusicViewModel_Factory implements Factory<LocalMusicViewModel> {
  private final Provider<LibraryRepository> libraryRepositoryProvider;

  private LocalMusicViewModel_Factory(Provider<LibraryRepository> libraryRepositoryProvider) {
    this.libraryRepositoryProvider = libraryRepositoryProvider;
  }

  @Override
  public LocalMusicViewModel get() {
    return newInstance(libraryRepositoryProvider.get());
  }

  public static LocalMusicViewModel_Factory create(
      Provider<LibraryRepository> libraryRepositoryProvider) {
    return new LocalMusicViewModel_Factory(libraryRepositoryProvider);
  }

  public static LocalMusicViewModel newInstance(LibraryRepository libraryRepository) {
    return new LocalMusicViewModel(libraryRepository);
  }
}
