package com.pulse.music.ui.detail;

import androidx.lifecycle.SavedStateHandle;
import com.pulse.music.data.repository.CatalogRepository;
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
public final class ArtistDetailViewModel_Factory implements Factory<ArtistDetailViewModel> {
  private final Provider<SavedStateHandle> savedStateHandleProvider;

  private final Provider<CatalogRepository> catalogRepositoryProvider;

  private ArtistDetailViewModel_Factory(Provider<SavedStateHandle> savedStateHandleProvider,
      Provider<CatalogRepository> catalogRepositoryProvider) {
    this.savedStateHandleProvider = savedStateHandleProvider;
    this.catalogRepositoryProvider = catalogRepositoryProvider;
  }

  @Override
  public ArtistDetailViewModel get() {
    return newInstance(savedStateHandleProvider.get(), catalogRepositoryProvider.get());
  }

  public static ArtistDetailViewModel_Factory create(
      Provider<SavedStateHandle> savedStateHandleProvider,
      Provider<CatalogRepository> catalogRepositoryProvider) {
    return new ArtistDetailViewModel_Factory(savedStateHandleProvider, catalogRepositoryProvider);
  }

  public static ArtistDetailViewModel newInstance(SavedStateHandle savedStateHandle,
      CatalogRepository catalogRepository) {
    return new ArtistDetailViewModel(savedStateHandle, catalogRepository);
  }
}
