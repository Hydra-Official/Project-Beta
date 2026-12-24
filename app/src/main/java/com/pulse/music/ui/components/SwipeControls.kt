package com.pulse.music.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

internal enum class Swipe { LEFT, RIGHT, UP, DOWN }

internal fun swipeDirection(x: Float, y: Float, threshold: Float): Swipe? = when {
    abs(x) >= threshold && abs(x) > 1.35f * abs(y) -> if (x < 0) Swipe.LEFT else Swipe.RIGHT
    abs(y) >= threshold && abs(y) > 1.35f * abs(x) -> if (y < 0) Swipe.UP else Swipe.DOWN
    else -> null
}

// Distance is normalized to one page. A deliberate reversal beats the distance threshold.
internal fun settleForward(distance: Float, velocity: Float, threshold: Float): Boolean = when {
    velocity < -1f -> false
    velocity > 1f && distance >= .04f -> true
    else -> distance >= threshold
}

@Stable
internal class Travel(private val scope: CoroutineScope) {
    var value by mutableFloatStateOf(0f)
        private set
    private var settling: Job? = null

    fun stop() {
        settling?.cancel()
        settling = null
    }

    fun dragTo(position: Float) {
        value = position
    }

    fun settle(target: Float, velocity: Float = 0f, finished: () -> Unit = {}) {
        stop()
        val from = value
        settling = scope.launch {
            if (from != target) {
                val speed = if ((target - from) * velocity > 0) velocity.coerceIn(-6f, 6f) else 0f
                val spec = spring<Float>(dampingRatio = 1f, stiffness = 650f, visibilityThreshold = .001f)
                animate(from, target, speed, spec) { x, _ ->
                    value = x.coerceIn(minOf(from, target), maxOf(from, target))
                }
            }
            value = target
            finished()
        }
    }
}

@Stable
internal class PlayerMotion(
    val sheet: Travel,
    val track: Travel,
    val previous: Int?,
    val next: Int?,
    private val skipNext: () -> Unit,
    private val skipPrevious: () -> Unit,
) {
    var sheetDistance = 1f
    var trackWidth = 1f
    val isOpen by derivedStateOf { sheet.value > 0f }
    fun expand() = sheet.settle(1f)
    fun collapse() = sheet.settle(0f)

    fun changeSong(direction: Int, velocity: Float = 0f) {
        val action = if (direction < 0) skipNext else skipPrevious
        if ((if (direction < 0) next else previous) == null) {
            track.settle(0f)
            action()
        } else {
            track.settle(direction.toFloat(), velocity, action)
        }
    }
}

@Composable
internal fun rememberPlayerMotion(
    state: PlaybackState,
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
): PlayerMotion {
    val scope = rememberCoroutineScope()
    val sheet = remember(scope, state.currentTrack != null) { Travel(scope) }
    val previous = state.previousIndex.takeIf { it in state.queue.indices && it != state.currentIndex }
    val next = state.nextIndex.takeIf { it in state.queue.indices && it != state.currentIndex }
    val track = remember(scope, state.currentIndex, state.currentTrack?.id, previous, next) { Travel(scope) }
    DisposableEffect(sheet) { onDispose { sheet.stop() } }
    DisposableEffect(track) { onDispose { track.stop() } }
    return remember(sheet, track, onNext, onPrevious) {
        PlayerMotion(sheet, track, previous, next, onNext, onPrevious)
    }
}

/** Only the layer translations observe pointer movement. The adjacent item is already laid out. */
@Composable
internal fun TrackStrip(
    state: PlaybackState,
    motion: PlayerMotion,
    modifier: Modifier = Modifier,
    content: @Composable (Track, Boolean) -> Unit,
) {
    Box(modifier.clipToBounds()) {
        for (page in -1..1) {
            val index = when (page) {
                -1 -> motion.previous
                1 -> motion.next
                else -> state.currentIndex
            } ?: continue
            val item = (if (page == 0) state.currentTrack else state.queue.getOrNull(index)) ?: continue
            // A two-track looping queue can have the same neighbor on both sides.
            key(index, page == -1 && motion.previous == motion.next) {
                Box(
                    Modifier.fillMaxWidth()
                        .graphicsLayer { translationX = (page + motion.track.value) * size.width }
                        .then(if (page == 0) Modifier else Modifier.clearAndSetSemantics { }),
                ) { content(item, page == 0) }
            }
        }
    }
}

/** Yield to the seek bar, scrolling lyrics and nested controls before taking a drag. */
@Composable
internal fun Modifier.playerSwipes(
    motion: PlayerMotion,
    mini: Boolean,
    accepts: (Swipe) -> Boolean = { true },
): Modifier {
    val allowed by rememberUpdatedState(accepts)
    return pointerInput(motion, mini) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, Offset.Zero)
            var delta = Offset.Zero
            var active: Travel? = null
            var origin = 0f
            var span = 1f
            val resting = if (mini) 0f else 1f
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.singleOrNull() ?: break
                    if (change.id != down.id || change.isConsumed) break
                    // Both positions share this frame's coordinates even when the sheet moves.
                    delta += change.position - change.previousPosition
                    tracker.addPosition(change.uptimeMillis, delta)
                    if (active == null) {
                        if (!change.pressed) break
                        if (delta.getDistance() < viewConfiguration.touchSlop) continue
                        val direction = swipeDirection(delta.x, delta.y, 0f)?.takeIf(allowed) ?: break
                        when (direction) {
                            Swipe.UP, Swipe.DOWN -> {
                                if (mini != (direction == Swipe.UP) && motion.sheet.value == resting) break
                                active = motion.sheet
                                span = motion.sheetDistance
                            }
                            Swipe.LEFT, Swipe.RIGHT -> {
                                active = motion.track
                                span = if (mini) motion.trackWidth else size.width.toFloat()
                            }
                        }
                        active.stop()
                        origin = active.value
                    }
                    change.consume()
                    val vertical = active === motion.sheet
                    val position = origin + (if (vertical) -delta.y else delta.x) / span
                    active.dragTo(when {
                        vertical -> position.coerceIn(0f, 1f)
                        position < 0 && motion.next == null -> position.coerceAtLeast(-1f) * .12f
                        position > 0 && motion.previous == null -> position.coerceAtMost(1f) * .12f
                        else -> position.coerceIn(-1f, 1f)
                    })
                    if (!change.pressed) {
                        val velocity = tracker.calculateVelocity()
                        if (vertical) {
                            val v = -velocity.y / span
                            val distance = if (mini) active.value else 1f - active.value
                            val threshold = if (mini) 32.dp.toPx() / span else 72.dp.toPx() / span
                            val commit = settleForward(distance, if (mini) v else -v, threshold)
                            active.settle(if (commit) 1f - resting else resting, v)
                        } else {
                            val v = velocity.x / span
                            val direction = position.sign.toInt()
                            if (direction != 0 && settleForward(abs(position), direction * v, 56.dp.toPx() / span)) {
                                motion.changeSong(direction, v)
                            } else active.settle(0f, v)
                        }
                        active = null
                        break
                    }
                }
            } finally {
                active?.settle(if (active === motion.sheet) resting else 0f)
            }
        }
    }
}
