@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.pulse.music.playback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioOutput
import androidx.media3.exoplayer.audio.AudioOutputProvider.OutputConfig
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutput
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioOutput
import androidx.media3.exoplayer.audio.ForwardingAudioOutputProvider
import com.pulse.music.BuildConfig
import java.nio.ByteBuffer

internal class MultiRenderersFactory(context: Context) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(context: Context, enableFloatOutput: Boolean,
                                enableAudioOutputPlaybackParams: Boolean): AudioSink {
        val provider = AudioTrackAudioOutputProvider.Builder(context).build()
        val outputs = object : ForwardingAudioOutputProvider(provider) {
            override fun getAudioOutput(config: OutputConfig): AudioOutput {
                val primary = provider.getAudioOutput(config)
                if (config.isOffload || config.isTunneling || config.encoding != AudioFormat.ENCODING_PCM_16BIT) {
                    MultiAudio.select(null)
                    return primary
                }
                return MultiOutput(primary)
            }
        }
        return DefaultAudioSink.Builder(context).setAudioOutputProvider(outputs).build()
    }
}

private class Mirror(val device: OutputDevice, val track: AudioTrack, var origin: Long) {
    val timestamp = AudioTimestamp()
    val sync = OutputSync(track.sampleRate)
    val start = SyncStart(track.sampleRate)
    var lastPosition = 0
    var progressStart = 0
    private var skipBytes = 0
    private val frameBytes = track.channelCount * 2

    fun align(frames: Int) {
        if (frames > 0) {
            write(ByteBuffer.allocateDirect(frames * frameBytes))
        } else {
            skipBytes += -frames * frameBytes
        }
        origin -= frames
    }

    private var pending: ByteBuffer? = null

    // A nonblocking write may accept only part of the buffer during a route change.
    // Keep up to 250 ms in order without blocking the primary audio thread.
    fun write(data: ByteBuffer) {
        if (skipBytes > 0) {
            val skip = minOf(data.remaining(), skipBytes)
            data.position(data.position() + skip)
            skipBytes -= skip
        }
        val queued = pending
        if (queued != null && queued.position() > 0) {
            queued.flip()
            check(track.write(queued, queued.remaining(), AudioTrack.WRITE_NON_BLOCKING) >= 0)
            queued.compact()
        }
        if ((queued == null || queued.position() == 0) && data.hasRemaining()) {
            check(track.write(data, data.remaining(), AudioTrack.WRITE_NON_BLOCKING) >= 0)
        }
        if (data.hasRemaining()) {
            val tail = queued ?: ByteBuffer.allocateDirect(track.sampleRate * track.channelCount * 2 / 4)
                .also { pending = it }
            check(data.remaining() <= tail.remaining()) { "Output fell behind" }
            tail.put(data)
        }
    }
}

// Media3 owns the primary clock. Each other output gets exactly the bytes
// accepted by the primary, including when a decoder buffer is only partly written.
private class MultiOutput(private val primary: AudioTrackAudioOutput) : ForwardingAudioOutput(primary) {
    private val main = primary.audioTrack
    private val rate = main.sampleRate
    private val bytesPerFrame = main.channelCount * 2
    private val mirrors = mutableListOf<Mirror>()
    private var applied: MultiState? = null
    private var volume = 1f
    private var playing = false
    private var written = 0L
    private var nextCheck = 0L
    private var started = 0L
    private var waiting = false
    private var reports = 0
    private var lastMain = 0
    private var lastProgress = 0L
    private var mismatchSince = 0L
    private var retryId = -1L
    private var retryAt = 0L
    private var replaceAfter = 0L
    private var preferredId: Int? = null
    private val primaryTime = AudioTimestamp()

    private fun update() {
        val state = MultiAudio.settings.value
        if (state === applied) return
        val group = state.active
        if (group == null) {
            detach()
            applied = state
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (state.requestId == retryId && now < retryAt) return
        if (playing && group !== applied?.active && now - state.selectedAt < 200) return
        try {
            // Let Android drop the old route preferences before applying the
            // next pair. Holding one preference can cause a route reset loop.
            if (playing && applied?.active != null && group !== applied?.active) {
                detach()
                replaceAfter = SystemClock.elapsedRealtime() + 300
                return
            }
            if (playing && now < replaceAfter) return
            if (group !== applied?.active || state.delays != applied?.delays ||
                state.autoSync != applied?.autoSync || mirrors.isEmpty()) {
                detach(keepPrimary = preferredId == group.primary.id)
                val queued = (written - primary.positionUs * rate / 1_000_000)
                    .coerceIn(0, main.bufferSizeInFrames.toLong()).toInt()
                for (device in group.others) {
                    val lead = queued + state.delayMs(device) * rate / 1000
                    val track = AudioTrack.Builder().setAudioFormat(main.format)
                        .setAudioAttributes(if (Build.VERSION.SDK_INT >= 29) main.audioAttributes else
                            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setBufferSizeInBytes((main.bufferSizeInFrames + rate * 3 / 4) * bytesPerFrame)
                        .build()
                    mirrors.add(Mirror(device, track, written - lead))
                    check(track.setPreferredDevice(device.info))
                    if (Build.VERSION.SDK_INT >= 31) track.setStartThresholdInFrames(rate / 50)
                    if (lead > 0) {
                        val pad = ByteArray(lead * bytesPerFrame)
                        check(track.write(pad, 0, pad.size, AudioTrack.WRITE_NON_BLOCKING) == pad.size)
                    }
                }
                if (preferredId != group.primary.id) {
                    check(main.setPreferredDevice(group.primary.info))
                    preferredId = group.primary.id
                }
                reports = 0
                if (playing) arm()
            }
            applied = state
            setVolume(volume)
        } catch (error: RuntimeException) {
            fail(state, error)
        }
    }

    private fun fail(state: MultiState, error: RuntimeException) {
        detach()
        val latest = MultiAudio.settings.value
        if (latest.requestId != state.requestId || latest.active !== state.active) return
        if (BuildConfig.DEBUG) Log.w("BetaMulti", "Output lost: ${state.active?.types}", error)
        if (retryId != state.requestId) {
            retryId = state.requestId
            retryAt = SystemClock.elapsedRealtime() + 400
        } else {
            MultiAudio.switchFailed(state)
        }
    }

    private fun arm() {
        started = SystemClock.elapsedRealtime()
        nextCheck = started + 250
        lastProgress = started
        mismatchSince = 0L
        for (mirror in mirrors) {
            mirror.sync.reset()
            mirror.start.reset()
            mirror.progressStart = mirror.track.playbackHeadPosition
            if (mirror.track.playbackRate != rate) mirror.track.playbackRate = rate
        }
        waiting = true
    }

    private fun startWhenReady() {
        if (!waiting || !playing) return
        if (main.playbackHeadPosition <= 0 && SystemClock.elapsedRealtime() - started < 750) return
        waiting = false
        try {
            mirrors.forEach { it.track.play() }
        } catch (error: RuntimeException) {
            applied?.let { fail(it, error) }
        }
    }

    private fun detach(keepPrimary: Boolean = false) {
        waiting = false
        applied = null
        mirrors.forEach { it.track.release() }
        mirrors.clear()
        if (!keepPrimary && preferredId != null) {
            main.setPreferredDevice(null)
            preferredId = null
            super.setVolume(volume)
        }
    }

    override fun setVolume(volume: Float) {
        this.volume = volume
        val state = applied
        val group = state?.active ?: return super.setVolume(volume)
        super.setVolume(volume * state.gain(group.primary))
        mirrors.forEach {
            val muted = state.autoSync && !it.start.ready
            it.track.setVolume(if (muted) 0f else volume * state.gain(it.device))
        }
    }

    override fun play() {
        update()
        super.play()
        playing = true
        if (mirrors.isNotEmpty()) {
            arm()
            setVolume(volume)
        }
    }

    override fun pause() {
        playing = false
        mirrors.forEach { it.track.pause() }
        super.pause()
    }

    override fun getPositionUs(): Long {
        startWhenReady()
        return super.getPositionUs()
    }

    override fun flush() {
        detach()
        written = 0L
        super.flush()
    }

    override fun stop() {
        playing = false
        for (mirror in mirrors) {
            if (waiting) mirror.track.play()
            mirror.track.stop()
        }
        waiting = false
        super.stop()
    }

    override fun release() {
        detach()
        super.release()
    }

    override fun write(buffer: ByteBuffer, encodedAccessUnitCount: Int, presentationTimeUs: Long): Boolean {
        update()
        val start = buffer.position()
        val result = super.write(buffer, encodedAccessUnitCount, presentationTimeUs)
        val count = buffer.position() - start
        written += count / bytesPerFrame
        val state = applied ?: return result
        val group = state.active ?: return result
        try {
            val data = buffer.duplicate()
            data.limit(buffer.position())
            for (mirror in mirrors) {
                data.position(start)
                mirror.write(data)
            }
            startWhenReady()
            if (playing && mirrors.isNotEmpty() && SystemClock.elapsedRealtime() >= nextCheck) {
                checkRoutes(group, state)
            }
        } catch (error: RuntimeException) {
            fail(state, error)
        }
        return result
    }

    private fun checkRoutes(group: OutputGroup, state: MultiState) {
        val now = SystemClock.elapsedRealtime()
        nextCheck = now + if (state.autoSync && mirrors.any { !it.start.ready }) 65 else 250
        if (waiting || main.routedDevice?.id != group.primary.id ||
            mirrors.any { it.track.routedDevice?.id != it.device.id }) {
            if (mismatchSince == 0L) mismatchSince = now
            check(now - mismatchSince < 1500) { "Requested routes did not stay separate" }
            return
        }
        mismatchSince = 0L
        val position = main.playbackHeadPosition
        var advanced = position != lastMain
        lastMain = position
        for (mirror in mirrors) {
            val head = mirror.track.playbackHeadPosition
            if (head == mirror.lastPosition) advanced = false
            mirror.lastPosition = head
            // During a routing loop Android can report two active devices
            // while advancing only a few frames on each recreated track.
            if (now - started >= 1600 && !mirror.start.ready && state.autoSync) {
                check(head - mirror.progressStart >= (now - started) * rate / 2500) {
                    "Output did not start advancing"
                }
            }
        }
        if (advanced) {
            lastProgress = now
            if (BuildConfig.DEBUG && reports++ < 3) Log.d("BetaMulti",
                "Concurrent ${group.types} frames: $position " + mirrors.joinToString(" ") { it.lastPosition.toString() })
        } else {
            check(now - lastProgress < 1500) { "Output stalled" }
        }
        if (!state.autoSync || !advanced || now - started < 500) return
        val nowNs = System.nanoTime()
        val mainFrame = main.presentationFrame(primaryTime, nowNs, rate)
        for (mirror in mirrors) {
            val track = mirror.track
            val otherFrame = track.presentationFrame(mirror.timestamp, nowNs, track.playbackRate)
            val gap = if (mainFrame != null && otherFrame != null)
                mirror.origin + otherFrame - mainFrame else null
            val headGap = mirror.origin + mirror.lastPosition - position
            val queued = written - mirror.origin - mirror.lastPosition
            val sync = mirror.sync
            sync.sample(now, headGap, gap, queued, starting = !mirror.start.ready)
            if (BuildConfig.DEBUG && (now - started < 9000 || sync.shift != 0)) {
                Log.d("BetaSync", "${group.types} t=${now-started} skewMs=${gap?.let { it*1000/rate }} " +
                    "headsMs=${headGap*1000/rate} shiftMs=${sync.shift*1000/rate} rate=${sync.speed}")
            }
            if (sync.shift != 0) {
                val end = written - mirror.origin
                mirror.align(sync.shift)
                mirror.start.correction(maxOf(end, written - mirror.origin))
            }
            if (mirror.start.update(now - started, gap, otherFrame ?: mirror.lastPosition.toLong())) {
                track.setVolume(volume * state.gain(mirror.device))
                if (BuildConfig.DEBUG) Log.d("BetaSync", "${group.types} joined t=${now-started} " +
                    "skewMs=${gap?.let { it*1000/rate }}")
            }
            if (track.playbackRate != sync.speed) track.playbackRate = sync.speed
        }
    }

    private fun AudioTrack.presentationFrame(stamp: AudioTimestamp, now: Long, speed: Int): Long? {
        if (!getTimestamp(stamp) || stamp.framePosition <= 0) return null
        val elapsed = now - stamp.nanoTime
        if (elapsed !in -500_000_000L..500_000_000L) return null
        return stamp.framePosition + elapsed * speed / 1_000_000_000L
    }
}
