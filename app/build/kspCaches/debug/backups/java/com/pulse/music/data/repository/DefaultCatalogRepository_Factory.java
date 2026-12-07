package com.pulse.music.data.repository;

import com.pulse.music.data.local.mediastore.LocalAudioSource;
import com.pulse.music.data.remote.AudiusApiService;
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
  private final Provider<AudiusApiService> apiProvider;

  private final Provider<LocalAudioSource> localAudioSourceProvider;

  private DefaultCatalogRepository_Factory(Provider<AudiusApiService> apiProvider,
      Provider<LocalAudioSource> localAudioSourceProvider) {
    this.apiProvider = apiProvider;
    this.localAudioSourceProvider = localAudioSourceProvider;
  }

  @Override
  public DefaultCatalogRepository get() {
    return newInstance(apiProvider.get(), localAudioSourceProvider.get());
  }

  public static DefaultCatalogRepository_Factory create(Provider<AudiusApiService> apiProvider,
      Provider<LocalAudioSource> localAudioSourceProvider) {
    return new DefaultCatalogRepository_Factory(apiProvider, localAudioSourceProvider);
  }

  public static DefaultCatalogRepository newInstance(AudiusApiService api,
      LocalAudioSource localAudioSource) {
    return new DefaultCatalogRepository(api, localAudioSource);
  }
}
