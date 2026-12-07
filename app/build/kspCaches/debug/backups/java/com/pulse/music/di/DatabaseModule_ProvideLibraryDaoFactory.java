package com.pulse.music.di;

import com.pulse.music.data.local.db.LibraryDao;
import com.pulse.music.data.local.db.PulseDatabase;
import dagger.internal.DaggerGenerated;
import dagger.internal.Factory;
import dagger.internal.Preconditions;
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
public final class DatabaseModule_ProvideLibraryDaoFactory implements Factory<LibraryDao> {
  private final Provider<PulseDatabase> databaseProvider;

  private DatabaseModule_ProvideLibraryDaoFactory(Provider<PulseDatabase> databaseProvider) {
    this.databaseProvider = databaseProvider;
  }

  @Override
  public LibraryDao get() {
    return provideLibraryDao(databaseProvider.get());
  }

  public static DatabaseModule_ProvideLibraryDaoFactory create(
      Provider<PulseDatabase> databaseProvider) {
    return new DatabaseModule_ProvideLibraryDaoFactory(databaseProvider);
  }

  public static LibraryDao provideLibraryDao(PulseDatabase database) {
    return Preconditions.checkNotNullFromProvides(DatabaseModule.INSTANCE.provideLibraryDao(database));
  }
}
