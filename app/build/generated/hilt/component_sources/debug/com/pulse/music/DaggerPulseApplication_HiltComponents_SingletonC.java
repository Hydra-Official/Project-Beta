package com.pulse.music;

import android.app.Activity;
import android.app.Service;
import android.view.View;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import androidx.media3.datasource.cache.SimpleCache;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.pulse.music.data.catalog.OnlineCatalog;
import com.pulse.music.data.local.db.ArtworkCacheDao;
import com.pulse.music.data.local.db.HistoryDao;
import com.pulse.music.data.local.db.LibraryDao;
import com.pulse.music.data.local.db.LyricsDao;
import com.pulse.music.data.local.db.PlaylistDao;
import com.pulse.music.data.local.db.PulseDatabase;
import com.pulse.music.data.local.mediastore.LocalAudioScanner;
import com.pulse.music.data.remote.DefaultArtworkEnricher;
import com.pulse.music.data.remote.LrclibApiService;
import com.pulse.music.data.remote.MusicBrainzApiService;
import com.pulse.music.data.repository.DefaultCatalogRepository;
import com.pulse.music.data.repository.DefaultLibraryRepository;
import com.pulse.music.data.repository.DefaultLyricsRepository;
import com.pulse.music.di.DatabaseModule_ProvideArtworkCacheDaoFactory;
import com.pulse.music.di.DatabaseModule_ProvideDatabaseFactory;
import com.pulse.music.di.DatabaseModule_ProvideHistoryDaoFactory;
import com.pulse.music.di.DatabaseModule_ProvideLibraryDaoFactory;
import com.pulse.music.di.DatabaseModule_ProvideLyricsDaoFactory;
import com.pulse.music.di.DatabaseModule_ProvidePlaylistDaoFactory;
import com.pulse.music.di.NetworkModule_ProvideAudioCacheFactory;
import com.pulse.music.di.NetworkModule_ProvideJsonFactory;
import com.pulse.music.di.NetworkModule_ProvideLrclibApiServiceFactory;
import com.pulse.music.di.NetworkModule_ProvideMusicBrainzApiServiceFactory;
import com.pulse.music.di.NetworkModule_ProvideOkHttpClientFactory;
import com.pulse.music.di.NetworkModule_ProvideOnlineCatalogFactory;
import com.pulse.music.playback.PlaybackController;
import com.pulse.music.playback.PulsePlaybackService;
import com.pulse.music.playback.PulsePlaybackService_MembersInjector;
import com.pulse.music.ui.detail.ArtistDetailViewModel;
import com.pulse.music.ui.detail.ArtistDetailViewModel_HiltModules;
import com.pulse.music.ui.detail.ArtistDetailViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.pulse.music.ui.detail.ArtistDetailViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.pulse.music.ui.detail.CatalogCollectionViewModel;
import com.pulse.music.ui.detail.CatalogCollectionViewModel_HiltModules;
import com.pulse.music.ui.detail.CatalogCollectionViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.pulse.music.ui.detail.CatalogCollectionViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.pulse.music.ui.detail.LikedSongsViewModel;
import com.pulse.music.ui.detail.LikedSongsViewModel_HiltModules;
import com.pulse.music.ui.detail.LikedSongsViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.pulse.music.ui.detail.LikedSongsViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.pulse.music.ui.detail.LocalMusicViewModel;
import com.pulse.music.ui.detail.LocalMusicViewModel_HiltModules;
import com.pulse.music.ui.detail.LocalMusicViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.pulse.music.ui.detail.LocalMusicViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.pulse.music.ui.detail.RecentlyPlayedViewModel;
import com.pulse.music.ui.detail.RecentlyPlayedViewModel_HiltModules;
import com.pulse.music.ui.detail.RecentlyPlayedViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.pulse.music.ui.detail.RecentlyPlayedViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.pulse.music.ui.detail.UserPlaylistDetailViewModel;
import com.pulse.music.ui.detail.UserPlaylistDetailViewModel_HiltModules;
import com.pulse.music.ui.detail.UserPlaylistDetailViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.pulse.music.ui.detail.UserPlaylistDetailViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.pulse.music.ui.home.HomeViewModel;
import com.pulse.music.ui.home.HomeViewModel_HiltModules;
import com.pulse.music.ui.home.HomeViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.pulse.music.ui.home.HomeViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.pulse.music.ui.library.LibraryViewModel;
import com.pulse.music.ui.library.LibraryViewModel_HiltModules;
import com.pulse.music.ui.library.LibraryViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.pulse.music.ui.library.LibraryViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.pulse.music.ui.player.PlayerViewModel;
import com.pulse.music.ui.player.PlayerViewModel_HiltModules;
import com.pulse.music.ui.player.PlayerViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.pulse.music.ui.player.PlayerViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import com.pulse.music.ui.search.SearchViewModel;
import com.pulse.music.ui.search.SearchViewModel_HiltModules;
import com.pulse.music.ui.search.SearchViewModel_HiltModules_BindsModule_Binds_LazyMapKey;
import com.pulse.music.ui.search.SearchViewModel_HiltModules_KeyModule_Provide_LazyMapKey;
import dagger.hilt.android.ActivityRetainedLifecycle;
import dagger.hilt.android.ViewModelLifecycle;
import dagger.hilt.android.internal.builders.ActivityComponentBuilder;
import dagger.hilt.android.internal.builders.ActivityRetainedComponentBuilder;
import dagger.hilt.android.internal.builders.FragmentComponentBuilder;
import dagger.hilt.android.internal.builders.ServiceComponentBuilder;
import dagger.hilt.android.internal.builders.ViewComponentBuilder;
import dagger.hilt.android.internal.builders.ViewModelComponentBuilder;
import dagger.hilt.android.internal.builders.ViewWithFragmentComponentBuilder;
import dagger.hilt.android.internal.lifecycle.DefaultViewModelFactories;
import dagger.hilt.android.internal.lifecycle.DefaultViewModelFactories_InternalFactoryFactory_Factory;
import dagger.hilt.android.internal.managers.ActivityRetainedComponentManager_LifecycleModule_ProvideActivityRetainedLifecycleFactory;
import dagger.hilt.android.internal.managers.SavedStateHandleHolder;
import dagger.hilt.android.internal.modules.ApplicationContextModule;
import dagger.hilt.android.internal.modules.ApplicationContextModule_ProvideContextFactory;
import dagger.internal.DaggerGenerated;
import dagger.internal.DoubleCheck;
import dagger.internal.LazyClassKeyMap;
import dagger.internal.Preconditions;
import dagger.internal.Provider;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;
import kotlinx.serialization.json.Json;
import okhttp3.OkHttpClient;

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
public final class DaggerPulseApplication_HiltComponents_SingletonC {
  private DaggerPulseApplication_HiltComponents_SingletonC() {
  }

  public static Builder builder() {
    return new Builder();
  }

  public static final class Builder {
    private ApplicationContextModule applicationContextModule;

    private Builder() {
    }

    public Builder applicationContextModule(ApplicationContextModule applicationContextModule) {
      this.applicationContextModule = Preconditions.checkNotNull(applicationContextModule);
      return this;
    }

    public PulseApplication_HiltComponents.SingletonC build() {
      Preconditions.checkBuilderRequirement(applicationContextModule, ApplicationContextModule.class);
      return new ComponentImpl(applicationContextModule);
    }
  }

  private static final class ActivityRetainedCBuilder implements PulseApplication_HiltComponents.ActivityRetainedC.Builder {
    private final ComponentImpl componentImpl;

    private SavedStateHandleHolder savedStateHandleHolder;

    private ActivityRetainedCBuilder(ComponentImpl componentImpl) {
      this.componentImpl = componentImpl;
    }

    @Override
    public ActivityRetainedCBuilder savedStateHandleHolder(
        SavedStateHandleHolder savedStateHandleHolder) {
      this.savedStateHandleHolder = Preconditions.checkNotNull(savedStateHandleHolder);
      return this;
    }

    @Override
    public PulseApplication_HiltComponents.ActivityRetainedC build() {
      Preconditions.checkBuilderRequirement(savedStateHandleHolder, SavedStateHandleHolder.class);
      return new ActivityRetainedCImpl(componentImpl, savedStateHandleHolder);
    }
  }

  private static final class ActivityCBuilder implements PulseApplication_HiltComponents.ActivityC.Builder {
    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private Activity activity;

    private ActivityCBuilder(ComponentImpl componentImpl,
        ActivityRetainedCImpl activityRetainedCImpl) {
      this.componentImpl = componentImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
    }

    @Override
    public ActivityCBuilder activity(Activity activity) {
      this.activity = Preconditions.checkNotNull(activity);
      return this;
    }

    @Override
    public PulseApplication_HiltComponents.ActivityC build() {
      Preconditions.checkBuilderRequirement(activity, Activity.class);
      return new ActivityCImpl(componentImpl, activityRetainedCImpl, activity);
    }
  }

  private static final class FragmentCBuilder implements PulseApplication_HiltComponents.FragmentC.Builder {
    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private Fragment fragment;

    private FragmentCBuilder(ComponentImpl componentImpl,
        ActivityRetainedCImpl activityRetainedCImpl, ActivityCImpl activityCImpl) {
      this.componentImpl = componentImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;
    }

    @Override
    public FragmentCBuilder fragment(Fragment fragment) {
      this.fragment = Preconditions.checkNotNull(fragment);
      return this;
    }

    @Override
    public PulseApplication_HiltComponents.FragmentC build() {
      Preconditions.checkBuilderRequirement(fragment, Fragment.class);
      return new FragmentCImpl(componentImpl, activityRetainedCImpl, activityCImpl, fragment);
    }
  }

  private static final class ViewWithFragmentCBuilder implements PulseApplication_HiltComponents.ViewWithFragmentC.Builder {
    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private final FragmentCImpl fragmentCImpl;

    private View view;

    private ViewWithFragmentCBuilder(ComponentImpl componentImpl,
        ActivityRetainedCImpl activityRetainedCImpl, ActivityCImpl activityCImpl,
        FragmentCImpl fragmentCImpl) {
      this.componentImpl = componentImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;
      this.fragmentCImpl = fragmentCImpl;
    }

    @Override
    public ViewWithFragmentCBuilder view(View view) {
      this.view = Preconditions.checkNotNull(view);
      return this;
    }

    @Override
    public PulseApplication_HiltComponents.ViewWithFragmentC build() {
      Preconditions.checkBuilderRequirement(view, View.class);
      return new ViewWithFragmentCImpl(componentImpl, activityRetainedCImpl, activityCImpl, fragmentCImpl, view);
    }
  }

  private static final class ViewCBuilder implements PulseApplication_HiltComponents.ViewC.Builder {
    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private View view;

    private ViewCBuilder(ComponentImpl componentImpl, ActivityRetainedCImpl activityRetainedCImpl,
        ActivityCImpl activityCImpl) {
      this.componentImpl = componentImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;
    }

    @Override
    public ViewCBuilder view(View view) {
      this.view = Preconditions.checkNotNull(view);
      return this;
    }

    @Override
    public PulseApplication_HiltComponents.ViewC build() {
      Preconditions.checkBuilderRequirement(view, View.class);
      return new ViewCImpl(componentImpl, activityRetainedCImpl, activityCImpl, view);
    }
  }

  private static final class ViewModelCBuilder implements PulseApplication_HiltComponents.ViewModelC.Builder {
    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private SavedStateHandle savedStateHandle;

    private ViewModelLifecycle viewModelLifecycle;

    private ViewModelCBuilder(ComponentImpl componentImpl,
        ActivityRetainedCImpl activityRetainedCImpl) {
      this.componentImpl = componentImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
    }

    @Override
    public ViewModelCBuilder savedStateHandle(SavedStateHandle handle) {
      this.savedStateHandle = Preconditions.checkNotNull(handle);
      return this;
    }

    @Override
    public ViewModelCBuilder viewModelLifecycle(ViewModelLifecycle viewModelLifecycle) {
      this.viewModelLifecycle = Preconditions.checkNotNull(viewModelLifecycle);
      return this;
    }

    @Override
    public PulseApplication_HiltComponents.ViewModelC build() {
      Preconditions.checkBuilderRequirement(savedStateHandle, SavedStateHandle.class);
      Preconditions.checkBuilderRequirement(viewModelLifecycle, ViewModelLifecycle.class);
      return new ViewModelCImpl(componentImpl, activityRetainedCImpl, savedStateHandle, viewModelLifecycle);
    }
  }

  private static final class ServiceCBuilder implements PulseApplication_HiltComponents.ServiceC.Builder {
    private final ComponentImpl componentImpl;

    private Service service;

    private ServiceCBuilder(ComponentImpl componentImpl) {
      this.componentImpl = componentImpl;
    }

    @Override
    public ServiceCBuilder service(Service service) {
      this.service = Preconditions.checkNotNull(service);
      return this;
    }

    @Override
    public PulseApplication_HiltComponents.ServiceC build() {
      Preconditions.checkBuilderRequirement(service, Service.class);
      return new ServiceCImpl(componentImpl, service);
    }
  }

  private static final class ViewWithFragmentCImpl extends PulseApplication_HiltComponents.ViewWithFragmentC {
    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private final FragmentCImpl fragmentCImpl;

    private final ViewWithFragmentCImpl viewWithFragmentCImpl = this;

    ViewWithFragmentCImpl(ComponentImpl componentImpl, ActivityRetainedCImpl activityRetainedCImpl,
        ActivityCImpl activityCImpl, FragmentCImpl fragmentCImpl, View viewParam) {
      this.componentImpl = componentImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;
      this.fragmentCImpl = fragmentCImpl;


    }
  }

  private static final class FragmentCImpl extends PulseApplication_HiltComponents.FragmentC {
    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private final FragmentCImpl fragmentCImpl = this;

    FragmentCImpl(ComponentImpl componentImpl, ActivityRetainedCImpl activityRetainedCImpl,
        ActivityCImpl activityCImpl, Fragment fragmentParam) {
      this.componentImpl = componentImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;


    }

    @Override
    public DefaultViewModelFactories.InternalFactoryFactory getHiltInternalFactoryFactory() {
      return activityCImpl.getHiltInternalFactoryFactory();
    }

    @Override
    public ViewWithFragmentComponentBuilder viewWithFragmentComponentBuilder() {
      return new ViewWithFragmentCBuilder(componentImpl, activityRetainedCImpl, activityCImpl, fragmentCImpl);
    }
  }

  private static final class ViewCImpl extends PulseApplication_HiltComponents.ViewC {
    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl;

    private final ViewCImpl viewCImpl = this;

    ViewCImpl(ComponentImpl componentImpl, ActivityRetainedCImpl activityRetainedCImpl,
        ActivityCImpl activityCImpl, View viewParam) {
      this.componentImpl = componentImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.activityCImpl = activityCImpl;


    }
  }

  private static final class ActivityCImpl extends PulseApplication_HiltComponents.ActivityC {
    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ActivityCImpl activityCImpl = this;

    ActivityCImpl(ComponentImpl componentImpl, ActivityRetainedCImpl activityRetainedCImpl,
        Activity activityParam) {
      this.componentImpl = componentImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;


    }

    ImmutableMap keySetMapOfClassOfObjectAndBooleanBuilder() {
      ImmutableMap.Builder mapBuilder = ImmutableMap.<String, Boolean>builderWithExpectedSize(10);
      mapBuilder.put(ArtistDetailViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, ArtistDetailViewModel_HiltModules.KeyModule.provide());
      mapBuilder.put(CatalogCollectionViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, CatalogCollectionViewModel_HiltModules.KeyModule.provide());
      mapBuilder.put(HomeViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, HomeViewModel_HiltModules.KeyModule.provide());
      mapBuilder.put(LibraryViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, LibraryViewModel_HiltModules.KeyModule.provide());
      mapBuilder.put(LikedSongsViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, LikedSongsViewModel_HiltModules.KeyModule.provide());
      mapBuilder.put(LocalMusicViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, LocalMusicViewModel_HiltModules.KeyModule.provide());
      mapBuilder.put(PlayerViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, PlayerViewModel_HiltModules.KeyModule.provide());
      mapBuilder.put(RecentlyPlayedViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, RecentlyPlayedViewModel_HiltModules.KeyModule.provide());
      mapBuilder.put(SearchViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, SearchViewModel_HiltModules.KeyModule.provide());
      mapBuilder.put(UserPlaylistDetailViewModel_HiltModules_KeyModule_Provide_LazyMapKey.lazyClassKeyName, UserPlaylistDetailViewModel_HiltModules.KeyModule.provide());
      return mapBuilder.build();
    }

    @Override
    public void injectMainActivity(MainActivity mainActivity) {
    }

    @Override
    public DefaultViewModelFactories.InternalFactoryFactory getHiltInternalFactoryFactory() {
      return DefaultViewModelFactories_InternalFactoryFactory_Factory.newInstance(getViewModelKeys(), new ViewModelCBuilder(componentImpl, activityRetainedCImpl));
    }

    @Override
    public Map<Class<?>, Boolean> getViewModelKeys() {
      return LazyClassKeyMap.<Boolean>of(keySetMapOfClassOfObjectAndBooleanBuilder());
    }

    @Override
    public ViewModelComponentBuilder getViewModelComponentBuilder() {
      return new ViewModelCBuilder(componentImpl, activityRetainedCImpl);
    }

    @Override
    public FragmentComponentBuilder fragmentComponentBuilder() {
      return new FragmentCBuilder(componentImpl, activityRetainedCImpl, activityCImpl);
    }

    @Override
    public ViewComponentBuilder viewComponentBuilder() {
      return new ViewCBuilder(componentImpl, activityRetainedCImpl, activityCImpl);
    }
  }

  private static final class ViewModelCImpl extends PulseApplication_HiltComponents.ViewModelC {
    private final SavedStateHandle savedStateHandle;

    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl;

    private final ViewModelCImpl viewModelCImpl = this;

    Provider<ArtistDetailViewModel> artistDetailViewModelProvider;

    Provider<CatalogCollectionViewModel> catalogCollectionViewModelProvider;

    Provider<HomeViewModel> homeViewModelProvider;

    Provider<LibraryViewModel> libraryViewModelProvider;

    Provider<LikedSongsViewModel> likedSongsViewModelProvider;

    Provider<LocalMusicViewModel> localMusicViewModelProvider;

    Provider<PlayerViewModel> playerViewModelProvider;

    Provider<RecentlyPlayedViewModel> recentlyPlayedViewModelProvider;

    Provider<SearchViewModel> searchViewModelProvider;

    Provider<UserPlaylistDetailViewModel> userPlaylistDetailViewModelProvider;

    ViewModelCImpl(ComponentImpl componentImpl, ActivityRetainedCImpl activityRetainedCImpl,
        SavedStateHandle savedStateHandleParam, ViewModelLifecycle viewModelLifecycleParam) {
      this.componentImpl = componentImpl;
      this.activityRetainedCImpl = activityRetainedCImpl;
      this.savedStateHandle = savedStateHandleParam;
      initialize(savedStateHandleParam, viewModelLifecycleParam);

    }

    ImmutableMap hiltViewModelMapMapOfClassOfObjectAndProviderOfViewModelBuilder() {
      ImmutableMap.Builder mapBuilder = ImmutableMap.<String, javax.inject.Provider<ViewModel>>builderWithExpectedSize(10);
      mapBuilder.put(ArtistDetailViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (artistDetailViewModelProvider)));
      mapBuilder.put(CatalogCollectionViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (catalogCollectionViewModelProvider)));
      mapBuilder.put(HomeViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (homeViewModelProvider)));
      mapBuilder.put(LibraryViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (libraryViewModelProvider)));
      mapBuilder.put(LikedSongsViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (likedSongsViewModelProvider)));
      mapBuilder.put(LocalMusicViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (localMusicViewModelProvider)));
      mapBuilder.put(PlayerViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (playerViewModelProvider)));
      mapBuilder.put(RecentlyPlayedViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (recentlyPlayedViewModelProvider)));
      mapBuilder.put(SearchViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (searchViewModelProvider)));
      mapBuilder.put(UserPlaylistDetailViewModel_HiltModules_BindsModule_Binds_LazyMapKey.lazyClassKeyName, ((Provider) (userPlaylistDetailViewModelProvider)));
      return mapBuilder.build();
    }

    @SuppressWarnings("unchecked")
    private void initialize(final SavedStateHandle savedStateHandleParam,
        final ViewModelLifecycle viewModelLifecycleParam) {
      this.artistDetailViewModelProvider = new SwitchingProvider<>(componentImpl, activityRetainedCImpl, viewModelCImpl, 0);
      this.catalogCollectionViewModelProvider = new SwitchingProvider<>(componentImpl, activityRetainedCImpl, viewModelCImpl, 1);
      this.homeViewModelProvider = new SwitchingProvider<>(componentImpl, activityRetainedCImpl, viewModelCImpl, 2);
      this.libraryViewModelProvider = new SwitchingProvider<>(componentImpl, activityRetainedCImpl, viewModelCImpl, 3);
      this.likedSongsViewModelProvider = new SwitchingProvider<>(componentImpl, activityRetainedCImpl, viewModelCImpl, 4);
      this.localMusicViewModelProvider = new SwitchingProvider<>(componentImpl, activityRetainedCImpl, viewModelCImpl, 5);
      this.playerViewModelProvider = new SwitchingProvider<>(componentImpl, activityRetainedCImpl, viewModelCImpl, 6);
      this.recentlyPlayedViewModelProvider = new SwitchingProvider<>(componentImpl, activityRetainedCImpl, viewModelCImpl, 7);
      this.searchViewModelProvider = new SwitchingProvider<>(componentImpl, activityRetainedCImpl, viewModelCImpl, 8);
      this.userPlaylistDetailViewModelProvider = new SwitchingProvider<>(componentImpl, activityRetainedCImpl, viewModelCImpl, 9);
    }

    @Override
    public Map<Class<?>, javax.inject.Provider<ViewModel>> getHiltViewModelMap() {
      return LazyClassKeyMap.<javax.inject.Provider<ViewModel>>of(hiltViewModelMapMapOfClassOfObjectAndProviderOfViewModelBuilder());
    }

    @Override
    public Map<Class<?>, Object> getHiltViewModelAssistedMap() {
      return ImmutableMap.<Class<?>, Object>of();
    }

    private static final class SwitchingProvider<T> implements Provider<T> {
      private final ComponentImpl componentImpl;

      private final ActivityRetainedCImpl activityRetainedCImpl;

      private final ViewModelCImpl viewModelCImpl;

      private final int id;

      SwitchingProvider(ComponentImpl componentImpl, ActivityRetainedCImpl activityRetainedCImpl,
          ViewModelCImpl viewModelCImpl, int id) {
        this.componentImpl = componentImpl;
        this.activityRetainedCImpl = activityRetainedCImpl;
        this.viewModelCImpl = viewModelCImpl;
        this.id = id;
      }

      @Override
      @SuppressWarnings("unchecked")
      public T get() {
        switch (id) {
          case 0: // com.pulse.music.ui.detail.ArtistDetailViewModel
          return (T) new ArtistDetailViewModel(viewModelCImpl.savedStateHandle, componentImpl.defaultCatalogRepositoryProvider.get());

          case 1: // com.pulse.music.ui.detail.CatalogCollectionViewModel
          return (T) new CatalogCollectionViewModel(viewModelCImpl.savedStateHandle, componentImpl.defaultCatalogRepositoryProvider.get());

          case 2: // com.pulse.music.ui.home.HomeViewModel
          return (T) new HomeViewModel(componentImpl.defaultCatalogRepositoryProvider.get(), componentImpl.defaultLibraryRepositoryProvider.get());

          case 3: // com.pulse.music.ui.library.LibraryViewModel
          return (T) new LibraryViewModel(componentImpl.defaultLibraryRepositoryProvider.get());

          case 4: // com.pulse.music.ui.detail.LikedSongsViewModel
          return (T) new LikedSongsViewModel(componentImpl.defaultLibraryRepositoryProvider.get());

          case 5: // com.pulse.music.ui.detail.LocalMusicViewModel
          return (T) new LocalMusicViewModel(componentImpl.defaultLibraryRepositoryProvider.get());

          case 6: // com.pulse.music.ui.player.PlayerViewModel
          return (T) new PlayerViewModel(componentImpl.playbackControllerProvider.get(), componentImpl.defaultLibraryRepositoryProvider.get(), componentImpl.defaultLyricsRepositoryProvider.get(), componentImpl.defaultArtworkEnricherProvider.get());

          case 7: // com.pulse.music.ui.detail.RecentlyPlayedViewModel
          return (T) new RecentlyPlayedViewModel(componentImpl.defaultLibraryRepositoryProvider.get());

          case 8: // com.pulse.music.ui.search.SearchViewModel
          return (T) new SearchViewModel(componentImpl.defaultCatalogRepositoryProvider.get());

          case 9: // com.pulse.music.ui.detail.UserPlaylistDetailViewModel
          return (T) new UserPlaylistDetailViewModel(viewModelCImpl.savedStateHandle, componentImpl.defaultLibraryRepositoryProvider.get());

          default: throw new AssertionError(id);
        }
      }
    }
  }

  private static final class ActivityRetainedCImpl extends PulseApplication_HiltComponents.ActivityRetainedC {
    private final ComponentImpl componentImpl;

    private final ActivityRetainedCImpl activityRetainedCImpl = this;

    Provider<ActivityRetainedLifecycle> provideActivityRetainedLifecycleProvider;

    ActivityRetainedCImpl(ComponentImpl componentImpl,
        SavedStateHandleHolder savedStateHandleHolderParam) {
      this.componentImpl = componentImpl;

      initialize(savedStateHandleHolderParam);

    }

    @SuppressWarnings("unchecked")
    private void initialize(final SavedStateHandleHolder savedStateHandleHolderParam) {
      this.provideActivityRetainedLifecycleProvider = DoubleCheck.provider(new SwitchingProvider<ActivityRetainedLifecycle>(componentImpl, activityRetainedCImpl, 0));
    }

    @Override
    public ActivityComponentBuilder activityComponentBuilder() {
      return new ActivityCBuilder(componentImpl, activityRetainedCImpl);
    }

    @Override
    public ActivityRetainedLifecycle getActivityRetainedLifecycle() {
      return provideActivityRetainedLifecycleProvider.get();
    }

    private static final class SwitchingProvider<T> implements Provider<T> {
      private final ComponentImpl componentImpl;

      private final ActivityRetainedCImpl activityRetainedCImpl;

      private final int id;

      SwitchingProvider(ComponentImpl componentImpl, ActivityRetainedCImpl activityRetainedCImpl,
          int id) {
        this.componentImpl = componentImpl;
        this.activityRetainedCImpl = activityRetainedCImpl;
        this.id = id;
      }

      @Override
      @SuppressWarnings("unchecked")
      public T get() {
        switch (id) {
          case 0: // dagger.hilt.android.ActivityRetainedLifecycle
          return (T) ActivityRetainedComponentManager_LifecycleModule_ProvideActivityRetainedLifecycleFactory.provideActivityRetainedLifecycle();

          default: throw new AssertionError(id);
        }
      }
    }
  }

  private static final class ServiceCImpl extends PulseApplication_HiltComponents.ServiceC {
    private final ComponentImpl componentImpl;

    private final ServiceCImpl serviceCImpl = this;

    ServiceCImpl(ComponentImpl componentImpl, Service serviceParam) {
      this.componentImpl = componentImpl;


    }

    @Override
    public void injectPulsePlaybackService(PulsePlaybackService pulsePlaybackService) {
      injectPulsePlaybackService2(pulsePlaybackService);
    }

    private PulsePlaybackService injectPulsePlaybackService2(PulsePlaybackService instance) {
      PulsePlaybackService_MembersInjector.injectOkHttpClient(instance, componentImpl.provideOkHttpClientProvider.get());
      PulsePlaybackService_MembersInjector.injectAudioCache(instance, componentImpl.provideAudioCacheProvider.get());
      PulsePlaybackService_MembersInjector.injectOnlineCatalog(instance, componentImpl.provideOnlineCatalogProvider.get());
      return instance;
    }
  }

  private static final class ComponentImpl extends PulseApplication_HiltComponents.SingletonC {
    private final ApplicationContextModule applicationContextModule;

    private final ComponentImpl componentImpl = this;

    Provider<OkHttpClient> provideOkHttpClientProvider;

    Provider<Json> provideJsonProvider;

    Provider<OnlineCatalog> provideOnlineCatalogProvider;

    Provider<PulseDatabase> provideDatabaseProvider;

    Provider<LocalAudioScanner> localAudioScannerProvider;

    Provider<DefaultLibraryRepository> defaultLibraryRepositoryProvider;

    Provider<DefaultCatalogRepository> defaultCatalogRepositoryProvider;

    Provider<PlaybackController> playbackControllerProvider;

    Provider<LrclibApiService> provideLrclibApiServiceProvider;

    Provider<DefaultLyricsRepository> defaultLyricsRepositoryProvider;

    Provider<MusicBrainzApiService> provideMusicBrainzApiServiceProvider;

    Provider<DefaultArtworkEnricher> defaultArtworkEnricherProvider;

    Provider<SimpleCache> provideAudioCacheProvider;

    ComponentImpl(ApplicationContextModule applicationContextModuleParam) {
      this.applicationContextModule = applicationContextModuleParam;
      initialize(applicationContextModuleParam);

    }

    LibraryDao libraryDao() {
      return DatabaseModule_ProvideLibraryDaoFactory.provideLibraryDao(provideDatabaseProvider.get());
    }

    PlaylistDao playlistDao() {
      return DatabaseModule_ProvidePlaylistDaoFactory.providePlaylistDao(provideDatabaseProvider.get());
    }

    HistoryDao historyDao() {
      return DatabaseModule_ProvideHistoryDaoFactory.provideHistoryDao(provideDatabaseProvider.get());
    }

    LyricsDao lyricsDao() {
      return DatabaseModule_ProvideLyricsDaoFactory.provideLyricsDao(provideDatabaseProvider.get());
    }

    ArtworkCacheDao artworkCacheDao() {
      return DatabaseModule_ProvideArtworkCacheDaoFactory.provideArtworkCacheDao(provideDatabaseProvider.get());
    }

    @SuppressWarnings("unchecked")
    private void initialize(final ApplicationContextModule applicationContextModuleParam) {
      this.provideOkHttpClientProvider = DoubleCheck.provider(new SwitchingProvider<OkHttpClient>(componentImpl, 0));
      this.provideJsonProvider = DoubleCheck.provider(new SwitchingProvider<Json>(componentImpl, 3));
      this.provideOnlineCatalogProvider = DoubleCheck.provider(new SwitchingProvider<OnlineCatalog>(componentImpl, 2));
      this.provideDatabaseProvider = DoubleCheck.provider(new SwitchingProvider<PulseDatabase>(componentImpl, 5));
      this.localAudioScannerProvider = DoubleCheck.provider(new SwitchingProvider<LocalAudioScanner>(componentImpl, 6));
      this.defaultLibraryRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<DefaultLibraryRepository>(componentImpl, 4));
      this.defaultCatalogRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<DefaultCatalogRepository>(componentImpl, 1));
      this.playbackControllerProvider = DoubleCheck.provider(new SwitchingProvider<PlaybackController>(componentImpl, 7));
      this.provideLrclibApiServiceProvider = DoubleCheck.provider(new SwitchingProvider<LrclibApiService>(componentImpl, 9));
      this.defaultLyricsRepositoryProvider = DoubleCheck.provider(new SwitchingProvider<DefaultLyricsRepository>(componentImpl, 8));
      this.provideMusicBrainzApiServiceProvider = DoubleCheck.provider(new SwitchingProvider<MusicBrainzApiService>(componentImpl, 11));
      this.defaultArtworkEnricherProvider = DoubleCheck.provider(new SwitchingProvider<DefaultArtworkEnricher>(componentImpl, 10));
      this.provideAudioCacheProvider = DoubleCheck.provider(new SwitchingProvider<SimpleCache>(componentImpl, 12));
    }

    @Override
    public void injectPulseApplication(PulseApplication pulseApplication) {
      injectPulseApplication2(pulseApplication);
    }

    @Override
    public Set<Boolean> getDisableFragmentGetContextFix() {
      return ImmutableSet.<Boolean>of();
    }

    @Override
    public ActivityRetainedComponentBuilder retainedComponentBuilder() {
      return new ActivityRetainedCBuilder(componentImpl);
    }

    @Override
    public ServiceComponentBuilder serviceComponentBuilder() {
      return new ServiceCBuilder(componentImpl);
    }

    private PulseApplication injectPulseApplication2(PulseApplication instance) {
      PulseApplication_MembersInjector.injectOkHttpClient(instance, provideOkHttpClientProvider.get());
      return instance;
    }

    private static final class SwitchingProvider<T> implements Provider<T> {
      private final ComponentImpl componentImpl;

      private final int id;

      SwitchingProvider(ComponentImpl componentImpl, int id) {
        this.componentImpl = componentImpl;
        this.id = id;
      }

      @Override
      @SuppressWarnings("unchecked")
      public T get() {
        switch (id) {
          case 0: // okhttp3.OkHttpClient
          return (T) NetworkModule_ProvideOkHttpClientFactory.provideOkHttpClient();

          case 1: // com.pulse.music.data.repository.DefaultCatalogRepository
          return (T) new DefaultCatalogRepository(componentImpl.provideOnlineCatalogProvider.get(), componentImpl.defaultLibraryRepositoryProvider.get());

          case 2: // com.pulse.music.data.catalog.OnlineCatalog
          return (T) NetworkModule_ProvideOnlineCatalogFactory.provideOnlineCatalog(ApplicationContextModule_ProvideContextFactory.provideContext(componentImpl.applicationContextModule), componentImpl.provideOkHttpClientProvider.get(), componentImpl.provideJsonProvider.get());

          case 3: // kotlinx.serialization.json.Json
          return (T) NetworkModule_ProvideJsonFactory.provideJson();

          case 4: // com.pulse.music.data.repository.DefaultLibraryRepository
          return (T) new DefaultLibraryRepository(componentImpl.libraryDao(), componentImpl.playlistDao(), componentImpl.historyDao(), componentImpl.localAudioScannerProvider.get());

          case 5: // com.pulse.music.data.local.db.PulseDatabase
          return (T) DatabaseModule_ProvideDatabaseFactory.provideDatabase(ApplicationContextModule_ProvideContextFactory.provideContext(componentImpl.applicationContextModule));

          case 6: // com.pulse.music.data.local.mediastore.LocalAudioScanner
          return (T) new LocalAudioScanner(ApplicationContextModule_ProvideContextFactory.provideContext(componentImpl.applicationContextModule));

          case 7: // com.pulse.music.playback.PlaybackController
          return (T) new PlaybackController(ApplicationContextModule_ProvideContextFactory.provideContext(componentImpl.applicationContextModule), componentImpl.defaultLibraryRepositoryProvider.get());

          case 8: // com.pulse.music.data.repository.DefaultLyricsRepository
          return (T) new DefaultLyricsRepository(componentImpl.provideLrclibApiServiceProvider.get(), componentImpl.lyricsDao());

          case 9: // com.pulse.music.data.remote.LrclibApiService
          return (T) NetworkModule_ProvideLrclibApiServiceFactory.provideLrclibApiService(componentImpl.provideOkHttpClientProvider.get(), componentImpl.provideJsonProvider.get());

          case 10: // com.pulse.music.data.remote.DefaultArtworkEnricher
          return (T) new DefaultArtworkEnricher(componentImpl.provideMusicBrainzApiServiceProvider.get(), componentImpl.artworkCacheDao(), componentImpl.libraryDao());

          case 11: // com.pulse.music.data.remote.MusicBrainzApiService
          return (T) NetworkModule_ProvideMusicBrainzApiServiceFactory.provideMusicBrainzApiService(componentImpl.provideOkHttpClientProvider.get(), componentImpl.provideJsonProvider.get());

          case 12: // androidx.media3.datasource.cache.SimpleCache
          return (T) NetworkModule_ProvideAudioCacheFactory.provideAudioCache(ApplicationContextModule_ProvideContextFactory.provideContext(componentImpl.applicationContextModule));

          default: throw new AssertionError(id);
        }
      }
    }
  }
}
