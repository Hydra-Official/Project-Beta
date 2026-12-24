package com.pulse.music.playback.jam

import org.junit.Assert.*
import org.junit.Test

class PlaybackSyncTest {
    private class TestPlayer : SyncPlayer {
        override var item = "recording-a"
        override var positionMs = 0L
        override var ready = true
        override var failed = false
        override var playing = false
        override var speed = 1f
        val seeks = mutableListOf<Long>()
        override fun seek(positionMs: Long) {
            seeks += positionMs
            this.positionMs = positionMs
        }
    }

    private fun sample(
        position: Long = 4000, playing: Boolean = true, captured: Long = 950,
        received: Long = 1000, item: String = "recording-a", duration: Long = 60_000,
    ) = PlaybackSample(item, position, duration, playing, captured, received)

    @Test fun twoPlayersCatchUpUsingTheirOwnPositionsAndTheSameSample() {
        val first = TestPlayer().apply { positionMs = 1000 }
        val second = TestPlayer().apply { positionMs = 8000 }
        PlaybackSync(first).follow(sample(), 1030)
        PlaybackSync(second).follow(sample(), 1030)
        assertEquals(listOf(4080L), first.seeks)
        assertEquals(first.seeks, second.seeks)
        assertTrue(first.playing && second.playing)
    }

    @Test fun pauseArrivesImmediatelyDuringBufferingThenSeeksWhenReady() {
        val p = TestPlayer().apply { playing = true; ready = false; speed = 1.04f }
        val sync = PlaybackSync(p)
        sync.follow(sample(playing = false), 1000)
        assertFalse(p.playing)
        assertTrue(p.seeks.isEmpty())
        assertEquals(1f, p.speed)
        p.ready = true
        sync.follow(sample(playing = false, received = 1200), 1200)
        assertEquals(listOf(4000L), p.seeks)
        assertFalse(p.playing)
    }

    @Test fun bufferedGuestRejoinsAtCurrentHostPosition() {
        val p = TestPlayer().apply { ready = false }
        val sync = PlaybackSync(p)
        sync.follow(sample(), 1000)
        assertFalse(p.playing)
        assertTrue(p.seeks.isEmpty())
        p.ready = true
        sync.follow(sample(position = 7000, captured = 3950, received = 4000), 4010)
        assertEquals(listOf(7060L), p.seeks)
        assertTrue(p.playing)
    }

    @Test fun smallDriftChangesSpeedWithoutSeekingOrLoadingAnything() {
        val p = TestPlayer().apply { playing = true; positionMs = 4000 }
        val sync = PlaybackSync(p)
        sync.follow(sample(captured = 1000), 1000)
        repeat(4) { sync.follow(sample(captured = 1000, received = 1100), 1100) }
        assertTrue(p.speed > 1f)
        assertTrue(p.seeks.isEmpty())
        p.positionMs = 4700
        sync.follow(sample(captured = 1200, received = 1200), 1200)
        // A large error is corrected with a single seek.
        assertEquals(listOf(4000L), p.seeks)
    }

    @Test fun staleAndFutureSamplesCannotStartPlayback() {
        val p = TestPlayer()
        val sync = PlaybackSync(p)
        sync.follow(sample(), 4000)
        sync.follow(sample(captured = 5000, received = 5010), 4000)
        sync.follow(sample(captured = 2000, received = 1500), 2000)
        assertFalse(p.playing)
        assertTrue(p.seeks.isEmpty())
    }

    @Test fun olderSampleCannotUndoARecentPause() {
        val p = TestPlayer()
        val sync = PlaybackSync(p)
        sync.follow(sample(playing = false, captured = 1200, received = 1200), 1200)
        sync.follow(sample(), 1300)
        assertFalse(p.playing)
        assertEquals(4000L, p.positionMs)
    }

    @Test fun connectionInterruptionPausesThenResumesFromFreshPosition() {
        val p = TestPlayer()
        val sync = PlaybackSync(p)
        sync.follow(sample(), 1000)
        sync.expire(2900)
        assertTrue(p.playing)
        sync.expire(3001)
        assertFalse(p.playing)
        assertEquals(1f, p.speed)
        sync.follow(sample(position = 8500, captured = 5450, received = 5500), 5510)
        assertEquals(8560L, p.positionMs)
        assertTrue(p.playing)
    }

    @Test fun repeatedLargeErrorsAreRateLimitedButUserPauseSeeksImmediately() {
        val p = TestPlayer()
        val sync = PlaybackSync(p)
        sync.follow(sample(), 1000)
        sync.follow(sample(position = 12000, received = 1100), 1100)
        assertEquals(1, p.seeks.size)
        sync.follow(sample(position = 18000, received = 1200, playing = false), 1200)
        assertEquals(listOf(4050L, 18000L), p.seeks)
    }

    @Test fun changingLoadedItemAllowsImmediateAlignmentToTheNewTrack() {
        val p = TestPlayer()
        val sync = PlaybackSync(p)
        sync.follow(sample(), 1000)
        p.item = "recording-b"
        sync.follow(sample(item = "recording-b", received = 1100, position = 12000), 1100)
        assertEquals(2, p.seeks.size)
        assertEquals(12150L, p.positionMs)
    }

    @Test fun missingOrDifferentItemDoesNotChooseALoadOrStartAnotherTrack() {
        for (id in listOf("", "recording-b")) {
            val p = TestPlayer().apply { playing = true; speed = .96f }
            PlaybackSync(p).follow(sample(item = id), 1000)
            assertEquals("recording-a", p.item)
            assertFalse(p.playing)
            assertTrue(p.seeks.isEmpty())
            assertEquals(1f, p.speed)
        }
    }

    @Test fun targetsAreBoundedByDurationAndResetClearsSpeedAndSessionAge() {
        val p = TestPlayer()
        val sync = PlaybackSync(p)
        sync.follow(sample(position = 59980), 1200)
        assertEquals(60000L, p.positionMs)
        p.speed = 1.04f
        sync.reset()
        assertEquals(1f, p.speed)
        sync.follow(sample(position = -800, playing = false, received = 500, captured = 500), 500)
        assertEquals(0L, p.positionMs)
    }

    @Test fun bufferingCannotResumeUntilReadyAndAligned() {
        val p = TestPlayer().apply { playing = true; ready = false }
        val sync = PlaybackSync(p)
        sync.follow(sample(), 1000)
        assertFalse(p.playing)
        p.ready = true
        sync.follow(sample(position = 6100, captured = 3100, received = 3100), 3100)
        assertEquals(6100L, p.positionMs)
        assertTrue(p.playing)
    }

    @Test fun smallClockNoiseDoesNotToggleSpeedOnEverySample() {
        val p = TestPlayer().apply { playing = true }
        val sync = PlaybackSync(p)
        fun drift(delta: Long): Float {
            p.positionMs = 4000L - delta
            repeat(6) { sync.follow(sample(captured = 1000), 1000) }
            return p.speed
        }
        assertEquals(1f, drift(33))
        assertEquals(1.04f, drift(70))
        assertEquals(1.04f, drift(33))
        assertEquals(1f, drift(10))
        assertEquals(1f, drift(-20))
        assertEquals(.96f, drift(-60))
        assertEquals(1f, drift(-5))
    }

    @Test fun steppedPlayerClocksDoNotCauseRepeatedSeeks() {
        val p = TestPlayer().apply { playing = true }
        val sync = PlaybackSync(p)
        repeat(24) { i ->
            val time = 1000L + i * 120
            p.positionMs = 4000L + if (i % 2 == 0) 210 else -210
            sync.follow(sample(captured = time, received = time), time)
            assertEquals(1f, p.speed)
        }
        assertTrue(p.seeks.isEmpty())
    }
}
