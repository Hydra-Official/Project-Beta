package com.pulse.music.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.music.domain.model.LyricsUiState
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.RepeatMode
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.ui.components.ArtworkImage
import com.pulse.music.ui.components.Swipe
import com.pulse.music.ui.components.PlayerMotion
import com.pulse.music.ui.components.TrackStrip
import com.pulse.music.ui.components.rememberPlayerMotion
import com.pulse.music.ui.components.playerSwipes
import com.pulse.music.ui.components.SpotifyLikeButton
import com.pulse.music.ui.components.SpotifySeekBar
import com.pulse.music.ui.components.formatDuration
import com.pulse.music.ui.theme.PulseBackground
import com.pulse.music.ui.theme.PulseError
import com.pulse.music.ui.theme.PulseGreen
import com.pulse.music.ui.theme.PulseSurfaceElevated
import com.pulse.music.ui.theme.PulseTextPrimary
import com.pulse.music.ui.theme.PulseTextSecondary
import com.pulse.music.ui.theme.PulseTheme
import com.pulse.music.ui.theme.rememberArtworkAccentColor
import com.pulse.music.ui.theme.toLyricsCardTint

@Composable
internal fun NowPlayingScreen(
    playbackState: PlaybackState,
    output: AudioOutput,
    lyricsState: LyricsUiState,
    isLiked: Boolean,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    motion: PlayerMotion = rememberPlayerMotion(playbackState, onSkipNext, onSkipPrevious),
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenQueue: () -> Unit,
    onJam: () -> Unit = {},
    jamActive: Boolean = false,
    onAddToPlaylist: () -> Unit,
    onMoreClick: () -> Unit,
    onRetryLyrics: () -> Unit,
    modifier: Modifier = Modifier,
    enrichedArtworkUrl: String? = null,
    onArtistClick: ((artistId: String, artistName: String) -> Unit)? = null,
) {
    val track = playbackState.currentTrack ?: return
    val durationMs = playbackState.durationMs.coerceAtLeast(1L)

    val scroll = rememberScrollState()
    var showFullLyrics by remember { mutableStateOf(false) }
    var isSliding by remember(track.id) { mutableStateOf(false) }
    var sliderFraction by remember(track.id) { mutableFloatStateOf(0f) }

    BackHandler(enabled = showFullLyrics) {
        showFullLyrics = false
    }

    val highResArtworkUrl = remember(track.artworkUrl) {
        playerArtworkOverride(track.artworkUrl) ?: track.artworkUrl
    }
    val rawAccent by rememberArtworkAccentColor(
        artworkUrl = highResArtworkUrl ?: enrichedArtworkUrl,
        defaultColor = Color(0xFF333333),
    )
    val backdropTop by animateColorAsState(
        targetValue = rawAccent,
        animationSpec = tween(durationMillis = 450),
        label = "nowPlayingBackdrop",
    )
    val lyricsCardColor = animateColorAsState(
        targetValue = rawAccent.toLyricsCardTint(),
        animationSpec = tween(durationMillis = 450),
        label = "lyricsCardTint",
    )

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

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val gradient = Brush.verticalGradient(
                    0f to backdropTop, .55f to Color(0xFF171717), 1f to PulseBackground,
                )
                onDrawBehind { drawRect(gradient) }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .playerSwipes(motion, mini = false) { direction ->
                    !showFullLyrics && !isSliding && when (direction) {
                        Swipe.LEFT, Swipe.RIGHT -> true
                        Swipe.DOWN -> scroll.value == 0
                        Swipe.UP -> motion.sheet.value < 1f
                    }
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        ) {
            // Exact Spotify Top Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse player",
                        tint = PulseTextPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (track.isJam) "Listening together" else if (track.source == TrackSource.LOCAL) "Playing from Device" else "Playing from Beta",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                        color = Color.White.copy(alpha = 0.82f),
                    )
                    Text(
                        text = track.albumTitle ?: track.genre ?: "Now Playing",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = PulseTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(onClick = if (track.isJam) onJam else onMoreClick) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Track options",
                        tint = PulseTextPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            TrackStrip(playbackState, motion) { item, current ->
                Column(Modifier.fillMaxWidth()) {
                    ArtworkImage(
                        url = remember(item.artworkUrl) { playerArtworkOverride(item.artworkUrl) ?: item.artworkUrl },
                        fallbackUrl = if (current) enrichedArtworkUrl ?: item.artworkUrl else item.artworkUrl,
                        contentDescription = item.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .aspectRatio(1f),
                        shape = RoundedCornerShape(8.dp),
                        iconSize = 84.dp,
                    )
                    Spacer(modifier = Modifier.height(32.dp))

                    // Title + Artist + Spotify Green Checkmark
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = PulseTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.clickable(enabled = current && item.artistId != null && onArtistClick != null) {
                                    if (item.artistId != null && onArtistClick != null) {
                                        onArtistClick(item.artistId, item.artistName)
                                    }
                                },
                            ) {
                                if (item.source == TrackSource.LOCAL) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(Color(0xFFA7A7A7))
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                    ) {
                                        Text(
                                            text = "L",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                            ),
                                            color = Color(0xFF121212),
                                        )
                                    }
                                }
                                Text(
                                    text = item.artistName,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Normal,
                                    ),
                                    color = PulseTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (!track.isJam) SpotifyLikeButton(
                            isLiked = current && isLiked,
                            onClick = { if (current) onToggleLike() },
                            iconSize = 28.dp,
                            unlikedTint = Color.White,
                        )
                    }
                }
            }

            if (playbackState.errorMessage != null) {
                Text(
                    text = playbackState.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PulseError,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Ultra-slim Spotify Seek Bar + Timestamps
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDuration(displayedPositionMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                        color = PulseTextSecondary,
                    )
                    Text(
                        text = formatDuration(playbackState.durationMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                        color = PulseTextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary Transport Controls (Shuffle + dot, Prev, 64dp White Play/Pause, Next, Repeat + dot)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onToggleShuffle, enabled = !track.isJam) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (track.isJam) PulseTextPrimary.copy(alpha = .25f) else if (playbackState.shuffleEnabled) PulseGreen else PulseTextPrimary,
                            modifier = Modifier.size(25.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (playbackState.shuffleEnabled) PulseGreen else Color.Transparent),
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    enabled = !track.isJam,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = if (track.isJam) PulseTextPrimary.copy(alpha = .25f) else PulseTextPrimary,
                        modifier = Modifier.size(38.dp),
                    )
                }

                Surface(
                    onClick = onTogglePlayPause,
                    shape = CircleShape,
                    color = Color.White,
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (playbackState.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 3.dp,
                                color = Color.Black,
                            )
                        } else {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    enabled = !track.isJam,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = if (track.isJam) PulseTextPrimary.copy(alpha = .25f) else PulseTextPrimary,
                        modifier = Modifier.size(38.dp),
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val repeatActive = playbackState.repeatMode != RepeatMode.OFF
                    IconButton(onClick = onCycleRepeat, enabled = !track.isJam) {
                        Icon(
                            imageVector = if (playbackState.repeatMode == RepeatMode.ONE) {
                                Icons.Rounded.RepeatOne
                            } else {
                                Icons.Rounded.Repeat
                            },
                            contentDescription = "Repeat mode",
                            tint = if (track.isJam) PulseTextPrimary.copy(alpha = .25f) else if (repeatActive) PulseGreen else PulseTextPrimary,
                            modifier = Modifier.size(25.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (repeatActive) PulseGreen else Color.Transparent),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AudioOutputButton(
                    output = output,
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(onClick = onJam, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Rounded.Groups, "Jam", tint = if (jamActive) PulseGreen else PulseTextPrimary)
                    }
                    if (!track.isJam) IconButton(
                        onClick = onAddToPlaylist,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "Add to playlist",
                            tint = PulseTextPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    if (!track.isJam) IconButton(
                        onClick = onOpenQueue,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Open queue",
                            tint = PulseTextPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Spotify Peeking "Lyrics preview" Card below controls
            Box {
                SpotifyLyricsPreviewCard(
                    lyricsState = lyricsState,
                    positionMs = displayedPositionMs,
                    cardColor = lyricsCardColor.value,
                    onExpand = { showFullLyrics = true },
                    onRetry = onRetryLyrics,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // "About the artist" card matching spotify_now_playing_scrolled.png
            if (track.artistId != null && onArtistClick != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = PulseSurfaceElevated,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onArtistClick(track.artistId, track.artistName) },
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "About the artist",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.5.sp),
                            color = PulseTextPrimary,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.artistName,
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                                    color = PulseTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                track.genre?.takeIf { it.isNotBlank() }?.let { genre ->
                                    Text(
                                        text = genre,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PulseTextSecondary,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Surface(
                                shape = CircleShape,
                                color = Color.Transparent,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f)),
                            ) {
                                Text(
                                    text = "View profile",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = PulseTextPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-Screen Synced Lyrics Overlay
        AnimatedVisibility(
            visible = showFullLyrics,
            enter = fadeIn(tween(200)) + slideInVertically(initialOffsetY = { it / 6 }),
            exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { it / 6 }),
        ) {
            FullScreenLyricsOverlay(
                playbackState = playbackState,
                lyricsState = lyricsState,
                backgroundColor = lyricsCardColor.value,
                onClose = { showFullLyrics = false },
                onTogglePlayPause = onTogglePlayPause,
                onSeekTo = onSeekTo,
                onRetry = onRetryLyrics,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun NowPlayingScreenPreview() {
    PulseTheme {
        NowPlayingScreen(
            output = AudioOutput("Headphones", Icons.Rounded.Headphones),
            playbackState = PlaybackState(
                currentTrack = Track(
                    id = "audius:demo",
                    title = "Midnight Horizon",
                    artistName = "Synthwave Collective",
                    albumTitle = "Neon Nights",
                    durationMs = 232_000L,
                    streamUrl = "",
                    source = TrackSource.ONLINE,
                ),
                isPlaying = true,
                positionMs = 84_000L,
                durationMs = 232_000L,
                shuffleEnabled = true,
                repeatMode = RepeatMode.ALL,
            ),
            lyricsState = LyricsUiState.NotFound,
            isLiked = true,
            onCollapse = {},
            onTogglePlayPause = {},
            onSkipNext = {},
            onSkipPrevious = {},
            onSeekTo = {},
            onToggleShuffle = {},
            onCycleRepeat = {},
            onToggleLike = {},
            onOpenQueue = {},
            onAddToPlaylist = {},
            onMoreClick = {},
            onRetryLyrics = {},
        )
    }
}
