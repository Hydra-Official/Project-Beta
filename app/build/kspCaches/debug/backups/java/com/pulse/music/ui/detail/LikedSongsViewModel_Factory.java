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
public final class LikedSongsViewModel_Factory implements Factory<LikedSongsViewModel> {
  private final Provider<LibraryRepository> libraryRepositoryProvider;

  private LikedSongsViewModel_Factory(Provider<LibraryRepository> libraryRepositoryProvider) {
    this.libraryRepositoryProvider = libraryRepositoryProvider;
  }

  @Override
  public LikedSongsViewModel get() {
    return newInstance(libraryRepositoryProvider.get());
  }

  public static LikedSongsViewModel_Factory create(
      Provider<LibraryRepository> libraryRepositoryProvider) {
    return new LikedSongsViewModel_Factory(libraryRepositoryProvider);
  }

  public static LikedSongsViewModel newInstance(LibraryRepository libraryRepository) {
    return new LikedSongsViewModel(libraryRepository);
  }
}
