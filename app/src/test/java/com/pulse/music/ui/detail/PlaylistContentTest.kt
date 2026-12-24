package com.pulse.music.ui.detail

import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.domain.model.UserPlaylist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistContentTest {
    private val playlist = UserPlaylist(2, "Weekend")
    private val first = Track("first", "Title", "Artist", durationMs = 150000L, streamUrl = "first")
    private val gap = first.copy(id = "unmatched:a", source = TrackSource.UNAVAILABLE, streamUrl = "")
    private val secondGap = gap.copy(id = "unmatched:b")

    @Test fun countDurationAndQueueExcludePlaceholders() {
        val state = playlistContent(playlist, listOf(gap, first, secondGap, first))
        assertEquals("Your playlist • 2 songs", state.subtitle)
        assertEquals(300000L, state.tracks.sumOf { it.durationMs })
        assertEquals(listOf(first, first), state.tracks)
        assertEquals(listOf(gap, secondGap), state.missingTracks)
    }

    @Test fun allMissingIsDifferentFromAnEmptyPlaylist() {
        val state = playlistContent(playlist, listOf(gap))
        assertTrue(state.tracks.isEmpty())
        assertEquals(listOf(gap), state.missingTracks)
        assertTrue(playlistContent(playlist, emptyList()).missingTracks.isEmpty())
    }

    @Test fun lastMatchRemovesTheIndicatorAndRestoresTheOriginalOrder() {
        val middle = first.copy(id = "middle")
        val state = playlistContent(playlist, listOf(first, middle, first))
        assertTrue(state.missingTracks.isEmpty())
        assertEquals(listOf(first, middle, first), state.tracks)
        assertEquals("Your playlist • 1 song", playlistContent(playlist, listOf(first, gap)).subtitle)
    }
}
