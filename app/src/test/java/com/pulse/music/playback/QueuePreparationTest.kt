package com.pulse.music.playback

import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QueuePreparationTest {
    private fun tracks(size: Int) = List(size) { i ->
        Track("local:$i", "Item $i", "Test", streamUrl = "content://media/$i", source = TrackSource.LOCAL)
    }

    @Test
    fun `play starts with eight metadata items and appends the rest in order`() = runTest {
        val playlist = tracks(1000)
        val converted = mutableListOf<String>()
        val queue = mutableListOf<String>()
        val preparation = QueuePreparation(this, StandardTestDispatcher(testScheduler)) {
            it.id.also(converted::add)
        }
        preparation.start(playlist, 0, { queue.addAll(it) }, { queue.addAll(it) })
        assertEquals(8, converted.size)
        assertEquals(playlist.take(8).map(Track::id), queue)
        advanceUntilIdle()
        assertEquals(playlist.map(Track::id), queue)
        assertEquals(1000, converted.size)
    }

    @Test
    fun `middle selection keeps its index and an immediate edit follows the complete queue`() = runTest {
        val playlist = tracks(60)
        val queue = mutableListOf<String>()
        val preparation = QueuePreparation(this, StandardTestDispatcher(testScheduler)) { it.id }
        preparation.start(playlist, 20, { queue.addAll(it) }, { queue.addAll(it) })
        assertEquals(playlist[20].id, queue[20])
        assertEquals(playlist[21].id, queue[21])
        preparation.finish()
        queue.add("added")
        advanceUntilIdle()
        assertEquals(playlist.map(Track::id) + "added", queue)
    }

    @Test
    fun `a later selection cancels pending work and preserves duplicates`() = runTest {
        val playlist = tracks(25)
        val queue = mutableListOf<String>()
        val preparation = QueuePreparation(this, StandardTestDispatcher(testScheduler)) { it.id }
        val start: (List<String>) -> Unit = { queue.clear(); queue.addAll(it) }
        preparation.start(playlist, 0, start) { queue.addAll(it) }
        val next = playlist.reversed() + playlist
        preparation.start(next, 4, start) { queue.addAll(it) }
        advanceUntilIdle()
        assertEquals(next.map(Track::id), queue)
    }

    @Test
    fun `single tracks and last item selections have no deferred tail`() = runTest {
        val preparation = QueuePreparation(this, StandardTestDispatcher(testScheduler)) { it.id }
        for (items in listOf(tracks(1), tracks(30))) {
            preparation.start(items, items.lastIndex, { assertEquals(items.map(Track::id), it) }) {
                error("Unexpected append")
            }
        }
        advanceUntilIdle()
    }
}
