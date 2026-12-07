package com.pulse.music.ui.home;

import com.pulse.music.data.repository.CatalogRepository;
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
public final class HomeViewModel_Factory implements Factory<HomeViewModel> {
  private final Provider<CatalogRepository> catalogRepositoryProvider;

  private final Provider<LibraryRepository> libraryRepositoryProvider;

  private HomeViewModel_Factory(Provider<CatalogRepository> catalogRepositoryProvider,
      Provider<LibraryRepository> libraryRepositoryProvider) {
    this.catalogRepositoryProvider = catalogRepositoryProvider;
    this.libraryRepositoryProvider = libraryRepositoryProvider;
  }

  @Override
  public HomeViewModel get() {
    return newInstance(catalogRepositoryProvider.get(), libraryRepositoryProvider.get());
  }

  public static HomeViewModel_Factory create(Provider<CatalogRepository> catalogRepositoryProvider,
      Provider<LibraryRepository> libraryRepositoryProvider) {
    return new HomeViewModel_Factory(catalogRepositoryProvider, libraryRepositoryProvider);
  }

  public static HomeViewModel newInstance(CatalogRepository catalogRepository,
      LibraryRepository libraryRepository) {
    return new HomeViewModel(catalogRepository, libraryRepository);
  }
}
