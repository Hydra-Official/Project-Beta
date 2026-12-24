package com.pulse.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.pulse.music.BuildConfig
import com.pulse.music.MainActivity
import com.pulse.music.playback.jam.JamController
import com.pulse.music.playback.jam.JamDataSource
import androidx.media3.datasource.DataSource
import com.pulse.music.data.catalog.OnlineCatalog
import com.pulse.music.domain.model.CATALOG_HOST
import com.pulse.music.domain.model.CATALOG_SCHEME
import dagger.hilt.android.AndroidEntryPoint
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@AndroidEntryPoint
class PulsePlaybackService : MediaSessionService() {

    @Inject
    lateinit var okHttpClient: OkHttpClient

    @Inject
    @UnstableApi
    lateinit var audioCache: SimpleCache

    @Inject
    lateinit var onlineCatalog: OnlineCatalog

    @Inject lateinit var jam: JamController

    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val mediaClient = okHttpClient.newBuilder()
            .readTimeout(40, TimeUnit.SECONDS)
            .apply {
                if (BuildConfig.DEBUG) {
                    eventListener(object : EventListener() {
                        override fun responseHeadersEnd(call: Call, response: Response) {
                            val timing = response.header("Server-Timing") ?: return
                            val ms = timing.removePrefix("audio-prepare;dur=").toDoubleOrNull() ?: return
                            Log.d("BetaStartup", "Server preparation: $ms ms")
                        }
                    })
                }
            }.build()
        val httpFactory = OkHttpDataSource.Factory(mediaClient)
        val upstream = ResolvingDataSource.Factory(httpFactory) { spec ->
            if (spec.uri.scheme == CATALOG_SCHEME && spec.uri.host == CATALOG_HOST) {
                val id = spec.uri.pathSegments.singleOrNull() ?: throw IOException("Invalid track reference")
                spec.withUri(Uri.parse(onlineCatalog.audioUrl(id)))
            } else {
                spec
            }
        }
        val cachedFactory = CacheDataSource.Factory()
            .setCache(audioCache)
            .setUpstreamDataSourceFactory(upstream)
            .setCacheWriteDataSinkFactory(CacheDataSink.Factory().setCache(audioCache))
            .setFlags(CacheDataSource.FLAG_BLOCK_ON_CACHE or CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        // Resolve the bridge only on a cache miss. Local URIs bypass the audio cache.
        val normalSource = DefaultDataSource.Factory(this, cachedFactory)
        val dataSourceFactory = DataSource.Factory { JamDataSource(normalSource.createDataSource(), jam) }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                MIN_BUFFER_MS,
                MAX_BUFFER_MS,
                BUFFER_FOR_PLAYBACK_MS,
                BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        MultiAudio.start(this)
        val player = ExoPlayer.Builder(this, MultiRenderersFactory(this))
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        jam.attach(player)
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOW_PLAYING, true)
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        jam.detach()
        MultiAudio.stop()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_OPEN_NOW_PLAYING = "com.pulse.music.OPEN_NOW_PLAYING"

        private const val MIN_BUFFER_MS = 15_000
        private const val MAX_BUFFER_MS = 50_000
        // Start with a short lead. Keep the larger recovery buffer after a stall.
        private const val BUFFER_FOR_PLAYBACK_MS = 350
        private const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 2_000
    }
}
