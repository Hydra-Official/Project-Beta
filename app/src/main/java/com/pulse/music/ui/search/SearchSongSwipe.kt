package com.pulse.music.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.pulse.music.ui.components.Travel
import com.pulse.music.ui.theme.PulseBackground
import com.pulse.music.ui.theme.PulseGreen

@Composable
internal fun SearchSongSwipe(
    id: String,
    save: () -> Unit,
    queue: () -> Unit,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val offset = remember(id) { Travel(scope) }
    val onSave by rememberUpdatedState(save)
    val onQueue by rememberUpdatedState(queue)
    Box(Modifier.fillMaxWidth().clipToBounds().pointerInput(id) {
        val threshold = 72.dp.toPx()
        var distance = 0f
        detectHorizontalDragGestures(
            onDragStart = {
                offset.stop()
                distance = 0f
            },
            onHorizontalDrag = { change, amount ->
                change.consume()
                distance += amount
                offset.dragTo(distance.coerceIn(-threshold * 1.6f, threshold * 1.6f))
            },
            onDragCancel = { offset.settle(0f) },
            onDragEnd = {
                offset.settle(0f)
                if (distance <= -threshold) onSave()
                if (distance >= threshold) onQueue()
            },
        )
    }) {
        Box(Modifier.matchParentSize().background(PulseGreen).padding(horizontal = 12.dp)) {
            Text("Queue", Modifier.align(Alignment.CenterStart), color = Color.Black, style = MaterialTheme.typography.labelLarge)
            Text("Save", Modifier.align(Alignment.CenterEnd), color = Color.Black, style = MaterialTheme.typography.labelLarge)
        }
        Box(Modifier.fillMaxWidth().graphicsLayer { translationX = offset.value }.background(PulseBackground)) {
            content()
        }
    }
}
