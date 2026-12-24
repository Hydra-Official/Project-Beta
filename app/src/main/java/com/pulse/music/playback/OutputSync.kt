package com.pulse.music.playback

import kotlin.math.abs

/** All offsets are frames of the original PCM. Positive means the secondary leads. */
internal class OutputSync(private val rate: Int) {
    private var previous = 0L
    private var older = 0L
    private var samples = 0
    private var timed = false
    private var baseline: Long? = null
    private var settleUntil = 0L
    var shift = 0
        private set
    var speed = rate
        private set

    fun reset() {
        samples = 0
        baseline = null
        settleUntil = 0
        speed = rate
        shift = 0
    }

    // Never mix a presentation timestamp with a raw playback head. Without
    // paired timestamps we can track drift, but cannot infer Bluetooth delay.
    fun sample(nowMs: Long, headGap: Long, presentationGap: Long?, queued: Long, starting: Boolean = false) {
        shift = 0
        if (nowMs < settleUntil) return
        if (timed != (presentationGap != null)) {
            timed = presentationGap != null
            samples = 0
            speed = rate
        }
        val gap = if (presentationGap != null) {
            baseline = headGap - presentationGap
            presentationGap
        } else {
            headGap - (baseline ?: headGap.also { baseline = it })
        }
        if (abs(gap) > rate / 2) {
            samples = 0
            speed = rate
            return
        }
        val median = gap.coerceIn(minOf(previous, older), maxOf(previous, older))
        older = previous
        previous = gap
        if (++samples < 3) return

        // Correct a stable startup offset once in the queued PCM. Let the
        // changed audio reach the device before taking another measurement.
        val threshold = if (starting) rate / 100 else rate / 50
        if (timed && abs(median) > threshold && abs(gap - median) < rate / 80) {
            val available = (queued - rate / 16).coerceIn(0L, rate * 35L / 100)
            shift = median.coerceIn(-available, rate * 35L / 100).toInt()
            if (shift != 0) {
                samples = 0
                speed = rate
                settleUntil = nowMs + 500 + queued.coerceIn(0, rate.toLong()) * 1000 / rate
                return
            }
        }
        val tolerance = if (timed) rate / 250 else rate / 60
        val adjust = if (abs(median) <= tolerance) 0 else
            (median / 2).toInt().coerceIn(-rate / 100, rate / 100)
        speed = rate - adjust
    }
}

// The computed offset changes as soon as a correction is queued. The listener
// still hears the old frames until the hardware reaches the corrected buffer.
internal class SyncStart(private val rate: Int) {
    var ready = false
        private set
    private var correctedFrom = 0L
    private var aligned = 0

    fun reset() {
        ready = false
        correctedFrom = 0L
        aligned = 0
    }

    fun correction(frame: Long) {
        correctedFrom = frame
        aligned = 0
    }

    fun update(elapsedMs: Long, gap: Long?, presented: Long): Boolean {
        if (ready) return false
        aligned = if (gap != null && abs(gap) <= rate / 100) aligned + 1 else 0
        // Some Bluetooth stacks never provide presentation timestamps.
        val timeout = (gap == null && elapsedMs >= 2200) || elapsedMs >= 3200
        ready = (aligned >= 2 || timeout) && presented >= correctedFrom
        return ready
    }
}
