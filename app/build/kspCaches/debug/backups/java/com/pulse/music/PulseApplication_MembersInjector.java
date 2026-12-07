package com.pulse.music;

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
public final class PulseApplication_MembersInjector implements MembersInjector<PulseApplication> {
  private final Provider<OkHttpClient> okHttpClientProvider;

  private PulseApplication_MembersInjector(Provider<OkHttpClient> okHttpClientProvider) {
    this.okHttpClientProvider = okHttpClientProvider;
  }

  @Override
  public void injectMembers(PulseApplication instance) {
    injectOkHttpClient(instance, okHttpClientProvider.get());
  }

  public static MembersInjector<PulseApplication> create(
      Provider<OkHttpClient> okHttpClientProvider) {
    return new PulseApplication_MembersInjector(okHttpClientProvider);
  }

  @InjectedFieldSignature("com.pulse.music.PulseApplication.okHttpClient")
  public static void injectOkHttpClient(PulseApplication instance, OkHttpClient okHttpClient) {
    instance.okHttpClient = okHttpClient;
  }
}
