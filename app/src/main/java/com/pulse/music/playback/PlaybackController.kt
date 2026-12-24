package com.pulse.music.playback

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.pulse.music.BuildConfig
import com.pulse.music.playback.jam.JamController
import com.pulse.music.data.repository.LibraryRepository
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.RepeatMode
import com.pulse.music.domain.model.Track
import com.pulse.music.playback.MediaItemMapper.toMediaItem
import com.pulse.music.playback.MediaItemMapper.toTrackOrNull
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val libraryRepository: LibraryRepository,
    val jam: JamController,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val queuePreparation = QueuePreparation(scope) { it.toMediaItem() }
    private var controllerDeferred = CompletableDeferred<MediaController>()
    private var isConnecting = false
    private var mediaController: MediaController? = null
    private var progressTickerJob: Job? = null
    private var lastRecordedTrackId: String? = null
    private var selectionStartedAt: Long? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) queueDirty = true
            syncStateFromPlayer(player)
            val started = events.contains(Player.EVENT_IS_PLAYING_CHANGED) ||
                events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)
            if (started && player.isPlaying) {
                selectionStartedAt?.let { start ->
                    Log.d("BetaStartup", "Selection to playing: ${SystemClock.elapsedRealtime() - start} ms")
                    selectionStartedAt = null
                }
                _playbackState.value.currentTrack?.let(::recordTrackPlayed)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) startProgressTicker() else stopProgressTicker()
        }

        override fun onPlayerError(error: PlaybackException) {
            selectionStartedAt = null
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Playback failed. Try another track.",
                )
            }
        }
    }

    init {
        connectController()
    }

    private fun connectController() {
        if (mediaController != null || isConnecting) return
        isConnecting = true
        val currentDeferred = controllerDeferred
        val sessionToken = SessionToken(
            context,
            ComponentName(context, PulsePlaybackService::class.java),
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        future.addListener(
            {
                runCatching { future.get() }
                    .onSuccess { controller ->
                        isConnecting = false
                        mediaController = controller
                        controller.addListener(playerListener)
                        syncStateFromPlayer(controller)
                        if (controller.isPlaying) startProgressTicker()
                        currentDeferred.complete(controller)
                    }
                    .onFailure { throwable ->
                        isConnecting = false
                        currentDeferred.completeExceptionally(throwable)
                        controllerDeferred = CompletableDeferred()
                        _playbackState.update {
                            it.copy(errorMessage = throwable.localizedMessage ?: "Playback service unavailable")
                        }
                    }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    private fun withController(block: (MediaController) -> Unit) {
        val existing = mediaController
        if (existing != null) {
            block(existing)
        } else {
            connectController()
            val pending = controllerDeferred
            scope.launch {
                runCatching { pending.await() }
                    .onSuccess(block)
            }
        }
    }

    fun joinJam(code: String) {
        queuePreparation.finish()
        jam.join(code)
    }

    fun playTrack(
        track: Track,
        queue: List<Track> = listOf(track),
        startIndex: Int = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0),
    ) {
        if (!track.isPlayable) {
            reportUnavailableTrack()
            return
        }
        val effectiveQueue = if (queue.isEmpty()) listOf(track) else queue
        val safeIndex = startIndex.coerceIn(0, effectiveQueue.lastIndex)
        playQueue(effectiveQueue, safeIndex, shuffle = false)
    }

    fun playQueue(
        tracks: List<Track>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
    ) {
        if (tracks.isEmpty()) return
        if (jam.state.value.guest) jam.leave()
        val selectedAt = if (BuildConfig.DEBUG) SystemClock.elapsedRealtime() else null
        val playable = tracks.filter { it.isPlayable }
        if (playable.isEmpty()) {
            reportUnavailableTrack()
            return
        }
        val originalIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val safeIndex = tracks.subList(0, originalIndex).count { it.isPlayable }.coerceAtMost(playable.lastIndex)
        withController { controller ->
            _playbackState.update { it.copy(errorMessage = null) }
            controller.shuffleModeEnabled = shuffle
            queueDirty = true
            selectionStartedAt = selectedAt
            queuePreparation.start(
                tracks = playable,
                index = safeIndex,
                startPlayer = { initial ->
                    controller.setMediaItems(initial, safeIndex, 0L)
                    controller.prepare()
                    controller.play()
                    syncStateFromPlayer(controller)
                },
                append = { remaining ->
                    queueDirty = true
                    controller.addMediaItems(remaining)
                    syncStateFromPlayer(controller)
                },
            )
        }
    }

    private fun reportUnavailableTrack() {
        _playbackState.update { it.copy(errorMessage = "This saved track is unavailable.") }
    }

    fun togglePlayPause() {
        if (jam.command()) return
        withController { controller ->
            if (controller.isPlaying || (controller.playWhenReady && controller.playbackState == Player.STATE_BUFFERING)) {
                selectionStartedAt = null
                controller.pause()
            } else {
                if (controller.playbackState == Player.STATE_ENDED) {
                    controller.seekTo(0, 0L)
                }
                if (controller.playbackState == Player.STATE_IDLE) {
                    controller.prepare()
                }
                controller.play()
            }
        }
    }

    fun skipNext() {
        if (jam.state.value.guest) return
        withController { controller ->
            queuePreparation.finish()
            if (controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem()
                controller.play()
            } else if (controller.mediaItemCount > 0) {
                controller.seekTo(0, 0L)
                controller.play()
            }
        }
    }

    fun skipPrevious(restartIfElapsed: Boolean = true) {
        if (jam.state.value.guest) return
        withController { controller ->
            queuePreparation.finish()
            if (restartIfElapsed && controller.currentPosition > RESTART_THRESHOLD_MS) {
                controller.seekTo(0L)
            } else if (controller.hasPreviousMediaItem()) {
                controller.seekToPreviousMediaItem()
                controller.play()
            } else {
                controller.seekTo(0L)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        if (jam.command(positionMs)) return
        withController { controller ->
            val clamped = positionMs.coerceAtLeast(0L)
            controller.seekTo(clamped)
            _playbackState.update { it.copy(positionMs = clamped) }
        }
    }

    fun toggleShuffle() {
        if (jam.state.value.guest) return
        withController { controller ->
            queuePreparation.finish()
            controller.shuffleModeEnabled = !controller.shuffleModeEnabled
            syncStateFromPlayer(controller)
        }
    }

    fun cycleRepeatMode() {
        if (jam.state.value.guest) return
        withController { controller ->
            controller.repeatMode = when (controller.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            syncStateFromPlayer(controller)
        }
    }

    fun addToQueue(track: Track) {
        if (jam.state.value.guest) return
        if (!track.isPlayable) {
            reportUnavailableTrack()
            return
        }
        withController { controller ->
            queuePreparation.finish()
            // Adding the first item should not start playback.
            if (controller.mediaItemCount == 0) controller.pause()
            queueDirty = true
            controller.addMediaItem(track.toMediaItem())
            syncStateFromPlayer(controller)
        }
    }

    fun playNext(track: Track) {
        if (jam.state.value.guest) return
        if (!track.isPlayable) {
            reportUnavailableTrack()
            return
        }
        withController { controller ->
            queuePreparation.finish()
            if (controller.mediaItemCount == 0) {
                playTrack(track)
            } else {
                val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
                queueDirty = true
                controller.addMediaItem(insertIndex, track.toMediaItem())
                syncStateFromPlayer(controller)
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        if (jam.state.value.guest) return
        withController { controller ->
            queuePreparation.finish()
            if (index in 0 until controller.mediaItemCount) {
                controller.seekTo(index, 0L)
                controller.prepare()
                controller.play()
            }
        }
    }

    fun removeFromQueue(index: Int) {
        if (jam.state.value.guest) return
        withController { controller ->
            queuePreparation.finish()
            if (index in 0 until controller.mediaItemCount) {
                queueDirty = true
                controller.removeMediaItem(index)
                syncStateFromPlayer(controller)
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (jam.state.value.guest) return
        withController { controller ->
            queuePreparation.finish()
            val count = controller.mediaItemCount
            if (fromIndex in 0 until count && toIndex in 0 until count && fromIndex != toIndex) {
                queueDirty = true
                controller.moveMediaItem(fromIndex, toIndex)
                syncStateFromPlayer(controller)
            }
        }
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    // Position, buffering and skip events don't require remapping the entire queue.
    private var queueDirty = true

    private fun syncStateFromPlayer(player: Player) {
        val cached = _playbackState.value.queue
        val queue = if (!queueDirty && cached.size == player.mediaItemCount) cached else buildList {
            queueDirty = false
            for (i in 0 until player.mediaItemCount) {
                player.getMediaItemAt(i).toTrackOrNull()?.let(::add)
            }
        }
        val currentIndex = player.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val currentTrack = player.currentMediaItem?.toTrackOrNull() ?: queue.getOrNull(currentIndex)
        val rawDuration = player.duration.takeIf { it > 0L } ?: (currentTrack?.durationMs ?: 0L)
        val repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }

        _playbackState.update { current ->
            current.copy(
                currentTrack = currentTrack,
                queue = queue,
                currentIndex = currentIndex,
                previousIndex = player.previousMediaItemIndex,
                nextIndex = player.nextMediaItemIndex.takeIf { it >= 0 } ?: if (queue.isEmpty()) -1 else 0,
                isPlaying = player.isPlaying,
                isBuffering = player.playWhenReady && player.playbackState == Player.STATE_BUFFERING,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = rawDuration.coerceAtLeast(0L),
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = repeatMode,
                errorMessage = if (player.playerError == null) null else current.errorMessage,
            )
        }
    }

    private fun recordTrackPlayed(track: Track) {
        if (track.isJam || lastRecordedTrackId == track.id) return
        lastRecordedTrackId = track.id
        scope.launch(Dispatchers.IO) {
            runCatching { libraryRepository.recordPlayed(track) }
        }
    }

    private fun startProgressTicker() {
        if (progressTickerJob?.isActive == true) return
        progressTickerJob = scope.launch {
            while (isActive) {
                val player = mediaController ?: break
                if (!player.isPlaying) break
                val duration = player.duration.takeIf { it > 0L }
                    ?: _playbackState.value.durationMs
                _playbackState.update {
                    it.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = duration.coerceAtLeast(0L),
                    )
                }
                delay(PROGRESS_TICK_MS)
            }
        }
    }

    private fun stopProgressTicker() {
        progressTickerJob?.cancel()
        progressTickerJob = null
    }

    companion object {
        private const val PROGRESS_TICK_MS = 400L
        internal const val RESTART_THRESHOLD_MS = 3_000L
    }
}
