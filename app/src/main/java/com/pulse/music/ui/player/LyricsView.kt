package com.pulse.music.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.music.data.remote.LrcParser
import com.pulse.music.domain.model.LyricsLine
import com.pulse.music.domain.model.LyricsUiState
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.ui.components.SpotifySeekBar
import com.pulse.music.ui.components.formatDuration
import com.pulse.music.ui.theme.PulseTextPrimary

/**
 * Spotify-style rounded "Lyrics preview" card embedded below the controls on NowPlayingScreen.
 */
@Composable
fun SpotifyLyricsPreviewCard(
    lyricsState: LyricsUiState,
    positionMs: Long,
    cardColor: Color,
    onExpand: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = cardColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onExpand),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Lyrics preview",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = PulseTextPrimary,
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.25f))
                        .clickable(onClick = onExpand),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Expand lyrics",
                        tint = PulseTextPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (lyricsState) {
                LyricsUiState.Idle,
                LyricsUiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 12.dp),
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text(
                            text = "Loading lyrics from LRCLIB…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                }

                LyricsUiState.Instrumental -> {
                    Text(
                        text = "♪  Instrumental track",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp),
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }

                LyricsUiState.NotFound -> {
                    Text(
                        text = "Couldn't find lyrics for this track yet.",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }

                is LyricsUiState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = lyricsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                        Surface(
                            onClick = onRetry,
                            shape = CircleShape,
                            color = Color.White,
                        ) {
                            Text(
                                text = "Try again",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.Black,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                is LyricsUiState.Loaded -> {
                    val lyrics = lyricsState.lyrics
                    if (lyrics.hasSynced) {
                        val activeIdx = remember(lyrics.syncedLines, positionMs) {
                            LrcParser.activeLineIndex(lyrics.syncedLines, positionMs).coerceAtLeast(0)
                        }
                        val windowStart = (activeIdx - 1).coerceAtLeast(0)
                        val previewSlice = lyrics.syncedLines.drop(windowStart).take(5)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            previewSlice.forEachIndexed { offset, line ->
                                val actualIdx = windowStart + offset
                                val alpha = when {
                                    actualIdx == activeIdx -> 1f
                                    actualIdx < activeIdx -> 0.55f
                                    offset == previewSlice.lastIndex -> 0.45f
                                    else -> 0.78f
                                }
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 20.sp,
                                        lineHeight = 27.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color.White.copy(alpha = alpha),
                                )
                            }
                        }
                    } else if (lyrics.hasPlain) {
                        val plainLines = remember(lyrics.plainLyrics) {
                            lyrics.plainLyrics.orEmpty()
                                .lineSequence()
                                .map { it.trim() }
                                .filter { it.isNotEmpty() }
                                .take(5)
                                .toList()
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            plainLines.forEachIndexed { idx, line ->
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 20.sp,
                                        lineHeight = 27.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color.White.copy(alpha = if (idx == plainLines.lastIndex) 0.5f else 0.9f),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Exact Spotify crisp white pill button ("Show lyrics")
                    Surface(
                        onClick = onExpand,
                        shape = CircleShape,
                        color = Color.White,
                    ) {
                        Text(
                            text = "Show lyrics",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.Black,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen Spotify Lyrics view with live synced scrolling, tap-to-seek, and compact transport bar.
 */
@Composable
fun FullScreenLyricsOverlay(
    playbackState: PlaybackState,
    lyricsState: LyricsUiState,
    backgroundColor: Color,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = playbackState.currentTrack ?: return
    val durationMs = playbackState.durationMs.coerceAtLeast(1L)
    var isSliding by remember(track.id) { mutableStateOf(false) }
    var sliderFraction by remember(track.id) { mutableFloatStateOf(0f) }

    val displayedPositionMs = if (isSliding) {
        (sliderFraction * durationMs).toLong()
    } else {
        playbackState.positionMs.coerceIn(0L, durationMs)
    }
    val progress = if (isSliding) {
        sliderFraction
    } else {
        (displayedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Close lyrics",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artistName,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.size(48.dp))
        }

        // Main Lyrics Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            when (lyricsState) {
                LyricsUiState.Idle,
                LyricsUiState.Loading -> {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
                }

                LyricsUiState.Instrumental -> {
                    LyricsMessageState(
                        icon = Icons.Rounded.MusicNote,
                        title = "Instrumental track",
                        subtitle = "Enjoy the music — no vocals listed for this song.",
                    )
                }

                LyricsUiState.NotFound -> {
                    LyricsMessageState(
                        icon = Icons.Rounded.MusicOff,
                        title = "No lyrics found",
                        subtitle = "LRCLIB doesn't have lyrics for this track yet.",
                    )
                }

                is LyricsUiState.Error -> {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "Couldn't load lyrics",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Text(
                            text = lyricsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onRetry,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text("Retry", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                is LyricsUiState.Loaded -> {
                    val lyrics = lyricsState.lyrics
                    if (lyrics.hasSynced) {
                        SyncedLyricsList(
                            lines = lyrics.syncedLines,
                            positionMs = displayedPositionMs,
                            onSeekTo = onSeekTo,
                        )
                    } else if (lyrics.hasPlain) {
                        PlainLyricsView(plainLyrics = lyrics.plainLyrics.orEmpty())
                    } else {
                        LyricsMessageState(
                            icon = Icons.Rounded.MusicOff,
                            title = "No lyrics found",
                            subtitle = "LRCLIB doesn't have lyrics for this track yet.",
                        )
                    }
                }
            }
        }

        // Compact Spotify Bottom Seekbar + White Circular Play/Pause
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SpotifySeekBar(
                progress = progress,
                onValueChange = { fraction ->
                    isSliding = true
                    sliderFraction = fraction
                },
                onValueChangeFinished = {
                    isSliding = false
                    onSeekTo((sliderFraction * durationMs).toLong())
                },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDuration(displayedPositionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.75f),
                )
                Text(
                    text = formatDuration(playbackState.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.75f),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                onClick = onTogglePlayPause,
                shape = CircleShape,
                color = Color.White,
                modifier = Modifier.size(58.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                        tint = Color.Black,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncedLyricsList(
    lines: List<LyricsLine>,
    positionMs: Long,
    onSeekTo: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    val activeIndex = remember(lines, positionMs) {
        LrcParser.activeLineIndex(lines, positionMs)
    }

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            val target = (activeIndex - 2).coerceAtLeast(0)
            listState.animateScrollToItem(index = target)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        itemsIndexed(
            items = lines,
            key = { index, line -> "${line.timeMs}_$index" },
        ) { index, line ->
            val isActive = index == activeIndex
            val isPast = activeIndex >= 0 && index < activeIndex
            val targetColor = when {
                isActive -> Color.White
                isPast -> Color.White.copy(alpha = 0.42f)
                else -> Color.Black.copy(alpha = 0.55f)
            }
            val animatedColor by animateColorAsState(
                targetValue = targetColor,
                animationSpec = tween(durationMillis = 200),
                label = "lyricLineColor",
            )

            Text(
                text = line.text,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 23.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                ),
                color = animatedColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSeekTo(line.timeMs) }
                    .padding(vertical = 4.dp, horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun PlainLyricsView(plainLyrics: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Text(
            text = plainLyrics,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 21.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = Color.White.copy(alpha = 0.92f),
        )
    }
}

@Composable
private fun LyricsMessageState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(38.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
        )
    }
}
