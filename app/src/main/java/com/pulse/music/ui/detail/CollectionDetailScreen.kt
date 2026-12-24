package com.pulse.music.ui.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.ui.components.ArtworkImage
import com.pulse.music.ui.components.BetaProfileBadge
import com.pulse.music.ui.components.CreatePlaylistDialog
import com.pulse.music.ui.components.GradientIconTile
import com.pulse.music.ui.components.LocalBottomChromePadding
import com.pulse.music.ui.components.PlaylistMosaicArtwork
import com.pulse.music.ui.components.TrackRow
import com.pulse.music.ui.theme.HistoryGradientEnd
import com.pulse.music.ui.theme.HistoryGradientStart
import com.pulse.music.ui.theme.LikedGradientEnd
import com.pulse.music.ui.theme.LikedGradientStart
import com.pulse.music.ui.theme.LocalGradientEnd
import com.pulse.music.ui.theme.LocalGradientStart
import com.pulse.music.ui.theme.PulseBackground
import com.pulse.music.ui.theme.PulseError
import com.pulse.music.ui.theme.PulseGreen
import com.pulse.music.ui.theme.PulseSurface
import com.pulse.music.ui.theme.PulseSurfaceElevated
import com.pulse.music.ui.theme.PulseTextPrimary
import com.pulse.music.ui.theme.PulseTextSecondary
import com.pulse.music.ui.theme.rememberArtworkAccentColor

@Composable
fun CollectionDetailScreen(
    uiState: CollectionUiState,
    playbackState: PlaybackState,
    likedTrackIds: Set<String>,
    onBack: () -> Unit,
    onPlayAll: (List<Track>, Boolean) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onRequestAudioPermission: (() -> Unit)? = null,
    onRenamePlaylist: ((String, String) -> Unit)? = null,
    onShowMissing: (() -> Unit)? = null,
    onDeletePlaylist: (() -> Unit)? = null,
    onOpenArtist: ((artistId: String, artistName: String) -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    val bottomPadding = LocalBottomChromePadding.current + 16.dp

    LaunchedEffect(uiState.playlistDeleted) {
        if (uiState.playlistDeleted) onBack()
    }

    val heroArtForColor = uiState.artworkUrl ?: uiState.mosaicUrls.firstOrNull()
    val extractedColor by rememberArtworkAccentColor(
        artworkUrl = heroArtForColor,
        defaultColor = Color(0xFF1F3E46),
    )
    val baseTopColor = when (uiState.headerStyle) {
        CollectionHeaderStyle.LIKED -> Color(0xFF3E228D)
        CollectionHeaderStyle.LOCAL -> Color(0xFF114B4F)
        CollectionHeaderStyle.HISTORY -> Color(0xFF631E2D)
        else -> extractedColor
    }
    val topGradientColor by animateColorAsState(
        targetValue = baseTopColor,
        animationSpec = tween(durationMillis = 400),
        label = "collectionBackdrop",
    )

    val songs = uiState.tracks
    val missingCount = uiState.missingTracks.size
    val totalDurationLabel = remember(uiState.tracks) {
        val totalMin = uiState.tracks.sumOf { it.durationMs } / 60_000L
        when {
            totalMin >= 60L -> "${totalMin / 60L}h ${totalMin % 60L}min"
            totalMin > 0L -> "${totalMin}min"
            else -> ""
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(topGradientColor, Color(0xFF161616), PulseBackground, PulseBackground),
                    startY = 0f,
                    endY = 1050f,
                ),
            ),
        contentPadding = PaddingValues(bottom = bottomPadding),
    ) {
        // Hero Artwork flanked by Spotify's translucent dark circular Back & More buttons
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 8.dp, bottom = 14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp),
                ) {
                    when (uiState.headerStyle) {
                        CollectionHeaderStyle.LIKED -> GradientIconTile(
                            icon = Icons.Rounded.Favorite,
                            startColor = LikedGradientStart,
                            endColor = LikedGradientEnd,
                            contentDescription = uiState.title,
                            modifier = Modifier
                                .size(226.dp)
                                .shadow(24.dp, RoundedCornerShape(4.dp)),
                            shape = RoundedCornerShape(4.dp),
                            iconSize = 86.dp,
                        )

                        CollectionHeaderStyle.LOCAL -> GradientIconTile(
                            icon = Icons.Rounded.Headphones,
                            startColor = LocalGradientStart,
                            endColor = LocalGradientEnd,
                            contentDescription = uiState.title,
                            modifier = Modifier
                                .size(226.dp)
                                .shadow(24.dp, RoundedCornerShape(4.dp)),
                            shape = RoundedCornerShape(4.dp),
                            iconSize = 86.dp,
                        )

                        CollectionHeaderStyle.HISTORY -> GradientIconTile(
                            icon = Icons.Rounded.History,
                            startColor = HistoryGradientStart,
                            endColor = HistoryGradientEnd,
                            contentDescription = uiState.title,
                            modifier = Modifier
                                .size(226.dp)
                                .shadow(24.dp, RoundedCornerShape(4.dp)),
                            shape = RoundedCornerShape(4.dp),
                            iconSize = 86.dp,
                        )

                        CollectionHeaderStyle.MOSAIC -> PlaylistMosaicArtwork(
                            urls = uiState.mosaicUrls,
                            contentDescription = uiState.title,
                            modifier = Modifier
                                .size(226.dp)
                                .shadow(24.dp, RoundedCornerShape(4.dp)),
                            shape = RoundedCornerShape(4.dp),
                        )

                        CollectionHeaderStyle.ARTWORK -> ArtworkImage(
                            url = uiState.artworkUrl,
                            contentDescription = uiState.title,
                            modifier = Modifier
                                .size(226.dp)
                                .shadow(24.dp, RoundedCornerShape(4.dp)),
                            shape = RoundedCornerShape(4.dp),
                            iconSize = 76.dp,
                        )
                    }
                }

                // Top-left circular translucent back button
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 4.dp)
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = PulseTextPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                // Top-right circular translucent actions button
                if (uiState.isEditableUserPlaylist && onRenamePlaylist != null && onDeletePlaylist != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 12.dp, top = 4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.35f))
                                .clickable { menuExpanded = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Playlist actions",
                                tint = PulseTextPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = PulseSurface,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit details", color = PulseTextPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, tint = PulseTextPrimary)
                                },
                                onClick = {
                                    menuExpanded = false
                                    showRenameDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete playlist", color = PulseError) },
                                leadingIcon = {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = PulseError)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDeletePlaylist()
                                },
                            )
                        }
                    }
                } else if (onRetry != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 12.dp, top = 4.dp)
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                            .clickable(onClick = onRetry),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = PulseTextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Title, Creator Badge, Stats, Shuffle + Green Play CTA, Action Pills
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = uiState.title,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 25.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = PulseTextPrimary,
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Creator / Owner line matching spotify_playlist.png
                val canOpenArtist = uiState.artistId != null && onOpenArtist != null
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.clickable(enabled = canOpenArtist) {
                        val id = uiState.artistId
                        if (id != null && onOpenArtist != null) {
                            onOpenArtist(id, uiState.artistName ?: uiState.title)
                        }
                    },
                ) {
                    BetaProfileBadge(
                        size = 22.dp,
                        letter = (uiState.artistName?.firstOrNull()?.uppercase() ?: "B"),
                    )
                    Text(
                        text = uiState.artistName ?: "Beta",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = PulseTextPrimary,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                val statsLine = buildString {
                    append(uiState.subtitle.ifBlank { "${uiState.tracks.size} songs" })
                    if (totalDurationLabel.isNotBlank()) {
                        append(" • ")
                        append(totalDurationLabel)
                    }
                }
                FlowRow(
                    verticalArrangement = Arrangement.Center,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = statsLine,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                        color = PulseTextSecondary,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                    if (missingCount > 0 && onShowMissing != null) {
                        Row(
                            modifier = Modifier.clip(CircleShape)
                                .clickable(onClick = onShowMissing)
                                .padding(horizontal = 6.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (missingCount == 1) "1 needs a match" else "$missingCount need a match",
                                color = PulseGreen,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Icon(Icons.Rounded.ChevronRight, null, tint = PulseGreen, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (!uiState.description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uiState.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PulseTextSecondary,
                        maxLines = 3,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Action Row: Shuffle + 52dp Vibrant Green Play Button (matching spotify_playlist.png)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (uiState.isEditableUserPlaylist && onRenamePlaylist != null && onDeletePlaylist != null) {
                            Surface(
                                onClick = { showRenameDialog = true },
                                shape = CircleShape,
                                color = Color(0xFF282828),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = PulseTextPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Name and details",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = PulseTextPrimary,
                                    )
                                }
                            }
                        }
                    }

                    if (songs.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                IconButton(
                                    onClick = { onPlayAll(songs, true) },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle play",
                                        tint = if (playbackState.shuffleEnabled) PulseGreen else PulseTextSecondary,
                                        modifier = Modifier.size(26.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (playbackState.shuffleEnabled) PulseGreen else Color.Transparent),
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                onClick = { onPlayAll(songs, false) },
                                shape = CircleShape,
                                color = PulseGreen,
                                modifier = Modifier.size(52.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play all",
                                        tint = Color.Black,
                                        modifier = Modifier.size(32.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (uiState.isLoading && uiState.tracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = PulseGreen, strokeWidth = 3.dp)
                }
            }
        } else if (uiState.needsAudioPermission && onRequestAudioPermission != null) {
            item {
                Surface(
                    color = PulseSurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Audio permission needed",
                            style = MaterialTheme.typography.titleMedium,
                            color = PulseTextPrimary,
                        )
                        Text(
                            text = "Allow Beta to read audio files on your device to list and play them offline.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseTextSecondary,
                        )
                        Button(
                            onClick = onRequestAudioPermission,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PulseGreen,
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text("Grant audio permission", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else if (uiState.errorMessage != null && uiState.tracks.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PulseTextSecondary,
                    )
                    if (onRetry != null) {
                        Button(
                            onClick = onRetry,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text("Try again", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else if (uiState.tracks.isEmpty()) {
            item {
                Text(
                    text = if (missingCount > 0) "No playable songs yet. Tap the match count to find them."
                    else "No songs here yet. Tap the save icon or menu on any track to add songs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PulseTextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                )
            }
        } else {
            itemsIndexed(
                items = songs,
                key = { index, track -> "${track.id}_$index" },
            ) { _, track ->
                TrackRow(
                    track = track,
                    isCurrentTrack = playbackState.currentTrack?.id == track.id,
                    isPlaying = playbackState.isPlaying,
                    isLiked = track.id in likedTrackIds,
                    onClick = { onPlayTrack(track, songs) },
                    onToggleLike = { onToggleLike(track) },
                    onMoreClick = { onMoreTrack(track) },
                )
            }
        }
    }

    if (showRenameDialog && onRenamePlaylist != null) {
        CreatePlaylistDialog(
            initialName = uiState.title,
            initialDescription = uiState.description.orEmpty(),
            title = "Edit playlist",
            confirmLabel = "Save",
            onDismiss = { showRenameDialog = false },
            onConfirm = { name, desc ->
                onRenamePlaylist(name, desc)
                showRenameDialog = false
            },
        )
    }
}
