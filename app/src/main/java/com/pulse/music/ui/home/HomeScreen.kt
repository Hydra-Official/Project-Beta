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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.pulse.music.data.repository.HomeFeed
import com.pulse.music.domain.model.Album
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.ui.components.ArtworkImage
import com.pulse.music.ui.components.GradientIconTile
import com.pulse.music.ui.components.PlaylistMosaicArtwork
import com.pulse.music.ui.components.TrackRow
import com.pulse.music.ui.components.greetingForCurrentHour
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
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1A3324), PulseBackground, PulseBackground),
                    startY = 0f,
                    endY = 720f,
                ),
            ),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Header + Greeting
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = greetingForCurrentHour(),
                    style = MaterialTheme.typography.headlineLarge,
                    color = PulseTextPrimary,
                )
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh catalog",
                        tint = PulseTextSecondary,
                    )
                }
            }
        }

        // Genre filter pills
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 14.dp),
            ) {
                items(HomeViewModel.GENRES) { genre ->
                    val selected = uiState.selectedGenre == genre
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectGenre(genre) },
                        label = { Text(genre, style = MaterialTheme.typography.labelLarge) },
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
        }

        // Spotify-style 2-column quick access grid
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QuickAccessTile(
                        title = "Liked Songs",
                        onClick = onOpenLikedSongs,
                        modifier = Modifier.weight(1f),
                        leading = {
                            GradientIconTile(
                                icon = Icons.Rounded.Favorite,
                                startColor = LikedGradientStart,
                                endColor = LikedGradientEnd,
                                contentDescription = null,
                                modifier = Modifier.size(54.dp),
                                shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp),
                                iconSize = 24.dp,
                            )
                        },
                    )
                    QuickAccessTile(
                        title = "On This Device",
                        onClick = onOpenLocalMusic,
                        modifier = Modifier.weight(1f),
                        leading = {
                            GradientIconTile(
                                icon = Icons.Rounded.Headphones,
                                startColor = LocalGradientStart,
                                endColor = LocalGradientEnd,
                                contentDescription = null,
                                modifier = Modifier.size(54.dp),
                                shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp),
                                iconSize = 24.dp,
                            )
                        },
                    )
                }

                val firstPlaylist = uiState.userPlaylists.firstOrNull()
                if (firstPlaylist != null || uiState.recentlyPlayed.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickAccessTile(
                            title = "Recently Played",
                            onClick = onOpenRecentlyPlayed,
                            modifier = Modifier.weight(1f),
                            leading = {
                                GradientIconTile(
                                    icon = Icons.Rounded.History,
                                    startColor = HistoryGradientStart,
                                    endColor = HistoryGradientEnd,
                                    contentDescription = null,
                                    modifier = Modifier.size(54.dp),
                                    shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp),
                                    iconSize = 24.dp,
                                )
                            },
                        )
                        if (firstPlaylist != null) {
                            QuickAccessTile(
                                title = firstPlaylist.name,
                                onClick = { onOpenUserPlaylist(firstPlaylist.id) },
                                modifier = Modifier.weight(1f),
                                leading = {
                                    PlaylistMosaicArtwork(
                                        urls = firstPlaylist.coverArtworkUrls,
                                        contentDescription = null,
                                        modifier = Modifier.size(54.dp),
                                        shape = RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp),
                                    )
                                },
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
        }

        // Recently Played carousel
        if (uiState.recentlyPlayed.isNotEmpty()) {
            item {
                SectionHeader(title = "Jump back in")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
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
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Loading / Error Banner
        if (uiState.isLoading && uiState.feed.trendingTracks.isEmpty()) {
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
        } else if (uiState.errorMessage != null && uiState.feed.trendingTracks.isEmpty()) {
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
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Offline or unable to reach Audius",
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
        }

        // Trending Albums carousel
        if (uiState.feed.trendingAlbums.isNotEmpty()) {
            item {
                SectionHeader(title = "Trending albums")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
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
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Featured Playlists carousel
        if (uiState.feed.featuredPlaylists.isNotEmpty()) {
            item {
                SectionHeader(title = "Featured playlists")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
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
                Spacer(modifier = Modifier.height(24.dp))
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

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = PulseTextPrimary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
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
            .height(54.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(PulseSurfaceElevated)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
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
            .width(146.dp)
            .clickable(onClick = onClick),
    ) {
        ArtworkImage(
            url = artworkUrl,
            contentDescription = title,
            modifier = Modifier.size(146.dp),
            shape = RoundedCornerShape(10.dp),
            iconSize = 44.dp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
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

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun HomeScreenPreview() {
    val sampleTrack = Track(
        id = "audius:1",
        title = "Starlight Pulse",
        artistName = "Luma",
        durationMs = 204_000L,
        streamUrl = "",
        source = TrackSource.AUDIUS,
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
