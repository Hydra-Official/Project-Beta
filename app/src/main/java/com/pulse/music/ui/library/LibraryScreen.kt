package com.pulse.music.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.UserPlaylist
import com.pulse.music.ui.components.BetaProfileBadge
import com.pulse.music.ui.components.CreatePlaylistDialog
import com.pulse.music.ui.components.GradientIconTile
import com.pulse.music.ui.components.LocalBottomChromePadding
import com.pulse.music.ui.components.PlaylistMosaicArtwork
import com.pulse.music.ui.components.TrackRow
import com.pulse.music.ui.home.SpotifyPillChip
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

private data class LibraryGridEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val isPinned: Boolean,
    val onClick: () -> Unit,
    val artwork: @Composable (Modifier) -> Unit,
)

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    playbackState: PlaybackState,
    likedTrackIds: Set<String>,
    onSelectFilter: (LibraryFilter) -> Unit,
    onCreatePlaylist: (name: String, description: String) -> Unit,
    playlistImport: PlaylistImportState,
    onImportPlaylist: (String) -> Unit,
    onClosePlaylistImport: () -> Unit,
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
    onOpenSearch: (() -> Unit)? = null,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var showPlaylistActions by remember { mutableStateOf(false) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    var sortAlphabetical by remember { mutableStateOf(false) }
    var isGridView by remember { mutableStateOf(false) }

    val bottomPadding = LocalBottomChromePadding.current + 16.dp
    val sortedPlaylists = remember(uiState.playlists, sortAlphabetical) {
        if (sortAlphabetical) {
            uiState.playlists.sortedBy { it.name.lowercase() }
        } else {
            uiState.playlists
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PulseBackground)
            .statusBarsPadding(),
    ) {
        // Exact Spotify Library Top Header: Avatar + "Your Library" + Search & '+' icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BetaProfileBadge(size = 34.dp)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = "Your Library",
                style = MaterialTheme.typography.headlineLarge,
                color = PulseTextPrimary,
                modifier = Modifier.weight(1f),
            )
            if (onOpenSearch != null) {
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search library",
                        tint = PulseTextPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Box {
                IconButton(onClick = { showPlaylistActions = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Playlist actions",
                        tint = PulseTextPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }
                DropdownMenu(
                    expanded = showPlaylistActions,
                    onDismissRequest = { showPlaylistActions = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("Create playlist") },
                        onClick = {
                            showPlaylistActions = false
                            showCreateDialog = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Import from Spotify") },
                        onClick = {
                            showPlaylistActions = false
                            showImportDialog = true
                        },
                    )
                }
            }
        }

        // Spotify Pill Filter Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LibraryFilter.entries) { filter ->
                SpotifyPillChip(
                    label = filter.label,
                    selected = uiState.selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = Color.Black.copy(alpha = 0.65f), thickness = 1.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = bottomPadding),
        ) {
            // Sort & View Toggle bar ("↕ Recents" + Grid/List icon) matching spotify_library_tab.png
            if (uiState.selectedFilter != LibraryFilter.LOCAL) {
                item(key = "sort_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable { sortAlphabetical = !sortAlphabetical }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = "Sort",
                                tint = PulseTextPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (sortAlphabetical) "Alphabetical" else "Recents",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = PulseTextPrimary,
                            )
                        }
                        IconButton(
                            onClick = { isGridView = !isGridView },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = if (isGridView) {
                                    Icons.AutoMirrored.Rounded.FormatListBulleted
                                } else {
                                    Icons.Rounded.GridView
                                },
                                contentDescription = if (isGridView) "List view" else "Grid view",
                                tint = PulseTextPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            if (uiState.selectedFilter == LibraryFilter.LOCAL) {
                if (!uiState.hasAudioPermission) {
                    item {
                        Surface(
                            color = PulseSurfaceElevated,
                            shape = RoundedCornerShape(8.dp),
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
                                    text = "Grant audio permission so Beta can scan MP3, FLAC, M4A, and WAV files stored on your phone.",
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
                                    Text("Allow audio access", fontWeight = FontWeight.Bold)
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
            } else if (isGridView) {
                // 3-Column Spotify Library Grid Mode
                val entries = buildList {
                    add(
                        LibraryGridEntry(
                            key = "grid_liked",
                            title = "Liked Songs",
                            subtitle = "Playlist • ${uiState.likedCount}",
                            isPinned = true,
                            onClick = onOpenLikedSongs,
                            artwork = { mod ->
                                GradientIconTile(
                                    icon = Icons.Rounded.Favorite,
                                    startColor = LikedGradientStart,
                                    endColor = LikedGradientEnd,
                                    contentDescription = null,
                                    modifier = mod,
                                    shape = RoundedCornerShape(4.dp),
                                    iconSize = 36.dp,
                                )
                            },
                        ),
                    )
                    if (uiState.selectedFilter == LibraryFilter.ALL) {
                        add(
                            LibraryGridEntry(
                                key = "grid_local",
                                title = "On This Device",
                                subtitle = "Local • ${uiState.localTracks.size}",
                                isPinned = true,
                                onClick = onOpenLocalMusic,
                                artwork = { mod ->
                                    GradientIconTile(
                                        icon = Icons.Rounded.Headphones,
                                        startColor = LocalGradientStart,
                                        endColor = LocalGradientEnd,
                                        contentDescription = null,
                                        modifier = mod,
                                        shape = RoundedCornerShape(4.dp),
                                        iconSize = 36.dp,
                                    )
                                },
                            ),
                        )
                        add(
                            LibraryGridEntry(
                                key = "grid_recent",
                                title = "Recently Played",
                                subtitle = "History • ${uiState.recentCount}",
                                isPinned = true,
                                onClick = onOpenRecentlyPlayed,
                                artwork = { mod ->
                                    GradientIconTile(
                                        icon = Icons.Rounded.History,
                                        startColor = HistoryGradientStart,
                                        endColor = HistoryGradientEnd,
                                        contentDescription = null,
                                        modifier = mod,
                                        shape = RoundedCornerShape(4.dp),
                                        iconSize = 36.dp,
                                    )
                                },
                            ),
                        )
                    }
                    sortedPlaylists.forEach { pl ->
                        add(
                            LibraryGridEntry(
                                key = "grid_pl_${pl.id}",
                                title = pl.name,
                                subtitle = "Playlist • ${pl.trackCount}",
                                isPinned = false,
                                onClick = { onOpenPlaylist(pl.id) },
                                artwork = { mod ->
                                    PlaylistMosaicArtwork(
                                        urls = pl.coverArtworkUrls,
                                        contentDescription = pl.name,
                                        modifier = mod,
                                        shape = RoundedCornerShape(4.dp),
                                    )
                                },
                            ),
                        )
                    }
                }

                val rows = entries.chunked(3)
                items(rows.size, key = { "grid_row_$it" }) { rowIndex ->
                    val rowItems = rows[rowIndex]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { entry ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(onClick = entry.onClick),
                            ) {
                                entry.artwork(
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                                    color = PulseTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PulseTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                // Exact Spotify List Mode (64dp artwork, 4dp corners, green PushPin icon on pinned items)
                item(key = "pinned_liked") {
                    PinnedLibraryRow(
                        title = "Liked Songs",
                        subtitle = "Playlist • ${uiState.likedCount} ${if (uiState.likedCount == 1) "song" else "songs"}",
                        isPinned = true,
                        onClick = onOpenLikedSongs,
                        leading = {
                            GradientIconTile(
                                icon = Icons.Rounded.Favorite,
                                startColor = LikedGradientStart,
                                endColor = LikedGradientEnd,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                shape = RoundedCornerShape(4.dp),
                                iconSize = 28.dp,
                            )
                        },
                    )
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
                            isPinned = true,
                            onClick = onOpenLocalMusic,
                            leading = {
                                GradientIconTile(
                                    icon = Icons.Rounded.Headphones,
                                    startColor = LocalGradientStart,
                                    endColor = LocalGradientEnd,
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    shape = RoundedCornerShape(4.dp),
                                    iconSize = 28.dp,
                                )
                            },
                        )
                    }

                    item(key = "pinned_recent") {
                        PinnedLibraryRow(
                            title = "Recently Played",
                            subtitle = "History • ${uiState.recentCount} ${if (uiState.recentCount == 1) "track" else "tracks"}",
                            isPinned = false,
                            onClick = onOpenRecentlyPlayed,
                            leading = {
                                GradientIconTile(
                                    icon = Icons.Rounded.History,
                                    startColor = HistoryGradientStart,
                                    endColor = HistoryGradientEnd,
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    shape = RoundedCornerShape(4.dp),
                                    iconSize = 28.dp,
                                )
                            },
                        )
                    }
                }

                if (sortedPlaylists.isNotEmpty()) {
                    items(sortedPlaylists, key = { "user_pl_${it.id}" }) { playlist ->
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
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color.Black,
                                ),
                            ) {
                                Text("Create playlist", fontWeight = FontWeight.Bold)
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

    if (showImportDialog) {
        ImportPlaylistDialog(
            state = playlistImport,
            onImport = onImportPlaylist,
            onDismiss = {
                onClosePlaylistImport()
                showImportDialog = false
            },
            onOpenPlaylist = onOpenPlaylist,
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
    isPinned: Boolean,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = PulseTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = PulseGreen,
                        modifier = Modifier
                            .size(13.dp)
                            .rotate(45f),
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = PulseTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaylistMosaicArtwork(
            urls = playlist.coverArtworkUrls,
            contentDescription = playlist.name,
            modifier = Modifier.size(64.dp),
            shape = RoundedCornerShape(4.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = PulseTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Playlist • ${playlist.trackCount} ${if (playlist.trackCount == 1) "song" else "songs"}",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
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
                    modifier = Modifier.size(20.dp),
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
            playlistImport = PlaylistImportState.Ready,
            onImportPlaylist = {},
            onClosePlaylistImport = {},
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
