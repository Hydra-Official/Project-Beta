package com.pulse.music.ui.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.playback.PlaybackController
import com.pulse.music.playback.MultiAudio
import com.pulse.music.ui.components.MiniPlayerBar
import com.pulse.music.ui.components.PlayerMotion

/** Both presentations share one travel distance, measured from the mini player's top edge. */
@Composable
internal fun PlayerLayers(
    playback: State<PlaybackState>,
    motion: PlayerMotion,
    bottomChromeHeight: Dp,
    playerViewModel: PlayerViewModel,
    enrichedArtworkUrl: String?,
    likedTrackIds: Set<String>,
    onOpenQueue: () -> Unit,
    onJam: () -> Unit,
    jamActive: Boolean,
    onAddToPlaylist: (Track) -> Unit,
    onMoreClick: (Track) -> Unit,
    onArtistClick: (String, String) -> Unit,
) {
    val state = playback.value
    val track = state.currentTrack ?: return
    val singleOutput = rememberAudioOutput()
    val multi by MultiAudio.settings.collectAsStateWithLifecycle()
    val output = if (multi.enabled) AudioOutput("Multi Audio", Icons.Rounded.SpeakerGroup) else singleOutput
    val lyrics by playerViewModel.lyricsState.collectAsStateWithLifecycle()
    val toggleLike = { playerViewModel.toggleLike(track) }
    val liked = track.id in likedTrackIds
    Box(Modifier.fillMaxSize()) {
        // Keep the layout warm. Dragging moves existing layers without measuring the player again.
        NowPlayingScreen(
            modifier = Modifier.graphicsLayer {
                val progress = motion.sheet.value
                val distance = (size.height - bottomChromeHeight.toPx()).coerceAtLeast(1f)
                // Reuse the player surface during a drag instead of redrawing all controls.
                if (progress > 0f && progress < 1f) compositingStrategy = CompositingStrategy.Offscreen
                motion.sheetDistance = distance
                translationY = if (progress == 0f) size.height else distance * (1f - progress)
                alpha = (progress / .2f).coerceAtMost(1f)
            },
            motion = motion,
            playbackState = state,
            output = output,
            lyricsState = lyrics,
            isLiked = liked,
            onCollapse = motion::collapse,
            onTogglePlayPause = playerViewModel::togglePlayPause,
            onSkipNext = { motion.changeSong(-1) },
            onSkipPrevious = {
                if (state.positionMs > PlaybackController.RESTART_THRESHOLD_MS) playerViewModel.skipPrevious()
                else motion.changeSong(1)
            },
            onSeekTo = playerViewModel::seekTo,
            onToggleShuffle = playerViewModel::toggleShuffle,
            onCycleRepeat = playerViewModel::cycleRepeatMode,
            onToggleLike = toggleLike,
            onOpenQueue = onOpenQueue,
            onJam = onJam,
            jamActive = jamActive,
            onAddToPlaylist = { onAddToPlaylist(track) },
            onMoreClick = { onMoreClick(track) },
            onRetryLyrics = playerViewModel::retryLyrics,
            enrichedArtworkUrl = enrichedArtworkUrl,
            onArtistClick = onArtistClick,
        )
        MiniPlayerBar(
            modifier = Modifier.align(Alignment.BottomCenter)
                .padding(bottom = bottomChromeHeight - 56.dp)
                .graphicsLayer {
                    val progress = motion.sheet.value
                    translationY = if (progress >= .2f) -motion.sheetDistance - size.height
                        else -motion.sheetDistance * progress
                    alpha = (1f - progress / .2f).coerceAtLeast(0f)
                },
            motion = motion,
            playbackState = state,
            output = output,
            isLiked = liked,
            fallbackArtworkUrl = enrichedArtworkUrl,
            onClick = motion::expand,
            onTogglePlayPause = playerViewModel::togglePlayPause,
            onToggleLike = toggleLike,
        )
    }
}
