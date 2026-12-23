package com.pulse.music.di

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.pulse.music.BuildConfig
import com.pulse.music.data.catalog.CatalogApi
import com.pulse.music.data.catalog.CatalogCacheInterceptor
import com.pulse.music.data.catalog.OnlineCatalog
import com.pulse.music.data.local.mediastore.LocalAudioScanner
import com.pulse.music.data.local.mediastore.LocalAudioSource
import com.pulse.music.data.remote.ArtworkEnricher
import com.pulse.music.data.remote.DefaultArtworkEnricher
import com.pulse.music.data.remote.LrclibApiService
import com.pulse.music.data.remote.MusicBrainzApiService
import com.pulse.music.data.repository.CatalogRepository
import com.pulse.music.data.repository.DefaultCatalogRepository
import com.pulse.music.data.repository.DefaultLibraryRepository
import com.pulse.music.data.repository.DefaultLyricsRepository
import com.pulse.music.data.repository.LibraryRepository
import com.pulse.music.data.repository.LyricsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val APP_USER_AGENT = "BetaMusic/1.0.0 (Android)"
    private const val AUDIO_CACHE_BYTES = 256L * 1024L * 1024L
    private const val CATALOG_CACHE_BYTES = 16L * 1024L * 1024L
    private val LOOPBACK_HOSTS = setOf("127.0.0.1", "localhost")
    private val JSON = "application/json; charset=UTF-8".toMediaType()

    @Provides
    @Singleton
    fun provideJson(): Json = kotlinx.serialization.json.Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        isLenient = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("User-Agent", APP_USER_AGENT).build())
            }
        if (BuildConfig.DEBUG) {
            builder.addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
        }
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideOnlineCatalog(
        @ApplicationContext context: Context,
        client: OkHttpClient,
        json: Json,
    ): OnlineCatalog {
        val baseUrl = (BuildConfig.PULSE_CATALOG_URL.trimEnd('/') + "/").toHttpUrlOrNull()
            ?.takeIf { it.isHttps || (BuildConfig.DEBUG && it.host in LOOPBACK_HOSTS) }
            ?: return OnlineCatalog(api = null, baseUrl = null)
        val catalogClient = client.newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request()
                if (request.url.encodedPath.endsWith("/v1/imports/spotify")) {
                    chain.withReadTimeout(150, TimeUnit.SECONDS).proceed(request)
                } else {
                    chain.proceed(request)
                }
            }
            .cache(Cache(File(context.cacheDir, "catalog_cache"), CATALOG_CACHE_BYTES))
            .addInterceptor(CatalogCacheInterceptor())
            .build()
        val api = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(catalogClient)
            .addConverterFactory(json.asConverterFactory(JSON))
            .build()
            .create(CatalogApi::class.java)
        return OnlineCatalog(api, baseUrl)
    }

    @Provides
    @Singleton
    fun provideLrclibApiService(okHttpClient: OkHttpClient, json: Json): LrclibApiService =
        Retrofit.Builder()
            .baseUrl(LrclibApiService.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(JSON))
            .build()
            .create(LrclibApiService::class.java)

    @Provides
    @Singleton
    fun provideMusicBrainzApiService(okHttpClient: OkHttpClient, json: Json): MusicBrainzApiService =
        Retrofit.Builder()
            .baseUrl(MusicBrainzApiService.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(JSON))
            .build()
            .create(MusicBrainzApiService::class.java)

    @OptIn(UnstableApi::class)
    @Provides
    @Singleton
    fun provideAudioCache(@ApplicationContext context: Context): SimpleCache = SimpleCache(
        File(context.cacheDir, "audio_cache"),
        LeastRecentlyUsedCacheEvictor(AUDIO_CACHE_BYTES),
        StandaloneDatabaseProvider(context),
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds @Singleton
    abstract fun bindLocalAudioSource(impl: LocalAudioScanner): LocalAudioSource

    @Binds @Singleton
    abstract fun bindCatalogRepository(impl: DefaultCatalogRepository): CatalogRepository

    @Binds @Singleton
    abstract fun bindLibraryRepository(impl: DefaultLibraryRepository): LibraryRepository

    @Binds @Singleton
    abstract fun bindLyricsRepository(impl: DefaultLyricsRepository): LyricsRepository

    @Binds @Singleton
    abstract fun bindArtworkEnricher(impl: DefaultArtworkEnricher): ArtworkEnricher
}
