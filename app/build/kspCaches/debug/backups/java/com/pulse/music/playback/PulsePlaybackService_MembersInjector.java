package com.pulse.music.playback;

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

  private PulsePlaybackService_MembersInjector(Provider<OkHttpClient> okHttpClientProvider) {
    this.okHttpClientProvider = okHttpClientProvider;
  }

  @Override
  public void injectMembers(PulsePlaybackService instance) {
    injectOkHttpClient(instance, okHttpClientProvider.get());
  }

  public static MembersInjector<PulsePlaybackService> create(
      Provider<OkHttpClient> okHttpClientProvider) {
    return new PulsePlaybackService_MembersInjector(okHttpClientProvider);
  }

  @InjectedFieldSignature("com.pulse.music.playback.PulsePlaybackService.okHttpClient")
  public static void injectOkHttpClient(PulsePlaybackService instance, OkHttpClient okHttpClient) {
    instance.okHttpClient = okHttpClient;
  }
}
