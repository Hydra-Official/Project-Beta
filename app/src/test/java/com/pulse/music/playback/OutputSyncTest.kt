package com.pulse.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OutputSyncTest {
    private val rate = 48000
    private val sync = OutputSync(rate)
    private var now = 0L

    @Test fun secondaryWaitsForCorrectedFramesEvenWhenClockGapAlreadyReadsZero() {
        val start = SyncStart(rate)
        assertTrue(!start.update(450, 7800, 5000))
        start.correction(19000)
        assertTrue(!start.update(650, 0, 12000))
        assertTrue(!start.update(740, 72, 16500))
        assertTrue(start.update(830, -54, 19000))
        assertTrue(!start.update(900, 0, 21000))
        start.reset()
        assertTrue(!start.ready)
    }

    @Test fun missingTimestampsCannotLeaveTheSecondaryPermanentlyMuted() {
        val start = SyncStart(rate)
        assertTrue(!start.update(600, null, 10000))
        assertTrue(start.update(2200, null, 84000))
    }

    @Test fun timeoutDoesNotExposeFramesQueuedBeforeCorrection() {
        val start = SyncStart(rate)
        start.correction(60000)
        assertTrue(!start.update(3300, null, 56000))
        assertTrue(start.update(3500, null, 62000))
    }

    @Test fun startupAlignsSmallerOffsetsBeforeJoining() {
        repeat(3) { sync.sample(it * 70L, 0, 720, 9600, starting = true) }
        assertEquals(720, sync.shift)
    }

    private fun sample(gap: Long?, head: Long = 0, queued: Long = 12000) {
        sync.sample(now, head, gap, queued)
        now += 250
    }

    @Test fun leadingOutputWaitsOnceAndIgnoresOldSamples() {
        repeat(3) { sample(4800) }
        assertEquals(4800, sync.shift)
        repeat(3) {
            sample(4800)
            assertEquals(0, sync.shift)
            assertEquals(rate, sync.speed)
        }
        repeat(4) { sample(0) }
        assertEquals(0, sync.shift)
        assertEquals(rate, sync.speed)
    }

    @Test fun laggingOutputCanOnlySkipBufferedAudio() {
        repeat(3) { sample(-9000, queued = 5000) }
        assertEquals(-2000, sync.shift)
    }

    @Test fun aSingleSpikeAndSmallJitterDoNotChangeSpeed() {
        for (gap in listOf(0L, 100L, 9000L, -30L, 40L)) {
            sample(gap)
            assertEquals(0, sync.shift)
            assertEquals(rate, sync.speed)
        }
    }

    @Test fun smallOffsetsChangeSpeedInTheCorrectDirection() {
        repeat(3) { sample(600) }
        assertTrue(sync.speed in 47520 until rate)
        repeat(3) { sample(-600) }
        assertTrue(sync.speed in (rate + 1)..48480)
        sync.reset()
        assertEquals(rate, sync.speed)
    }

    @Test fun missingTimestampsTrackDriftWithoutGuessingBluetoothLatency() {
        repeat(5) { sample(null, head = -7200) }
        assertEquals(rate, sync.speed)
        repeat(3) { sample(null, head = -6000) }
        assertTrue(sync.speed < rate)
        assertEquals(0, sync.shift)
        repeat(3) { sample(2400, head = -6000) }
        assertEquals(2400, sync.shift)
    }

    @Test fun convergesWithDelayedFeedbackAndIndependentClockDrift() {
        for (startMs in listOf(-125, -15, 15, 125)) {
            sync.reset()
            var gap = startMs * rate / 1000.0
            var pending = 0
            repeat(48) { tick ->
                sample(gap.toLong() + (tick % 3 - 1) * 48)
                // The correction is only audible after the queued audio drains.
                gap += (sync.speed - rate) / 4.0 + 2 - pending
                pending = sync.shift
            }
            assertTrue("Remaining gap in frames: $gap", kotlin.math.abs(gap) < rate / 150)
        }
    }
}
