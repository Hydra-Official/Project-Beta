package com.pulse.music.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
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
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerDeferred = CompletableDeferred<MediaController>()
    private var isConnecting = false
    private var mediaController: MediaController? = null
    private var progressTickerJob: Job? = null
    private var lastRecordedTrackId: String? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncStateFromPlayer(player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaItem?.toTrackOrNull()?.let(::recordTrackPlayed)
            mediaController?.let(::syncStateFromPlayer)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) startProgressTicker() else stopProgressTicker()
            mediaController?.let(::syncStateFromPlayer)
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            mediaController?.let(::syncStateFromPlayer)
        }

        override fun onPlayerError(error: PlaybackException) {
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
        val playable = tracks.filter { it.isPlayable }
        if (playable.isEmpty()) {
            reportUnavailableTrack()
            return
        }
        val originalIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val safeIndex = tracks.take(originalIndex).count { it.isPlayable }.coerceAtMost(playable.lastIndex)
        withController { controller ->
            _playbackState.update { it.copy(errorMessage = null) }
            controller.shuffleModeEnabled = shuffle
            controller.setMediaItems(playable.map { it.toMediaItem() }, safeIndex, 0L)
            controller.prepare()
            controller.play()
            recordTrackPlayed(playable[safeIndex])
            syncStateFromPlayer(controller)
        }
    }

    private fun reportUnavailableTrack() {
        _playbackState.update { it.copy(errorMessage = "This saved track is unavailable.") }
    }

    fun togglePlayPause() {
        withController { controller ->
            if (controller.isPlaying) {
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
        withController { controller ->
            if (controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem()
                controller.play()
            } else if (controller.mediaItemCount > 0) {
                controller.seekTo(0, 0L)
                controller.play()
            }
        }
    }

    fun skipPrevious() {
        withController { controller ->
            if (controller.currentPosition > RESTART_THRESHOLD_MS) {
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
        withController { controller ->
            val clamped = positionMs.coerceAtLeast(0L)
            controller.seekTo(clamped)
            _playbackState.update { it.copy(positionMs = clamped) }
        }
    }

    fun toggleShuffle() {
        withController { controller ->
            controller.shuffleModeEnabled = !controller.shuffleModeEnabled
            syncStateFromPlayer(controller)
        }
    }

    fun cycleRepeatMode() {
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
        if (!track.isPlayable) {
            reportUnavailableTrack()
            return
        }
        withController { controller ->
            if (controller.mediaItemCount == 0) {
                playTrack(track)
            } else {
                controller.addMediaItem(track.toMediaItem())
                syncStateFromPlayer(controller)
            }
        }
    }

    fun playNext(track: Track) {
        if (!track.isPlayable) {
            reportUnavailableTrack()
            return
        }
        withController { controller ->
            if (controller.mediaItemCount == 0) {
                playTrack(track)
            } else {
                val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
                controller.addMediaItem(insertIndex, track.toMediaItem())
                syncStateFromPlayer(controller)
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        withController { controller ->
            if (index in 0 until controller.mediaItemCount) {
                controller.seekTo(index, 0L)
                controller.prepare()
                controller.play()
            }
        }
    }

    fun removeFromQueue(index: Int) {
        withController { controller ->
            if (index in 0 until controller.mediaItemCount) {
                controller.removeMediaItem(index)
                syncStateFromPlayer(controller)
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        withController { controller ->
            val count = controller.mediaItemCount
            if (fromIndex in 0 until count && toIndex in 0 until count && fromIndex != toIndex) {
                controller.moveMediaItem(fromIndex, toIndex)
                syncStateFromPlayer(controller)
            }
        }
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    private fun syncStateFromPlayer(player: Player) {
        val queue = buildList {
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
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = rawDuration.coerceAtLeast(0L),
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = repeatMode,
                errorMessage = if (player.playerError == null) null else current.errorMessage,
            )
        }
    }

    private fun recordTrackPlayed(track: Track) {
        if (lastRecordedTrackId == track.id) return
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
        private const val RESTART_THRESHOLD_MS = 3_000L
    }
}
