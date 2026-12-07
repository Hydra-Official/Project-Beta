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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import com.pulse.music.domain.model.Album
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.ui.components.ArtworkImage
import com.pulse.music.ui.components.TrackRow
import com.pulse.music.ui.components.formatCount
import com.pulse.music.ui.home.SquareMediaCard
import com.pulse.music.ui.theme.PulseBackground
import com.pulse.music.ui.theme.PulseGreen
import com.pulse.music.ui.theme.PulseTextPrimary
import com.pulse.music.ui.theme.PulseTextSecondary

@Composable
fun ArtistDetailScreen(
    uiState: ArtistDetailUiState,
    playbackState: PlaybackState,
    likedTrackIds: Set<String>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayAll: (List<Track>, Boolean) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    val details = uiState.details
    val artist = details?.artist

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PulseBackground),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        // Artist Banner Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp),
            ) {
                ArtworkImage(
                    url = artist?.coverUrl ?: artist?.avatarUrl,
                    contentDescription = artist?.name ?: uiState.fallbackName,
                    modifier = Modifier.fillMaxSize(),
                    shape = RectangleShape,
                    fallbackIcon = Icons.Rounded.Person,
                    iconSize = 72.dp,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Transparent,
                                    PulseBackground.copy(alpha = 0.85f),
                                    PulseBackground,
                                ),
                            ),
                        ),
                )

                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(8.dp)
                        .align(Alignment.TopStart),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    if (artist?.isVerified == true) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = "Verified Artist",
                                tint = PulseGreen,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Verified Artist",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = artist?.name ?: uiState.fallbackName.ifBlank { "Artist" },
                        style = MaterialTheme.typography.headlineLarge,
                        color = PulseTextPrimary,
                    )
                    if (artist != null) {
                        Text(
                            text = "${formatCount(artist.followerCount.toLong())} followers • ${artist.trackCount} tracks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseTextSecondary,
                        )
                    }
                }
            }
        }

        if (uiState.isLoading && details == null) {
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
        } else if (uiState.errorMessage != null && details == null) {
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
        } else if (details != null) {
            // Play / Shuffle Bar
            if (details.topTracks.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        if (!details.artist.bio.isNullOrBlank()) {
                            Text(
                                text = details.artist.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PulseTextSecondary,
                                maxLines = 2,
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        IconButton(onClick = { onPlayAll(details.topTracks, true) }) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle artist",
                                tint = PulseTextSecondary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            onClick = { onPlayAll(details.topTracks, false) },
                            shape = CircleShape,
                            color = PulseGreen,
                            modifier = Modifier.size(54.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play artist",
                                    tint = Color.Black,
                                    modifier = Modifier.size(32.dp),
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Popular",
                        style = MaterialTheme.typography.titleLarge,
                        color = PulseTextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                itemsIndexed(
                    items = details.topTracks,
                    key = { index, track -> "artist_track_${track.id}_$index" },
                ) { index, track ->
                    TrackRow(
                        track = track,
                        isCurrentTrack = playbackState.currentTrack?.id == track.id,
                        isPlaying = playbackState.isPlaying,
                        isLiked = track.id in likedTrackIds,
                        indexNumber = index + 1,
                        onClick = { onPlayTrack(track, details.topTracks) },
                        onToggleLike = { onToggleLike(track) },
                        onMoreClick = { onMoreTrack(track) },
                    )
                }
            }

            if (details.releases.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Albums & playlists",
                        style = MaterialTheme.typography.titleLarge,
                        color = PulseTextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(details.releases, key = { "rel_${it.id}" }) { release ->
                            SquareMediaCard(
                                title = release.title,
                                subtitle = if (release.isAlbum) "Album" else "Playlist",
                                artworkUrl = release.artworkUrl,
                                onClick = { onOpenAlbum(release) },
                            )
                        }
                    }
                }
            }
        }
    }
}
