package com.pulse.music.data.local.mediastore;

import android.content.Context;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Provider;
import dagger.internal.QualifierMetadata;
import dagger.internal.ScopeMetadata;
import javax.annotation.processing.Generated;

@ScopeMetadata("javax.inject.Singleton")
@QualifierMetadata("dagger.hilt.android.qualifiers.ApplicationContext")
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
public final class LocalAudioScanner_Factory implements Factory<LocalAudioScanner> {
  private final Provider<Context> contextProvider;

  private LocalAudioScanner_Factory(Provider<Context> contextProvider) {
    this.contextProvider = contextProvider;
  }

  @Override
  public LocalAudioScanner get() {
    return newInstance(contextProvider.get());
  }

  public static LocalAudioScanner_Factory create(Provider<Context> contextProvider) {
    return new LocalAudioScanner_Factory(contextProvider);
  }

  public static LocalAudioScanner newInstance(Context context) {
    return new LocalAudioScanner(context);
  }
}
