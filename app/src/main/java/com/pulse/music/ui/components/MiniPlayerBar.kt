package com.pulse.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.ui.theme.PulseGreen
import com.pulse.music.ui.theme.PulseMiniPlayerSurface
import com.pulse.music.ui.theme.PulseTextPrimary
import com.pulse.music.ui.theme.PulseTextSecondary
import com.pulse.music.ui.theme.rememberArtworkAccentColor
import com.pulse.music.ui.theme.toMiniPlayerTint

@Composable
internal fun MiniPlayerBar(
    playbackState: PlaybackState,
    isLiked: Boolean,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    motion: PlayerMotion,
    onToggleLike: () -> Unit,
    modifier: Modifier = Modifier,
    fallbackArtworkUrl: String? = null,
) {
    val track = playbackState.currentTrack ?: return
    val progress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val rawAccent by rememberArtworkAccentColor(
        artworkUrl = track.artworkUrl ?: fallbackArtworkUrl,
        defaultColor = PulseMiniPlayerSurface,
    )
    val containerColor by animateColorAsState(
        targetValue = rawAccent.toMiniPlayerTint(),
        animationSpec = tween(durationMillis = 350),
        label = "miniPlayerBg",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .height(56.dp)
            .playerSwipes(motion, mini = true)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(start = 8.dp, end = 6.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackStrip(
                    playbackState, motion,
                    Modifier.weight(1f).onSizeChanged { motion.trackWidth = it.width.coerceAtLeast(1).toFloat() },
                ) { item, current ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        val sourceLabel = when (item.source) {
                            TrackSource.LOCAL -> "On This Device"
                            TrackSource.ONLINE -> "Beta Stream"
                            TrackSource.UNAVAILABLE -> "Unavailable"
                        }

                        ArtworkImage(
                            url = item.artworkUrl,
                            fallbackUrl = if (current) fallbackArtworkUrl else null,
                            contentDescription = item.title,
                            modifier = Modifier.size(40.dp),
                            shape = RoundedCornerShape(4.dp),
                            iconSize = 18.dp,
                        )

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = PulseTextPrimary, fontWeight = FontWeight.Bold)) {
                                        append(item.title)
                                    }
                                    withStyle(SpanStyle(color = PulseTextSecondary, fontWeight = FontWeight.Normal)) {
                                        append(" • ")
                                        append(item.artistName)
                                    }
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Headphones,
                                    contentDescription = null,
                                    tint = PulseGreen,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = sourceLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                    color = PulseGreen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                SpotifyLikeButton(
                    isLiked = isLiked,
                    onClick = onToggleLike,
                    iconSize = 22.dp,
                    unlikedTint = Color.White,
                )

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(38.dp),
                ) {
                    if (playbackState.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }

            // Edge-to-edge ultra-thin white progress line along bottom edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 8.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(2.dp)
                        .background(Color.White),
                )
            }
        }
    }
}
