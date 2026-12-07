package com.pulse.music.ui.search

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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.pulse.music.domain.model.Album
import com.pulse.music.domain.model.Artist
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.ui.components.ArtworkImage
import com.pulse.music.ui.components.TrackRow
import com.pulse.music.ui.components.formatCount
import com.pulse.music.ui.theme.GenrePalette
import com.pulse.music.ui.theme.PulseBackground
import com.pulse.music.ui.theme.PulseGreen
import com.pulse.music.ui.theme.PulseSurfaceElevated
import com.pulse.music.ui.theme.PulseTextPrimary
import com.pulse.music.ui.theme.PulseTextSecondary
import com.pulse.music.ui.theme.PulseTheme

@Composable
fun SearchScreen(
    uiState: SearchUiState,
    playbackState: PlaybackState,
    likedTrackIds: Set<String>,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSelectFilter: (SearchFilter) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PulseBackground)
            .statusBarsPadding(),
    ) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.headlineLarge,
            color = PulseTextPrimary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
        )

        OutlinedTextField(
            value = uiState.query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = "Songs, artists, albums, or local audio",
                    color = PulseTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = PulseTextPrimary,
                )
            },
            trailingIcon = {
                if (uiState.query.isNotEmpty()) {
                    IconButton(onClick = onClearQuery) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = PulseTextSecondary,
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = PulseSurfaceElevated,
                unfocusedContainerColor = PulseSurfaceElevated,
                focusedBorderColor = PulseGreen,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = PulseTextPrimary,
                unfocusedTextColor = PulseTextPrimary,
                cursorColor = PulseGreen,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        if (uiState.query.isBlank()) {
            BrowseGenreGrid(
                onSelectGenre = onQueryChange,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SearchFilter.entries) { filter ->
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

            if (uiState.isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = PulseGreen)
                }
            } else {
                SearchResultsList(
                    uiState = uiState,
                    playbackState = playbackState,
                    likedTrackIds = likedTrackIds,
                    onPlayTrack = onPlayTrack,
                    onToggleLike = onToggleLike,
                    onMoreTrack = onMoreTrack,
                    onOpenArtist = onOpenArtist,
                    onOpenAlbum = onOpenAlbum,
                )
            }
        }
    }
}

@Composable
private fun BrowseGenreGrid(
    onSelectGenre: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pairs = SearchViewModel.BROWSE_GENRES.chunked(2)
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Browse all",
                style = MaterialTheme.typography.titleLarge,
                color = PulseTextPrimary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        items(pairs.size) { rowIndex ->
            val pair = pairs[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pair.forEachIndexed { colIndex, genre ->
                    val paletteIndex = (rowIndex * 2 + colIndex) % GenrePalette.size
                    val baseColor = GenrePalette[paletteIndex]
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(92.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(baseColor, baseColor.copy(alpha = 0.65f)),
                                ),
                            )
                            .clickable { onSelectGenre(genre) }
                            .padding(14.dp),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        Text(
                            text = genre,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SearchResultsList(
    uiState: SearchUiState,
    playbackState: PlaybackState,
    likedTrackIds: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenAlbum: (Album) -> Unit,
) {
    val results = uiState.results
    val filter = uiState.selectedFilter
    val showLocal = (filter == SearchFilter.ALL || filter == SearchFilter.LOCAL) && results.localTracks.isNotEmpty()
    val showArtists = (filter == SearchFilter.ALL || filter == SearchFilter.ARTISTS) && results.artists.isNotEmpty()
    val showAlbums = (filter == SearchFilter.ALL || filter == SearchFilter.ALBUMS) && results.albums.isNotEmpty()
    val showTracks = (filter == SearchFilter.ALL || filter == SearchFilter.TRACKS) && results.tracks.isNotEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        if (results.onlineError != null) {
            item {
                Text(
                    text = "Streaming search unavailable: ${results.onlineError}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PulseTextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        if (!showLocal && !showArtists && !showAlbums && !showTracks) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "No results for \"${uiState.query}\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = PulseTextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Try a different song, artist, or genre.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PulseTextSecondary,
                    )
                }
            }
        }

        if (showLocal) {
            item {
                SearchSectionTitle("On this device")
            }
            items(results.localTracks, key = { "local_${it.id}" }) { track ->
                TrackRow(
                    track = track,
                    isCurrentTrack = playbackState.currentTrack?.id == track.id,
                    isPlaying = playbackState.isPlaying,
                    isLiked = track.id in likedTrackIds,
                    onClick = { onPlayTrack(track, results.localTracks) },
                    onToggleLike = { onToggleLike(track) },
                    onMoreClick = { onMoreTrack(track) },
                )
            }
        }

        if (showArtists) {
            item {
                SearchSectionTitle("Artists")
            }
            items(
                items = if (filter == SearchFilter.ALL) results.artists.take(5) else results.artists,
                key = { "artist_${it.id}" },
            ) { artist ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenArtist(artist) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtworkImage(
                        url = artist.avatarUrl,
                        contentDescription = artist.name,
                        modifier = Modifier.size(52.dp),
                        shape = CircleShape,
                        fallbackIcon = Icons.Rounded.Person,
                        iconSize = 24.dp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = artist.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = PulseTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (artist.isVerified) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = "Verified",
                                    tint = PulseGreen,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Text(
                            text = "Artist • ${formatCount(artist.followerCount.toLong())} followers",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (showTracks) {
            item {
                SearchSectionTitle("Songs")
            }
            items(
                items = if (filter == SearchFilter.ALL) results.tracks.take(10) else results.tracks,
                key = { "track_${it.id}" },
            ) { track ->
                TrackRow(
                    track = track,
                    isCurrentTrack = playbackState.currentTrack?.id == track.id,
                    isPlaying = playbackState.isPlaying,
                    isLiked = track.id in likedTrackIds,
                    onClick = { onPlayTrack(track, results.tracks) },
                    onToggleLike = { onToggleLike(track) },
                    onMoreClick = { onMoreTrack(track) },
                )
            }
        }

        if (showAlbums) {
            item {
                SearchSectionTitle("Albums & playlists")
            }
            items(
                items = if (filter == SearchFilter.ALL) results.albums.take(8) else results.albums,
                key = { "album_${it.id}" },
            ) { album ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAlbum(album) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtworkImage(
                        url = album.artworkUrl,
                        contentDescription = album.title,
                        modifier = Modifier.size(52.dp),
                        shape = RoundedCornerShape(6.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = album.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = PulseTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val typeLabel = if (album.isAlbum) "Album" else "Playlist"
                        Text(
                            text = "$typeLabel • ${album.artistName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = PulseTextPrimary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun SearchScreenPreview() {
    PulseTheme {
        SearchScreen(
            uiState = SearchUiState(),
            playbackState = PlaybackState(),
            likedTrackIds = emptySet(),
            onQueryChange = {},
            onClearQuery = {},
            onSelectFilter = {},
            onPlayTrack = { _, _ -> },
            onToggleLike = {},
            onMoreTrack = {},
            onOpenArtist = {},
            onOpenAlbum = {},
        )
    }
}
