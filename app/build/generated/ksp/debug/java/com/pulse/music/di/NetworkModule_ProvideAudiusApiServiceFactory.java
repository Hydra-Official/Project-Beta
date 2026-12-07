package com.pulse.music.di;

import com.pulse.music.data.remote.AudiusApiService;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;
import retrofit2.Retrofit;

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
public final class NetworkModule_ProvideAudiusApiServiceFactory implements Factory<AudiusApiService> {
  private final Provider<Retrofit> retrofitProvider;

  private NetworkModule_ProvideAudiusApiServiceFactory(Provider<Retrofit> retrofitProvider) {
    this.retrofitProvider = retrofitProvider;
  }

  @Override
  public AudiusApiService get() {
    return provideAudiusApiService(retrofitProvider.get());
  }

  public static NetworkModule_ProvideAudiusApiServiceFactory create(
      Provider<Retrofit> retrofitProvider) {
    return new NetworkModule_ProvideAudiusApiServiceFactory(retrofitProvider);
  }

  public static AudiusApiService provideAudiusApiService(Retrofit retrofit) {
    return Preconditions.checkNotNullFromProvides(NetworkModule.INSTANCE.provideAudiusApiService(retrofit));
  }
}
