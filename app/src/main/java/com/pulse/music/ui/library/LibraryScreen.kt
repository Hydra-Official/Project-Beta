package com.pulse.music.ui.library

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.UserPlaylist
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
import com.pulse.music.ui.theme.PulseTheme

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    playbackState: PlaybackState,
    likedTrackIds: Set<String>,
    onSelectFilter: (LibraryFilter) -> Unit,
    onCreatePlaylist: (name: String, description: String) -> Unit,
    onRenamePlaylist: (playlistId: Long, name: String, description: String) -> Unit,
    onDeletePlaylist: (playlistId: Long) -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenLocalMusic: () -> Unit,
    onOpenRecentlyPlayed: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onRequestAudioPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PulseBackground)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Your Library",
                style = MaterialTheme.typography.headlineLarge,
                color = PulseTextPrimary,
            )
            IconButton(onClick = { showCreateDialog = true }) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Create playlist",
                    tint = PulseTextPrimary,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LibraryFilter.entries) { filter ->
                val selected = uiState.selectedFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter.label, style = MaterialTheme.typography.labelLarge) },
                    shape = RoundedCornerShape(100.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PulseGreen,
                        selectedLabelColor = Color.Black,
                        containerColor = PulseSurfaceElevated,
                        labelColor = PulseTextPrimary,
                    ),
                    border = null,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
        ) {
            if (uiState.selectedFilter != LibraryFilter.LOCAL) {
                item(key = "pinned_liked") {
                    PinnedLibraryRow(
                        title = "Liked Songs",
                        subtitle = "Playlist • ${uiState.likedCount} ${if (uiState.likedCount == 1) "song" else "songs"}",
                        onClick = onOpenLikedSongs,
                        leading = {
                            GradientIconTile(
                                icon = Icons.Rounded.Favorite,
                                startColor = LikedGradientStart,
                                endColor = LikedGradientEnd,
                                contentDescription = null,
                                modifier = Modifier.size(58.dp),
                                shape = RoundedCornerShape(8.dp),
                                iconSize = 26.dp,
                            )
                        },
                    )
                }
            }

            if (uiState.selectedFilter == LibraryFilter.ALL) {
                item(key = "pinned_local") {
                    val localSubtitle = if (uiState.hasAudioPermission) {
                        "Local files • ${uiState.localTracks.size} ${if (uiState.localTracks.size == 1) "track" else "tracks"}"
                    } else {
                        "Tap to allow access to device audio"
                    }
                    PinnedLibraryRow(
                        title = "On This Device",
                        subtitle = localSubtitle,
                        onClick = onOpenLocalMusic,
                        leading = {
                            GradientIconTile(
                                icon = Icons.Rounded.Headphones,
                                startColor = LocalGradientStart,
                                endColor = LocalGradientEnd,
                                contentDescription = null,
                                modifier = Modifier.size(58.dp),
                                shape = RoundedCornerShape(8.dp),
                                iconSize = 26.dp,
                            )
                        },
                    )
                }

                item(key = "pinned_recent") {
                    PinnedLibraryRow(
                        title = "Recently Played",
                        subtitle = "History • ${uiState.recentCount} ${if (uiState.recentCount == 1) "track" else "tracks"}",
                        onClick = onOpenRecentlyPlayed,
                        leading = {
                            GradientIconTile(
                                icon = Icons.Rounded.History,
                                startColor = HistoryGradientStart,
                                endColor = HistoryGradientEnd,
                                contentDescription = null,
                                modifier = Modifier.size(58.dp),
                                shape = RoundedCornerShape(8.dp),
                                iconSize = 26.dp,
                            )
                        },
                    )
                }
            }

            if (uiState.selectedFilter == LibraryFilter.LOCAL) {
                if (!uiState.hasAudioPermission) {
                    item {
                        Surface(
                            color = PulseSurfaceElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Play your local music library",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PulseTextPrimary,
                                )
                                Text(
                                    text = "Grant audio permission so Pulse can scan MP3, FLAC, M4A, and WAV files stored on your phone.",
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
                                    Text("Allow audio access")
                                }
                            }
                        }
                    }
                } else if (uiState.localTracks.isEmpty()) {
                    item {
                        Text(
                            text = "No local audio files found on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseTextSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                        )
                    }
                } else {
                    items(uiState.localTracks, key = { "lib_local_${it.id}" }) { track ->
                        TrackRow(
                            track = track,
                            isCurrentTrack = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying,
                            isLiked = track.id in likedTrackIds,
                            onClick = { onPlayTrack(track, uiState.localTracks) },
                            onToggleLike = { onToggleLike(track) },
                            onMoreClick = { onMoreTrack(track) },
                        )
                    }
                }
            } else {
                if (uiState.playlists.isNotEmpty()) {
                    items(uiState.playlists, key = { "user_pl_${it.id}" }) { playlist ->
                        UserPlaylistRow(
                            playlist = playlist,
                            onClick = { onOpenPlaylist(playlist.id) },
                            onRename = { editingPlaylist = playlist },
                            onDelete = { onDeletePlaylist(playlist.id) },
                        )
                    }
                } else if (uiState.selectedFilter == LibraryFilter.PLAYLISTS) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Create your first playlist",
                                style = MaterialTheme.typography.titleMedium,
                                color = PulseTextPrimary,
                            )
                            Text(
                                text = "Organize favorite streaming tracks and local songs together.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PulseTextSecondary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { showCreateDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PulseGreen,
                                    contentColor = Color.Black,
                                ),
                            ) {
                                Text("Create playlist")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, description ->
                onCreatePlaylist(name, description)
                showCreateDialog = false
            },
        )
    }

    editingPlaylist?.let { playlist ->
        CreatePlaylistDialog(
            initialName = playlist.name,
            initialDescription = playlist.description,
            title = "Edit playlist",
            confirmLabel = "Save",
            onDismiss = { editingPlaylist = null },
            onConfirm = { name, description ->
                onRenamePlaylist(playlist.id, name, description)
                editingPlaylist = null
            },
        )
    }
}

@Composable
private fun PinnedLibraryRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PulseTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = PulseTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun UserPlaylistRow(
    playlist: UserPlaylist,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaylistMosaicArtwork(
            urls = playlist.coverArtworkUrls,
            contentDescription = playlist.name,
            modifier = Modifier.size(58.dp),
            shape = RoundedCornerShape(8.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                color = PulseTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Playlist • ${playlist.trackCount} ${if (playlist.trackCount == 1) "song" else "songs"}",
                style = MaterialTheme.typography.bodyMedium,
                color = PulseTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Playlist options",
                    tint = PulseTextSecondary,
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = PulseSurface,
            ) {
                DropdownMenuItem(
                    text = { Text("Rename", color = PulseTextPrimary) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Edit, contentDescription = null, tint = PulseTextPrimary)
                    },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = PulseError) },
                    leadingIcon = {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = PulseError)
                    },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun LibraryScreenPreview() {
    PulseTheme {
        LibraryScreen(
            uiState = LibraryUiState(
                likedCount = 24,
                recentCount = 10,
                playlists = listOf(
                    UserPlaylist(id = 1L, name = "Late Night Coding", trackCount = 18),
                    UserPlaylist(id = 2L, name = "Gym Energy", trackCount = 12),
                ),
            ),
            playbackState = PlaybackState(),
            likedTrackIds = emptySet(),
            onSelectFilter = {},
            onCreatePlaylist = { _, _ -> },
            onRenamePlaylist = { _, _, _ -> },
            onDeletePlaylist = {},
            onOpenLikedSongs = {},
            onOpenLocalMusic = {},
            onOpenRecentlyPlayed = {},
            onOpenPlaylist = {},
            onPlayTrack = { _, _ -> },
            onToggleLike = {},
            onMoreTrack = {},
            onRequestAudioPermission = {},
        )
    }
}
