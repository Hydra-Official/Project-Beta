package com.pulse.music.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.ui.components.ArtworkImage
import com.pulse.music.ui.components.CreatePlaylistDialog
import com.pulse.music.ui.components.GradientIconTile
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
    onDeletePlaylist: (() -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.playlistDeleted) {
        if (uiState.playlistDeleted) onBack()
    }

    val topGradientColor = when (uiState.headerStyle) {
        CollectionHeaderStyle.LIKED -> Color(0xFF3B1A8C)
        CollectionHeaderStyle.LOCAL -> Color(0xFF134B57)
        CollectionHeaderStyle.HISTORY -> Color(0xFF632810)
        else -> Color(0xFF213C2B)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(topGradientColor, PulseBackground, PulseBackground),
                    startY = 0f,
                    endY = 920f,
                ),
            ),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Top navigation bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = PulseTextPrimary,
                    )
                }
                Row {
                    if (onRetry != null) {
                        IconButton(onClick = onRetry) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh",
                                tint = PulseTextPrimary,
                            )
                        }
                    }
                    if (uiState.isEditableUserPlaylist && onRenamePlaylist != null && onDeletePlaylist != null) {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Playlist actions",
                                    tint = PulseTextPrimary,
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = PulseSurface,
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit playlist", color = PulseTextPrimary) },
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
                    }
                }
            }
        }

        // Hero Artwork + Title + Play/Shuffle CTA
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (uiState.headerStyle) {
                    CollectionHeaderStyle.LIKED -> GradientIconTile(
                        icon = Icons.Rounded.Favorite,
                        startColor = LikedGradientStart,
                        endColor = LikedGradientEnd,
                        contentDescription = uiState.title,
                        modifier = Modifier
                            .size(196.dp)
                            .shadow(20.dp, RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp),
                        iconSize = 80.dp,
                    )

                    CollectionHeaderStyle.LOCAL -> GradientIconTile(
                        icon = Icons.Rounded.Headphones,
                        startColor = LocalGradientStart,
                        endColor = LocalGradientEnd,
                        contentDescription = uiState.title,
                        modifier = Modifier
                            .size(196.dp)
                            .shadow(20.dp, RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp),
                        iconSize = 80.dp,
                    )

                    CollectionHeaderStyle.HISTORY -> GradientIconTile(
                        icon = Icons.Rounded.History,
                        startColor = HistoryGradientStart,
                        endColor = HistoryGradientEnd,
                        contentDescription = uiState.title,
                        modifier = Modifier
                            .size(196.dp)
                            .shadow(20.dp, RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp),
                        iconSize = 80.dp,
                    )

                    CollectionHeaderStyle.MOSAIC -> PlaylistMosaicArtwork(
                        urls = uiState.mosaicUrls,
                        contentDescription = uiState.title,
                        modifier = Modifier
                            .size(196.dp)
                            .shadow(20.dp, RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp),
                    )

                    CollectionHeaderStyle.ARTWORK -> ArtworkImage(
                        url = uiState.artworkUrl,
                        contentDescription = uiState.title,
                        modifier = Modifier
                            .size(204.dp)
                            .shadow(20.dp, RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp),
                        iconSize = 72.dp,
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = uiState.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = PulseTextPrimary,
                    )
                    if (uiState.subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = uiState.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseTextSecondary,
                        )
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

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                    ) {
                        if (uiState.tracks.isNotEmpty()) {
                            IconButton(
                                onClick = { onPlayAll(uiState.tracks, true) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle play",
                                    tint = PulseTextSecondary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                onClick = { onPlayAll(uiState.tracks, false) },
                                shape = CircleShape,
                                color = PulseGreen,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play all",
                                        tint = Color.Black,
                                        modifier = Modifier.size(34.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (uiState.isLoading && uiState.tracks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = PulseGreen)
                }
            }
        } else if (uiState.needsAudioPermission && onRequestAudioPermission != null) {
            item {
                Surface(
                    color = PulseSurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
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
                            text = "Allow Pulse to read audio files on your device to list and play them offline.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseTextSecondary,
                        )
                        Button(
                            onClick = onRequestAudioPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PulseGreen,
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text("Grant audio permission")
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PulseGreen,
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
        } else if (uiState.tracks.isEmpty()) {
            item {
                Text(
                    text = "No songs here yet. Tap the heart or menu icon on any track to add songs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PulseTextSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                )
            }
        } else {
            itemsIndexed(
                items = uiState.tracks,
                key = { index, track -> "${track.id}_$index" },
            ) { index, track ->
                TrackRow(
                    track = track,
                    isCurrentTrack = playbackState.currentTrack?.id == track.id,
                    isPlaying = playbackState.isPlaying,
                    isLiked = track.id in likedTrackIds,
                    indexNumber = index + 1,
                    onClick = { onPlayTrack(track, uiState.tracks) },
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
