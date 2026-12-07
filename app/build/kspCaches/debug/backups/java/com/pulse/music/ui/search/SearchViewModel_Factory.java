package com.pulse.music.ui.search;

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
public final class SearchViewModel_Factory implements Factory<SearchViewModel> {
  private final Provider<CatalogRepository> catalogRepositoryProvider;

  private SearchViewModel_Factory(Provider<CatalogRepository> catalogRepositoryProvider) {
    this.catalogRepositoryProvider = catalogRepositoryProvider;
  }

  @Override
  public SearchViewModel get() {
    return newInstance(catalogRepositoryProvider.get());
  }

  public static SearchViewModel_Factory create(
      Provider<CatalogRepository> catalogRepositoryProvider) {
    return new SearchViewModel_Factory(catalogRepositoryProvider);
  }

  public static SearchViewModel newInstance(CatalogRepository catalogRepository) {
    return new SearchViewModel(catalogRepository);
  }
}
