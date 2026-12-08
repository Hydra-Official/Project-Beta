package com.pulse.music.data.repository;

import com.pulse.music.data.catalog.OnlineCatalog;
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
public final class DefaultCatalogRepository_Factory implements Factory<DefaultCatalogRepository> {
  private final Provider<OnlineCatalog> onlineProvider;

  private final Provider<LibraryRepository> libraryRepositoryProvider;

  private DefaultCatalogRepository_Factory(Provider<OnlineCatalog> onlineProvider,
      Provider<LibraryRepository> libraryRepositoryProvider) {
    this.onlineProvider = onlineProvider;
    this.libraryRepositoryProvider = libraryRepositoryProvider;
  }

  @Override
  public DefaultCatalogRepository get() {
    return newInstance(onlineProvider.get(), libraryRepositoryProvider.get());
  }

  public static DefaultCatalogRepository_Factory create(Provider<OnlineCatalog> onlineProvider,
      Provider<LibraryRepository> libraryRepositoryProvider) {
    return new DefaultCatalogRepository_Factory(onlineProvider, libraryRepositoryProvider);
  }

  public static DefaultCatalogRepository newInstance(OnlineCatalog online,
      LibraryRepository libraryRepository) {
    return new DefaultCatalogRepository(online, libraryRepository);
  }
}
