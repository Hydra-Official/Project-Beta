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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pulse.music.domain.model.Album
import com.pulse.music.domain.model.Artist
import com.pulse.music.domain.model.PlaybackState
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.ui.components.ArtworkImage
import com.pulse.music.ui.components.BetaProfileBadge
import com.pulse.music.ui.components.LocalBottomChromePadding
import com.pulse.music.ui.components.TrackRow
import com.pulse.music.ui.components.formatCount
import com.pulse.music.ui.home.SpotifyPillChip
import com.pulse.music.ui.theme.GenrePalette
import com.pulse.music.ui.theme.PulseBackground
import com.pulse.music.ui.theme.PulseGreen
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
    onRemoveRecentQuery: (String) -> Unit,
    onSelectFilter: (SearchFilter) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onQueue: (Track) -> Unit,
    onSave: (Track) -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenAlbum: (Album) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PulseBackground)
            .statusBarsPadding(),
    ) {
        // Spotify Search Top Header: Circular Avatar + Bold "Search"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BetaProfileBadge(size = 34.dp)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = "Search",
                style = MaterialTheme.typography.headlineLarge,
                color = PulseTextPrimary,
            )
        }

        // Exact Spotify crisp pure-white search bar (48dp height, 4dp corners)
        Surface(
            color = Color.White,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(48.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = Color(0xFF121212),
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (uiState.query.isEmpty()) {
                        Text(
                            text = "What do you want to listen to?",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = Color(0xFF535353),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = uiState.query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF121212),
                        ),
                        cursorBrush = SolidColor(Color(0xFF121212)),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (uiState.query.isNotEmpty()) {
                    IconButton(onClick = onClearQuery) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = Color(0xFF121212),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        if (uiState.query.isBlank()) {
            SearchBrowseContent(
                recentQueries = uiState.recentQueries,
                onSelectRecentQuery = { query ->
                    focusManager.clearFocus()
                    onQueryChange(query)
                },
                onRemoveRecentQuery = onRemoveRecentQuery,
                onSelectGenre = onQueryChange,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SearchFilter.entries) { filter ->
                    SpotifyPillChip(
                        label = filter.label,
                        selected = uiState.selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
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
                    CircularProgressIndicator(color = PulseGreen, strokeWidth = 3.dp)
                }
            } else {
                SearchResultsList(
                    uiState = uiState,
                    playbackState = playbackState,
                    likedTrackIds = likedTrackIds,
                    onPlayTrack = onPlayTrack,
                    onToggleLike = onToggleLike,
                    onMoreTrack = onMoreTrack,
                    onQueue = onQueue,
                    onSave = onSave,
                    onOpenArtist = onOpenArtist,
                    onOpenAlbum = onOpenAlbum,
                )
            }
        }
    }
}

@Composable
private fun SearchBrowseContent(
    recentQueries: List<String>,
    onSelectRecentQuery: (String) -> Unit,
    onRemoveRecentQuery: (String) -> Unit,
    onSelectGenre: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomChromePadding.current + 16.dp
    val pairs = SearchViewModel.BROWSE_GENRES.chunked(2)

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (recentQueries.isNotEmpty()) {
            item {
                Text(
                    text = "Recent searches",
                    style = MaterialTheme.typography.titleMedium,
                    color = PulseTextPrimary,
                )
            }
            items(recentQueries, key = { "recent_$it" }) { query ->
                RecentSearchRow(
                    query = query,
                    onClick = { onSelectRecentQuery(query) },
                    onRemove = { onRemoveRecentQuery(query) },
                )
            }
        }
        item {
            Text(
                text = "Browse all",
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.5.sp),
                color = PulseTextPrimary,
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }
        items(pairs.size) { rowIndex ->
            val pair = pairs[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pair.forEachIndexed { colIndex, genre ->
                    val index = rowIndex * 2 + colIndex
                    val baseColor = GenrePalette[index % GenrePalette.size]
                    val icon = genreIconFor(index)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(96.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(baseColor)
                            .clickable { onSelectGenre(genre) },
                    ) {
                        // Spotify's signature 25°-rotated artwork tile tucked into bottom-right
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 12.dp, y = 10.dp)
                                .size(66.dp)
                                .rotate(24f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.28f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(32.dp),
                            )
                        }

                        Text(
                            text = genre,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 12.dp, top = 12.dp, end = 54.dp),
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
private fun RecentSearchRow(
    query: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clickable(onClick = onClick),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = PulseTextSecondary,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = query,
                style = MaterialTheme.typography.bodyLarge,
                color = PulseTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove recent search: $query",
                tint = PulseTextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun genreIconFor(index: Int): ImageVector = when (index % 8) {
    0 -> Icons.Rounded.GraphicEq
    1 -> Icons.Rounded.Mic
    2 -> Icons.Rounded.Nightlight
    3 -> Icons.Rounded.MusicNote
    4 -> Icons.Rounded.Album
    5 -> Icons.Rounded.Headphones
    6 -> Icons.Rounded.Equalizer
    else -> Icons.Rounded.Piano
}

@Composable
private fun SearchResultsList(
    uiState: SearchUiState,
    playbackState: PlaybackState,
    likedTrackIds: Set<String>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onMoreTrack: (Track) -> Unit,
    onQueue: (Track) -> Unit,
    onSave: (Track) -> Unit,
    onOpenArtist: (Artist) -> Unit,
    onOpenAlbum: (Album) -> Unit,
) {
    val bottomPadding = LocalBottomChromePadding.current + 16.dp
    val results = uiState.results
    val filter = uiState.selectedFilter
    val showLocal = (filter == SearchFilter.ALL || filter == SearchFilter.LOCAL) && results.localTracks.isNotEmpty()
    val showArtists = (filter == SearchFilter.ALL || filter == SearchFilter.ARTISTS) && results.artists.isNotEmpty()
    val showAlbums = (filter == SearchFilter.ALL || filter == SearchFilter.ALBUMS) && results.albums.isNotEmpty()
    val showTracks = (filter == SearchFilter.ALL || filter == SearchFilter.TRACKS) && results.tracks.isNotEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = bottomPadding),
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
                        text = "No results found for \"${uiState.query}\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = PulseTextPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Try searching with different keywords or genres.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PulseTextSecondary,
                    )
                }
            }
        }

        if (showTracks) {
            item { SearchSectionTitle("Songs") }
            items(
                items = if (filter == SearchFilter.ALL) results.tracks.take(10) else results.tracks,
                key = { "track_${it.id}" },
            ) { track ->
                SearchSongSwipe(track.id, { onSave(track) }, { onQueue(track) }) {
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
        }

        if (showLocal) {
            item { SearchSectionTitle("On this device") }
            items(results.localTracks, key = { "local_${it.id}" }) { track ->
                SearchSongSwipe(track.id, { onSave(track) }, { onQueue(track) }) {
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
        }

        if (showArtists) {
            item { SearchSectionTitle("Artists") }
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
                        modifier = Modifier.size(50.dp),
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
                                    tint = Color(0xFF3D91F4),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        val artistSub = if (artist.followerCount > 0) {
                            "Artist • ${formatCount(artist.followerCount.toLong())} followers"
                        } else {
                            "Artist"
                        }
                        Text(
                            text = artistSub,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PulseTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (showAlbums) {
            item { SearchSectionTitle("Albums & playlists") }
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
                        modifier = Modifier.size(50.dp),
                        shape = RoundedCornerShape(4.dp),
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
            onRemoveRecentQuery = {},
            onSelectFilter = {},
            onPlayTrack = { _, _ -> },
            onToggleLike = {},
            onMoreTrack = {},
            onSave = {},
            onQueue = {},
            onOpenArtist = {},
            onOpenAlbum = {},
        )
    }
}
