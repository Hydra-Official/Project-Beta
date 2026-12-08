package com.pulse.music.playback;

import androidx.media3.datasource.cache.SimpleCache;
import com.pulse.music.data.catalog.OnlineCatalog;
import dagger.MembersInjector;
import dagger.internal.DaggerGenerated;
import dagger.internal.InjectedFieldSignature;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import javax.annotation.processing.Generated;
import okhttp3.OkHttpClient;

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
public final class PulsePlaybackService_MembersInjector implements MembersInjector<PulsePlaybackService> {
  private final Provider<OkHttpClient> okHttpClientProvider;

  private final Provider<SimpleCache> audioCacheProvider;

  private final Provider<OnlineCatalog> onlineCatalogProvider;

  private PulsePlaybackService_MembersInjector(Provider<OkHttpClient> okHttpClientProvider,
      Provider<SimpleCache> audioCacheProvider, Provider<OnlineCatalog> onlineCatalogProvider) {
    this.okHttpClientProvider = okHttpClientProvider;
    this.audioCacheProvider = audioCacheProvider;
    this.onlineCatalogProvider = onlineCatalogProvider;
  }

  @Override
  public void injectMembers(PulsePlaybackService instance) {
    injectOkHttpClient(instance, okHttpClientProvider.get());
    injectAudioCache(instance, audioCacheProvider.get());
    injectOnlineCatalog(instance, onlineCatalogProvider.get());
  }

  public static MembersInjector<PulsePlaybackService> create(
      Provider<OkHttpClient> okHttpClientProvider, Provider<SimpleCache> audioCacheProvider,
      Provider<OnlineCatalog> onlineCatalogProvider) {
    return new PulsePlaybackService_MembersInjector(okHttpClientProvider, audioCacheProvider, onlineCatalogProvider);
  }

  @InjectedFieldSignature("com.pulse.music.playback.PulsePlaybackService.okHttpClient")
  public static void injectOkHttpClient(PulsePlaybackService instance, OkHttpClient okHttpClient) {
    instance.okHttpClient = okHttpClient;
  }

  @InjectedFieldSignature("com.pulse.music.playback.PulsePlaybackService.audioCache")
  public static void injectAudioCache(PulsePlaybackService instance, SimpleCache audioCache) {
    instance.audioCache = audioCache;
  }

  @InjectedFieldSignature("com.pulse.music.playback.PulsePlaybackService.onlineCatalog")
  public static void injectOnlineCatalog(PulsePlaybackService instance,
      OnlineCatalog onlineCatalog) {
    instance.onlineCatalog = onlineCatalog;
  }
}
