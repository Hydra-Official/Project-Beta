package com.pulse.music.ui.detail;

import androidx.lifecycle.SavedStateHandle;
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
public final class UserPlaylistDetailViewModel_Factory implements Factory<UserPlaylistDetailViewModel> {
  private final Provider<SavedStateHandle> savedStateHandleProvider;

  private final Provider<LibraryRepository> libraryRepositoryProvider;

  private UserPlaylistDetailViewModel_Factory(Provider<SavedStateHandle> savedStateHandleProvider,
      Provider<LibraryRepository> libraryRepositoryProvider) {
    this.savedStateHandleProvider = savedStateHandleProvider;
    this.libraryRepositoryProvider = libraryRepositoryProvider;
  }

  @Override
  public UserPlaylistDetailViewModel get() {
    return newInstance(savedStateHandleProvider.get(), libraryRepositoryProvider.get());
  }

  public static UserPlaylistDetailViewModel_Factory create(
      Provider<SavedStateHandle> savedStateHandleProvider,
      Provider<LibraryRepository> libraryRepositoryProvider) {
    return new UserPlaylistDetailViewModel_Factory(savedStateHandleProvider, libraryRepositoryProvider);
  }

  public static UserPlaylistDetailViewModel newInstance(SavedStateHandle savedStateHandle,
      LibraryRepository libraryRepository) {
    return new UserPlaylistDetailViewModel(savedStateHandle, libraryRepository);
  }
}
