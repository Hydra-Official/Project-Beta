package com.pulse.music.playback.jam

/** The sync layer controls an already loaded item. Audio loading belongs to the caller. */
internal interface SyncPlayer {
    val item: String
    val positionMs: Long
    val ready: Boolean
    val failed: Boolean
    var playing: Boolean
    var speed: Float
    fun seek(positionMs: Long)
}

internal data class PlaybackSample(
    val item: String,
    val positionMs: Long,
    val durationMs: Long,
    val playing: Boolean,
    // Both times use the receiving device's monotonic clock. No wall-clock sync is needed.
    val capturedAtMs: Long,
    val receivedAtMs: Long,
)

/** No URLs, media resolvers, network clients, or file access are used here. */
internal class PlaybackSync(private val player: SyncPlayer) {
    private var item = ""
    private var receivedAt = Long.MIN_VALUE
    private var lastSeekAt: Long? = null
    private var lastSampleAt: Long? = null

    private val errors = ArrayDeque<Long>(6)

    fun reset() {
        errors.clear()
        item = ""
        receivedAt = Long.MIN_VALUE
        lastSeekAt = null
        lastSampleAt = null
        player.speed = 1f
    }

    fun follow(sample: PlaybackSample, nowMs: Long) {
        if (sample.receivedAtMs < receivedAt || sample.receivedAtMs > nowMs ||
            sample.capturedAtMs > sample.receivedAtMs
        ) return
        // A delayed packet must not restart playback after a connection interruption.
        if (nowMs - sample.receivedAtMs > MAX_SAMPLE_AGE_MS) {
            expire(nowMs)
            return
        }
        receivedAt = sample.receivedAtMs
        lastSampleAt = sample.receivedAtMs
        if (sample.item.isBlank() || sample.item != player.item || player.failed) {
            player.playing = false
            player.speed = 1f
            return
        }
        if (item != sample.item) {
            errors.clear()
            item = sample.item
            lastSeekAt = null
            player.speed = 1f
        }

        // Pause immediately, even while a decoder is buffering. A buffered player
        // resumes only after its position has been aligned with the new sample.
        if (!sample.playing) player.playing = false
        if (!player.ready) {
            errors.clear()
            player.playing = false
            player.speed = 1f
            return
        }
        val elapsed = if (sample.playing) (nowMs - sample.capturedAtMs).coerceAtLeast(0) else 0
        val base = sample.positionMs.coerceAtLeast(0)
        val target = (base + elapsed.coerceAtMost(Long.MAX_VALUE - base))
            .coerceAtMost(sample.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE)
        val position = player.positionMs.coerceAtLeast(0)
        val moving = sample.playing && player.playing
        val error = target - position
        // Media3 can publish positions in 250 ms steps on either phone. Filter
        // this quantization while still applying explicit large jumps immediately.
        val fix = if (moving && kotlin.math.abs(error) < 500) {
            if (errors.size == 6) errors.removeFirst()
            errors.addLast(error)
            val mean = errors.average().toLong()
            if (errors.size < 4) Alignment()
            else correction(target, mean, true, player.speed)
        } else {
            errors.clear()
            alignment(target, position, moving, player.speed)
        }
        val previousSeek = lastSeekAt
        if (fix.seek != null && (previousSeek == null || nowMs - previousSeek >= SEEK_INTERVAL_MS ||
                !sample.playing)
        ) {
            errors.clear()
            player.seek(fix.seek)
            lastSeekAt = nowMs
        }
        player.speed = fix.speed
        player.playing = sample.playing
    }

    fun expire(nowMs: Long) {
        val last = lastSampleAt ?: return
        if (nowMs - last > MAX_SAMPLE_AGE_MS) {
            player.playing = false
            player.speed = 1f
        }
    }

    companion object {
        private const val SEEK_INTERVAL_MS = 750L
        private const val MAX_SAMPLE_AGE_MS = 2000L
    }
}

internal data class Alignment(val seek: Long? = null, val speed: Float = 1f)

internal fun alignment(target: Long, position: Long, playing: Boolean, speed: Float = 1f): Alignment {
    val delta = target.coerceAtLeast(0) - position.coerceAtLeast(0)
    return correction(target, delta, playing, speed)
}

private fun correction(target: Long, delta: Long, playing: Boolean, speed: Float): Alignment {
    return when {
        kotlin.math.abs(delta) > if (playing) 180 else 20 -> Alignment(seek = target)
        !playing || kotlin.math.abs(delta) <= 12 -> Alignment()
        // Keep correcting until close, then tolerate jitter without repeatedly
        // reconfiguring the audio processor on every network update.
        delta > 45 || (speed > 1f && delta > 12) -> Alignment(speed = 1.04f)
        delta < -45 || (speed < 1f && delta < -12) -> Alignment(speed = .96f)
        else -> Alignment()
    }
}
