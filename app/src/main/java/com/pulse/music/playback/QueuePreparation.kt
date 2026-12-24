package com.pulse.music.playback

import com.pulse.music.domain.model.Track
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Give the player a short, immediately usable prefix of a long playlist. Keep indices
 * stable, including when the selected track is in the middle. Only metadata conversion
 * runs on the worker. The owner calls start/finish on the player's thread.
 */
internal class QueuePreparation<T>(
    private val scope: CoroutineScope,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
    private val convert: (Track) -> T,
) {
    private var conversion: Job? = null
    private var finishNow: (() -> Unit)? = null

    fun start(
        tracks: List<Track>,
        index: Int,
        startPlayer: (List<T>) -> Unit,
        append: (List<T>) -> Unit,
    ) {
        conversion?.cancel()
        conversion = null
        finishNow = null
        val end = maxOf(8, index + 2).coerceAtMost(tracks.size)
        startPlayer(tracks.subList(0, end).map(convert))
        if (end == tracks.size) return

        val tail = tracks.subList(end, tracks.size)
        finishNow = { append(tail.map(convert)) }
        conversion = scope.launch {
            val items = withContext(worker) {
                tail.map { track ->
                    ensureActive()
                    convert(track)
                }
            }
            finishNow = null
            conversion = null
            append(items)
        }
    }

    // A quick queue edit must apply to the entire playlist, in the original order.
    fun finish() {
        val complete = finishNow ?: return
        conversion?.cancel()
        conversion = null
        finishNow = null
        complete()
    }
}
