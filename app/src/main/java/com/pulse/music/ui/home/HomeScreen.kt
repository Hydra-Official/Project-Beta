package com.pulse.music.ui.home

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.music.data.repository.HomeFeed
import com.pulse.music.domain.model.Album
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.ui.components.ArtworkImage
import com.pulse.music.ui.components.BetaProfileBadge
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
import com.pulse.music.ui.theme.PulseGreen
import com.pulse.music.ui.theme.PulseSurfaceElevated
import com.pulse.music.ui.theme.PulseTextPrimary
import com.pulse.music.ui.theme.PulseTextSecondary
import com.pulse.music.ui.theme.PulseTheme

private data class QuickTileItem(
    val key: String,
    val title: String,
    val onClick: () -> Unit,
    val leading: @Composable () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    playbackState: PlaybackState,
    likedTrackIds: Set<String>,
    onSelectGenre: (String) -> Unit,
    onRefresh: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenLocalMusic: () -> Unit,
    onOpenRecentlyPlayed: () -> Unit,
    onOpenUserPlaylist: (Long) -> Unit,
    onSettings: () -> Unit = {},
    onJam: () -> Unit = {},
    jamActive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomChromePadding.current + 16.dp

    // Build Spotify-style 2-column quick access items (up to 6 tiles)
    val quickTiles = buildList {
        add(
            QuickTileItem(
                key = "liked",
                title = "Liked Songs",
                onClick = onOpenLikedSongs,
                leading = {
                    GradientIconTile(
                        icon = Icons.Rounded.Favorite,
                        startColor = LikedGradientStart,
                        endColor = LikedGradientEnd,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp),
                        iconSize = 24.dp,
                    )
                },
            ),
        )
        add(
            QuickTileItem(
                key = "local",
                title = "On This Device",
                onClick = onOpenLocalMusic,
                leading = {
                    GradientIconTile(
                        icon = Icons.Rounded.Headphones,
                        startColor = LocalGradientStart,
                        endColor = LocalGradientEnd,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp),
                        iconSize = 24.dp,
                    )
                },
            ),
        )
        if (uiState.recentlyPlayed.isNotEmpty()) {
            add(
                QuickTileItem(
                    key = "recent",
                    title = "Recently Played",
                    onClick = onOpenRecentlyPlayed,
                    leading = {
                        GradientIconTile(
                            icon = Icons.Rounded.History,
                            startColor = HistoryGradientStart,
                            endColor = HistoryGradientEnd,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp),
                            iconSize = 24.dp,
                        )
                    },
                ),
            )
        }
        uiState.userPlaylists.take(3).forEach { playlist ->
            if (size < 6) {
                add(
                    QuickTileItem(
                        key = "pl_${playlist.id}",
                        title = playlist.name,
                        onClick = { onOpenUserPlaylist(playlist.id) },
                        leading = {
                            PlaylistMosaicArtwork(
                                urls = playlist.coverArtworkUrls,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp),
                            )
                        },
                    ),
                )
            }
        }
        // Fill remaining slots up to 4 tiles with top trending albums for balanced Spotify 2x2/2x3 grid
        if (size < 4) {
            uiState.feed.trendingAlbums.take(4 - size).forEach { album ->
                add(
                    QuickTileItem(
                        key = "qa_alb_${album.id}",
                        title = album.title,
                        onClick = { onOpenAlbum(album) },
                        leading = {
                            ArtworkImage(
                                url = album.artworkUrl,
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                                shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp),
                                iconSize = 22.dp,
                            )
                        },
                    ),
                )
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isLoading && uiState.feed.trendingTracks.isNotEmpty(),
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .background(PulseBackground),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            // Exact Spotify top row: Circular Avatar + Pill Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 12.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(modifier = Modifier.width(16.dp))
                    BetaProfileBadge(
                        size = 32.dp,
                        onClick = onRefresh,
                    )
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 10.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(HomeViewModel.GENRES) { genre ->
                            val selected = uiState.selectedGenre == genre
                            SpotifyPillChip(
                                label = genre,
                                selected = selected,
                                onClick = { onSelectGenre(genre) },
                            )
                        }
                    }
                    TextButton(onClick = onJam) {
                        val tint = if (jamActive) PulseGreen else PulseTextPrimary
                        Icon(Icons.Rounded.Groups, null, tint = tint, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Jam", color = tint, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = PulseTextPrimary)
                    }
                }
            }

            // Spotify 2-column quick access grid (56dp height, 4dp corners, 8dp spacing)
            item {
                val rows = quickTiles.chunked(2)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { tile ->
                                QuickAccessTile(
                                    title = tile.title,
                                    onClick = tile.onClick,
                                    leading = tile.leading,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Jump back in carousel
            if (uiState.recentlyPlayed.isNotEmpty()) {
                item {
                    SectionHeader(title = "Jump back in")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.recentlyPlayed, key = { "recent_${it.id}" }) { track ->
                            SquareMediaCard(
                                title = track.title,
                                subtitle = track.artistName,
                                artworkUrl = track.artworkUrl,
                                onClick = { onPlayTrack(track, uiState.recentlyPlayed) },
                            )
                        }
                    }
                }
            }

            // Loading / Error Banner
            if (uiState.isLoading && uiState.feed.trendingTracks.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = PulseGreen, strokeWidth = 3.dp)
                    }
                }
            } else if (uiState.errorMessage != null && uiState.feed.trendingTracks.isEmpty()) {
                item {
                    Surface(
                        color = PulseSurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Offline or unable to reach catalog",
                                style = MaterialTheme.typography.titleMedium,
                                color = PulseTextPrimary,
                            )
                            Text(
                                text = "Your Liked Songs, Playlists, and Local Device music are still ready to play.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PulseTextSecondary,
                            )
                            Button(
                                onClick = onRefresh,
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
            }

            // Trending Albums carousel
            if (uiState.feed.trendingAlbums.isNotEmpty()) {
                item {
                    SectionHeader(title = "Trending albums")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.feed.trendingAlbums, key = { "album_${it.id}" }) { album ->
                            SquareMediaCard(
                                title = album.title,
                                subtitle = album.artistName,
                                artworkUrl = album.artworkUrl,
                                onClick = { onOpenAlbum(album) },
                            )
                        }
                    }
                }
            }

            // Featured Playlists carousel
            if (uiState.feed.featuredPlaylists.isNotEmpty()) {
                item {
                    SectionHeader(title = "Featured playlists")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.feed.featuredPlaylists, key = { "playlist_${it.id}" }) { playlist ->
                            SquareMediaCard(
                                title = playlist.title,
                                subtitle = "By ${playlist.artistName}",
                                artworkUrl = playlist.artworkUrl,
                                onClick = { onOpenAlbum(playlist) },
                            )
                        }
                    }
                }
            }

            // Trending Tracks list
            if (uiState.feed.trendingTracks.isNotEmpty()) {
                item {
                    val heading = if (uiState.selectedGenre == "All") {
                        "Trending now"
                    } else {
                        "Trending in ${uiState.selectedGenre}"
                    }
                    SectionHeader(title = heading)
                }
                items(
                    items = uiState.feed.trendingTracks.take(15),
                    key = { "trending_${it.id}" },
                ) { track ->
                    TrackRow(
                        track = track,
                        isCurrentTrack = playbackState.currentTrack?.id == track.id,
                        isPlaying = playbackState.isPlaying,
                        isLiked = track.id in likedTrackIds,
                        onClick = { onPlayTrack(track, uiState.feed.trendingTracks) },
                        onToggleLike = { onToggleLike(track) },
                        onMoreClick = { onMoreTrack(track) },
                    )
                }
            }
        }
    }
}

@Composable
fun SpotifyPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) PulseGreen else Color(0xFF2A2A2A),
        modifier = modifier.height(32.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                ),
                color = if (selected) Color.Black else PulseTextPrimary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = PulseTextPrimary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 12.dp),
    )
}

@Composable
private fun QuickAccessTile(
    title: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(PulseSurfaceElevated)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
            color = PulseTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp),
        )
    }
}

@Composable
fun SquareMediaCard(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(152.dp)
            .clickable(onClick = onClick),
    ) {
        ArtworkImage(
            url = artworkUrl,
            contentDescription = title,
            modifier = Modifier.size(152.dp),
            shape = RoundedCornerShape(4.dp),
            iconSize = 44.dp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = PulseTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
            color = PulseTextSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun HomeScreenPreview() {
    val sampleTrack = Track(
        id = "audius:1",
        title = "Starlight Mix",
        artistName = "Luma",
        durationMs = 204_000L,
        streamUrl = "",
        source = TrackSource.ONLINE,
    )
    PulseTheme {
        HomeScreen(
            uiState = HomeUiState(
                isLoading = false,
                feed = HomeFeed(
                    trendingTracks = listOf(
                        sampleTrack,
                        sampleTrack.copy(id = "audius:2", title = "Afterglow", artistName = "Kiro"),
                    ),
                    trendingAlbums = listOf(
                        Album(id = "a1", title = "Neon Echoes", artistName = "Luma", trackCount = 10),
                        Album(id = "a2", title = "Night Drive", artistName = "Vektor", trackCount = 8),
                    ),
                ),
            ),
            playbackState = PlaybackState(currentTrack = sampleTrack, isPlaying = true),
            likedTrackIds = setOf("audius:1"),
            onSelectGenre = {},
            onRefresh = {},
            onPlayTrack = { _, _ -> },
            onToggleLike = {},
            onMoreTrack = {},
            onOpenAlbum = {},
            onOpenLikedSongs = {},
            onOpenLocalMusic = {},
            onOpenRecentlyPlayed = {},
            onOpenUserPlaylist = {},
        )
    }
}
