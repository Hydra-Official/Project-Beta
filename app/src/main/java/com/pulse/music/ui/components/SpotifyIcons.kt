package com.pulse.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.music.ui.theme.PulseGreen
import com.pulse.music.ui.theme.PulseTextPrimary
import com.pulse.music.ui.theme.PulseTextSecondary

/**
 * Total height of the floating bottom chrome (bottom nav bar + optional mini-player)
 * so scrollable screens can add matching bottom contentPadding while still letting
 * items scroll smoothly behind the translucent bottom gradient.
 */
val LocalBottomChromePadding = compositionLocalOf { 84.dp }

@Composable
fun BetaProfileBadge(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    letter: String = "B",
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF1F1F1F))
            .border(1.5.dp, Color(0xFF3E3E3E), CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.48f).sp,
            ),
            color = PulseGreen,
        )
    }
}

/**
 * Spotify 2026-style Save / Added control:
 * - Saved: solid green circle (#1ED760) with crisp black checkmark
 * - Unsaved: clean circular '+' outline
 */
@Composable
fun SpotifyLikeButton(
    isLiked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    unlikedTint: Color = PulseTextSecondary,
) {
    Box(
        modifier = modifier
            .size((iconSize + 14.dp).coerceAtLeast(36.dp))
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isLiked) {
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .clip(CircleShape)
                    .background(PulseGreen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Saved to Liked Songs",
                    tint = Color.Black,
                    modifier = Modifier.size(iconSize * 0.68f),
                )
            }
        } else {
            Icon(
                imageVector = Icons.Outlined.AddCircleOutline,
                contentDescription = "Save to Liked Songs",
                tint = unlikedTint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * Spotify's iconic 3-bar slanted Your Library icon drawn crisply on Canvas.
 */
@Composable
fun SpotifyLibraryIcon(
    selected: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(22.dp)) {
        val stroke = if (selected) size.width * 0.13f else size.width * 0.095f
        val topY = size.height * 0.14f
        val bottomY = size.height * 0.86f
        val x1 = size.width * 0.18f
        val x2 = size.width * 0.44f
        val x3Top = size.width * 0.66f
        val x3Bottom = size.width * 0.84f

        drawLine(
            color = tint,
            start = Offset(x1, topY),
            end = Offset(x1, bottomY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(x2, topY),
            end = Offset(x2, bottomY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(x3Top, topY + size.height * 0.02f),
            end = Offset(x3Bottom, bottomY),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

/**
 * Ultra-slim Spotify seek bar: 3dp track, crisp white circular thumb, smooth tap & drag scrubbing.
 */
@Composable
fun SpotifySeekBar(
    progress: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = PulseTextPrimary,
    inactiveColor: Color = Color.White.copy(alpha = 0.24f),
) {
    var isDragging by remember { mutableStateOf(false) }
    val clamped = progress.coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(fraction)
                    onValueChangeFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange(fraction)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange(fraction)
                    },
                    onDragEnd = {
                        isDragging = false
                        onValueChangeFinished()
                    },
                    onDragCancel = {
                        isDragging = false
                        onValueChangeFinished()
                    },
                )
            },
    ) {
        val trackHeight = 3.2.dp.toPx()
        val thumbRadius = if (isDragging) 7.5.dp.toPx() else 5.5.dp.toPx()
        val centerY = size.height / 2f
        val usableWidth = (size.width - thumbRadius * 2f).coerceAtLeast(1f)
        val thumbX = thumbRadius + usableWidth * clamped

        // Inactive track
        drawRoundRect(
            color = inactiveColor,
            topLeft = Offset(thumbRadius, centerY - trackHeight / 2f),
            size = Size(usableWidth, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
        )

        // Active track
        drawRoundRect(
            color = activeColor,
            topLeft = Offset(thumbRadius, centerY - trackHeight / 2f),
            size = Size((thumbX - thumbRadius).coerceAtLeast(0f), trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
        )

        // Crisp white thumb
        drawCircle(
            color = activeColor,
            radius = thumbRadius,
            center = Offset(thumbX, centerY),
        )
    }
}

@Composable
fun rememberNoRippleInteractionSource(): MutableInteractionSource = remember { MutableInteractionSource() }
