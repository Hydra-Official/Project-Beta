package com.pulse.music.playback.jam

import android.content.Context
import androidx.core.net.toUri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.playback.MediaItemMapper.toMediaItem
import com.pulse.music.playback.MediaItemMapper.toTrackOrNull
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.Socket
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class JamState(
    val code: String = "",
    val hosting: Boolean = false,
    val connecting: Boolean = false,
    val phones: Int = 0,
    val message: String? = null,
) {
    val active get() = code.isNotEmpty()
    val guest get() = active && !hosting
}

private data class SavedQueue(val items: List<MediaItem>, val index: Int, val position: Long,
                              val repeat: Int, val shuffle: Boolean)

@Singleton
class JamController @Inject constructor(@ApplicationContext private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val status = MutableStateFlow(JamState())
    val state = status.asStateFlow()
    private var player: Player? = null
    private var host: JamHost? = null
    private var connection: Socket? = null
    private var work: Job? = null
    private var previous: SavedQueue? = null
    private var commands = Channel<Request>(16)
    @Volatile internal var guestInvite: Invite? = null
        private set
    private var shared: Track? = null
    private var songKey = ""
    private var guestSong = ""
    private var independent = false
    private var following = false
    private val playbackSync = PlaybackSync(object : SyncPlayer {
        override val item get() = if (independent) player?.currentMediaItem?.mediaId.orEmpty()
            else player?.currentMediaItem?.mediaId
                ?.takeIf { it == "jam:$guestSong" }?.removePrefix("jam:").orEmpty()
        override val positionMs get() = player?.currentPosition ?: 0L
        override val ready get() = player?.playbackState == Player.STATE_READY ||
            player?.playbackState == Player.STATE_ENDED
        override val failed get() = player?.playerError != null
        override var playing: Boolean
            get() = player?.playWhenReady == true
            set(value) {
                player?.let { if (it.playWhenReady != value) it.playWhenReady = value }
            }
        override var speed: Float
            get() = player?.playbackParameters?.speed ?: 1f
            set(value) {
                player?.let { if (it.playbackParameters.speed != value) it.setPlaybackSpeed(value) }
            }
        override fun seek(positionMs: Long) { player?.seekTo(positionMs) }
    })

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (host != null) updateSharedTrack()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!state.value.guest || following) return
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) {
                commands.trySend(Request(if (playWhenReady) "play" else "pause", guestSong))
            } else if (!playWhenReady && (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY ||
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS)) leave()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int,
        ) {
            if (!following && state.value.guest && reason == Player.DISCONTINUITY_REASON_SEEK) {
                command(newPosition.positionMs)
            }
        }
    }

    fun attach(value: Player) {
        player = value
        value.addListener(listener)
    }

    fun detach() {
        player?.removeListener(listener)
        player = null
        leave()
    }

    fun create() {
        if (status.value.active || status.value.connecting) return
        status.value = JamState(connecting = true)
        work = scope.launch {
            var candidate: JamHost? = null
            try {
                val invite = withContext(Dispatchers.IO) {
                    val address = localAddresses().firstOrNull() ?: return@withContext null
                    Invite.create(address)
                } ?: return@launch fail("Connect to Wi-Fi or turn on your hotspot first.")
                checkNotNull(player)
                withContext(Dispatchers.IO) {
                    candidate = JamHost(invite, scope, ::answer, ::audio, { count ->
                        scope.launch {
                            if (host === candidate) status.update { it.copy(phones = count) }
                        }
                    })
                }
                host = candidate
                status.value = JamState(code = invite.code, hosting = true, phones = 1)
                updateSharedTrack()
                host?.start()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                fail("Couldn’t start Jam. Check your local network and try again.")
            } finally {
                if (candidate !== host) candidate?.close()
            }
        }
    }

    private fun updateSharedTrack() {
        val track = player?.currentMediaItem?.toTrackOrNull()?.takeIf {
            it.isPlayable && (it.source == TrackSource.ONLINE ||
                it.source == TrackSource.LOCAL && MEDIA_URI.matches(it.streamUrl))
        }
        if (track?.id == shared?.id && track != null) return
        shared = track
        songKey = if (track == null) "" else UUID.randomUUID().toString()
        status.update { it.copy(message = if (track == null) "Pick a song to play together." else null) }
    }

    // The guest supplies only an opaque song key and byte offset. It can never
    // select a path, MediaStore ID, URL, or arbitrary item from the host library.
    private suspend fun audio(key: String, offset: Long): Pair<java.io.InputStream, Long> {
        val uri = withContext(Dispatchers.Main.immediate) {
            check(key == songKey && key.isNotBlank())
            checkNotNull(shared).streamUrl.toUri()
        }
        val file = checkNotNull(context.contentResolver.openFileDescriptor(uri, "r"))
        val input = ParcelFileDescriptor.AutoCloseInputStream(file)
        try {
            val size = input.channel.size()
            require(offset in 0..size)
            input.channel.position(offset)
            return input to (size - offset)
        } catch (e: Exception) {
            input.close()
            throw e
        }
    }

    private suspend fun answer(request: Request, count: Int) = withContext(Dispatchers.Main.immediate) {
        val p = checkNotNull(player)
        val item = shared ?: return@withContext Snapshot(phones = count)
        val duration = p.duration.takeIf { it > 0 } ?: item.durationMs
        if (request.song == songKey) {
            when (request.action) {
                "play" -> {
                    if (p.playbackState == Player.STATE_ENDED) p.seekTo(0)
                    if (p.playbackState == Player.STATE_IDLE) p.prepare()
                    p.play()
                }
                "pause" -> p.pause()
                "seek" -> p.seekTo(request.position.coerceIn(0, duration.coerceAtLeast(0)))
            }
        }
        Snapshot(songKey, if (item.source == TrackSource.ONLINE) item.id else "",
            item.title.take(250), item.artistName.take(250), duration,
            p.currentPosition.coerceAtLeast(0), p.isPlaying, count)
    }

    fun join(raw: String) {
        if (status.value.active || status.value.connecting) return
        if (raw.filter { it.isLetterOrDigit() }.length != 4)
            return fail("Enter the four-character Jam code.")
        val socket = Socket()
        connection = socket
        val outgoing = Channel<Request>(16)
        commands = outgoing
        status.value = JamState(connecting = true)
        work = scope.launch(Dispatchers.IO) {
            val watchdog = launch(Dispatchers.Main.immediate) {
                while (isActive) {
                    delay(250)
                    if (socket === connection) {
                        following = true
                        try { playbackSync.expire(SystemClock.elapsedRealtime()) }
                        finally { following = false }
                    }
                }
            }
            try {
                val invite = Invite.discover(raw)
                JamWire.connect(invite, socket = socket).use { wire ->
                    var command = Request()
                    while (isActive) {
                        val sent = SystemClock.elapsedRealtime()
                        wire.request(command)
                        val snapshot = wire.readSnapshot()
                        val received = SystemClock.elapsedRealtime()
                        val latency = ((received - sent) / 2).coerceIn(0L, 250L)
                        withContext(Dispatchers.Main.immediate) {
                            // A slow round trip cannot reliably locate the host clock.
                            if (socket === connection && received - sent <= 500L &&
                                SystemClock.elapsedRealtime() - received <= 500L) {
                                following = true
                                try {
                                    follow(invite, snapshot, received - latency, received)
                                } finally {
                                    following = false
                                }
                            }
                        }
                        command = withTimeoutOrNull(if (snapshot.playing) 120L else 180L) {
                            outgoing.receive()
                        } ?: Request()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                withContext(Dispatchers.Main.immediate) {
                    if (socket === connection) fail(if (state.value.guest) "Jam ended or connection lost."
                        else "Can’t join. Check the code and use the same Wi-Fi or hotspot.")
                }
            } finally {
                watchdog.cancel()
            }
        }
    }

    private fun follow(invite: Invite, frame: Snapshot, captured: Long, received: Long) {
        val p = checkNotNull(player)
        val direct = frame.itemId.isNotBlank()
        if (previous == null) {
            previous = SavedQueue(List(p.mediaItemCount, p::getMediaItemAt), p.currentMediaItemIndex,
                p.currentPosition, p.repeatMode, p.shuffleModeEnabled)
            guestInvite = invite
            p.pause()
            if (!direct) {
                p.clearMediaItems()
                p.repeatMode = Player.REPEAT_MODE_OFF
                p.shuffleModeEnabled = false
            }
        }
        val waiting = frame.song.isBlank()
        status.value = JamState(code = invite.code, phones = frame.phones,
            message = if (waiting) "Waiting for the host to choose a song."
                else if (direct && p.currentMediaItem?.mediaId != frame.itemId)
                    "Play the same song on this phone before joining Jam." else null)
        if (waiting) {
            if (guestSong.isNotBlank()) {
                p.pause()
                p.clearMediaItems()
                guestSong = ""
                playbackSync.reset()
            }
            return
        }
        UUID.fromString(frame.song)
        val now = SystemClock.elapsedRealtime()
        val target = frame.position.coerceAtLeast(0L) + if (frame.playing) now - captured else 0L
        if (direct) {
            independent = true
            guestSong = frame.song
            playbackSync.follow(PlaybackSample(frame.itemId, frame.position, frame.duration,
                frame.playing, captured, received), now)
            return
        }
        if (independent) {
            independent = false
            p.pause()
            p.clearMediaItems()
            guestSong = ""
            playbackSync.reset()
        }
        if (guestSong != frame.song) {
            guestSong = frame.song
            playbackSync.reset()
            val item = Track("jam:" + frame.song, frame.title, frame.artist, durationMs = frame.duration,
                streamUrl = "jam://session/" + frame.song, source = TrackSource.LOCAL, genre = "Jam")
            p.pause()
            p.setPlaybackSpeed(1f)
            p.setMediaItem(item.toMediaItem(), target)
            p.prepare()
        }
        if (p.playerError != null) {
            status.update { it.copy(message = "Can’t play this file. Ask the host to change songs.") }
            return
        }
        playbackSync.follow(PlaybackSample(frame.song, frame.position, frame.duration,
            frame.playing, captured, received), now)
    }

    fun command(position: Long? = null): Boolean {
        if (!status.value.guest) return false
        if (guestSong.isNotBlank()) {
            val action = if (position != null) "seek" else if (player?.playWhenReady == true) "pause" else "play"
            commands.trySend(Request(action, guestSong, position ?: 0))
        }
        return true
    }

    private fun fail(message: String) {
        leave()
        status.value = JamState(message = message)
    }

    fun leave() {
        work?.cancel()
        work = null
        connection?.close()
        connection = null
        host?.close()
        host = null
        shared = null
        songKey = ""
        guestInvite = null
        guestSong = ""
        independent = false
        playbackSync.reset()
        status.value = JamState()
        val saved = previous ?: return
        previous = null
        val p = player ?: return
        p.pause()
        p.setPlaybackSpeed(1f)
        p.clearMediaItems()
        if (saved.items.isNotEmpty()) p.setMediaItems(saved.items, saved.index, saved.position)
        p.repeatMode = saved.repeat
        p.shuffleModeEnabled = saved.shuffle
    }

    companion object {
        private val MEDIA_URI = Regex("content://media/external/audio/media/[0-9]+")
    }
}
