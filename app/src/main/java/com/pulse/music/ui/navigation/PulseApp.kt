package com.pulse.music.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pulse.music.domain.model.Track
import com.pulse.music.ui.components.AddToPlaylistSheet
import com.pulse.music.ui.components.CreatePlaylistDialog
import com.pulse.music.ui.components.MiniPlayerBar
import com.pulse.music.ui.components.TrackActionsSheet
import com.pulse.music.ui.detail.ArtistDetailScreen
import com.pulse.music.ui.detail.ArtistDetailViewModel
import com.pulse.music.ui.detail.AudiusCollectionViewModel
import com.pulse.music.ui.detail.CollectionDetailScreen
import com.pulse.music.ui.detail.LikedSongsViewModel
import com.pulse.music.ui.detail.LocalMusicViewModel
import com.pulse.music.ui.detail.RecentlyPlayedViewModel
import com.pulse.music.ui.detail.UserPlaylistDetailViewModel
import com.pulse.music.ui.home.HomeScreen
import com.pulse.music.ui.home.HomeViewModel
import com.pulse.music.ui.library.LibraryScreen
import com.pulse.music.ui.library.LibraryViewModel
import com.pulse.music.ui.player.NowPlayingScreen
import com.pulse.music.ui.player.PlayerViewModel
import com.pulse.music.ui.player.QueueBottomSheet
import com.pulse.music.ui.search.SearchScreen
import com.pulse.music.ui.search.SearchViewModel
import com.pulse.music.ui.theme.PulseBackground
import com.pulse.music.ui.theme.PulseSurface
import com.pulse.music.ui.theme.PulseTextPrimary
import com.pulse.music.ui.theme.PulseTextSecondary

private data class TopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private data class TrackMenuContext(
    val track: Track,
    val removeFromPlaylistAction: (() -> Unit)? = null,
)

@Composable
fun PulseApp(
    openNowPlayingSignal: Int,
    audioPermissionRevision: Int,
    onRequestAudioPermission: () -> Unit,
    playerViewModel: PlayerViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()
    val likedTrackIds by playerViewModel.likedTrackIds.collectAsStateWithLifecycle()
    val playlists by playerViewModel.playlists.collectAsStateWithLifecycle()

    var showNowPlaying by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var trackMenuContext by remember { mutableStateOf<TrackMenuContext?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }
    var createPlaylistForTrack by remember { mutableStateOf<Track?>(null) }

    LaunchedEffect(openNowPlayingSignal) {
        if (openNowPlayingSignal > 0 && playbackState.currentTrack != null) {
            showNowPlaying = true
        }
    }

    LaunchedEffect(audioPermissionRevision) {
        if (audioPermissionRevision > 0) {
            playerViewModel.refreshLocalAudio()
        }
    }

    LaunchedEffect(Unit) {
        playerViewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = showNowPlaying) {
        showNowPlaying = false
    }

    val topDestinations = remember {
        listOf(
            TopLevelDestination(HomeRoute, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
            TopLevelDestination(SearchRoute, "Search", Icons.Rounded.Search, Icons.Outlined.Search),
            TopLevelDestination(LibraryRoute, "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateToArtist: (String, String) -> Unit = { artistId, artistName ->
        showNowPlaying = false
        navController.navigate(ArtistDetailRoute(artistId = artistId, artistName = artistName))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseBackground),
    ) {
        Scaffold(
            containerColor = PulseBackground,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (playbackState.currentTrack != null) 70.dp else 0.dp),
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Transparent),
                ) {
                    if (playbackState.currentTrack != null) {
                        val currentId = playbackState.currentTrack?.id
                        MiniPlayerBar(
                            playbackState = playbackState,
                            isLiked = currentId != null && currentId in likedTrackIds,
                            onClick = { showNowPlaying = true },
                            onTogglePlayPause = playerViewModel::togglePlayPause,
                            onSkipNext = playerViewModel::skipNext,
                            onToggleLike = {
                                playbackState.currentTrack?.let(playerViewModel::toggleLike)
                            },
                        )
                    }

                    NavigationBar(
                        containerColor = PulseSurface.copy(alpha = 0.96f),
                        tonalElevation = 0.dp,
                        modifier = Modifier.navigationBarsPadding(),
                    ) {
                        topDestinations.forEach { dest ->
                            val selected = currentDestination?.hasRoute(dest.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = PulseTextPrimary,
                                    selectedTextColor = PulseTextPrimary,
                                    unselectedIconColor = PulseTextSecondary,
                                    unselectedTextColor = PulseTextSecondary,
                                    indicatorColor = Color.Transparent,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding()),
            ) {
                composable<HomeRoute> {
                    val vm: HomeViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    HomeScreen(
                        uiState = state,
                        playbackState = playbackState,
                        likedTrackIds = likedTrackIds,
                        onSelectGenre = vm::selectGenre,
                        onRefresh = vm::refresh,
                        onPlayTrack = playerViewModel::playTrack,
                        onToggleLike = playerViewModel::toggleLike,
                        onMoreTrack = { track -> trackMenuContext = TrackMenuContext(track) },
                        onOpenAlbum = { album ->
                            navController.navigate(
                                AudiusCollectionRoute(
                                    collectionId = album.id,
                                    title = album.title,
                                    isAlbum = album.isAlbum,
                                ),
                            )
                        },
                        onOpenLikedSongs = { navController.navigate(LikedSongsRoute) },
                        onOpenLocalMusic = { navController.navigate(LocalMusicRoute) },
                        onOpenRecentlyPlayed = { navController.navigate(RecentlyPlayedRoute) },
                        onOpenUserPlaylist = { id -> navController.navigate(UserPlaylistRoute(id)) },
                    )
                }

                composable<SearchRoute> {
                    val vm: SearchViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    SearchScreen(
                        uiState = state,
                        playbackState = playbackState,
                        likedTrackIds = likedTrackIds,
                        onQueryChange = vm::onQueryChange,
                        onClearQuery = vm::clearQuery,
                        onSelectFilter = vm::selectFilter,
                        onPlayTrack = playerViewModel::playTrack,
                        onToggleLike = playerViewModel::toggleLike,
                        onMoreTrack = { track -> trackMenuContext = TrackMenuContext(track) },
                        onOpenArtist = { artist -> navigateToArtist(artist.id, artist.name) },
                        onOpenAlbum = { album ->
                            navController.navigate(
                                AudiusCollectionRoute(
                                    collectionId = album.id,
                                    title = album.title,
                                    isAlbum = album.isAlbum,
                                ),
                            )
                        },
                    )
                }

                composable<LibraryRoute> {
                    val vm: LibraryViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(audioPermissionRevision) {
                        vm.refreshLocalAudio()
                    }
                    LibraryScreen(
                        uiState = state,
                        playbackState = playbackState,
                        likedTrackIds = likedTrackIds,
                        onSelectFilter = vm::selectFilter,
                        onCreatePlaylist = vm::createPlaylist,
                        onRenamePlaylist = vm::renamePlaylist,
                        onDeletePlaylist = vm::deletePlaylist,
                        onOpenLikedSongs = { navController.navigate(LikedSongsRoute) },
                        onOpenLocalMusic = { navController.navigate(LocalMusicRoute) },
                        onOpenRecentlyPlayed = { navController.navigate(RecentlyPlayedRoute) },
                        onOpenPlaylist = { id -> navController.navigate(UserPlaylistRoute(id)) },
                        onPlayTrack = playerViewModel::playTrack,
                        onToggleLike = playerViewModel::toggleLike,
                        onMoreTrack = { track -> trackMenuContext = TrackMenuContext(track) },
                        onRequestAudioPermission = onRequestAudioPermission,
                    )
                }

                composable<AudiusCollectionRoute> {
                    val vm: AudiusCollectionViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    CollectionDetailScreen(
                        uiState = state,
                        playbackState = playbackState,
                        likedTrackIds = likedTrackIds,
                        onBack = { navController.popBackStack() },
                        onPlayAll = { tracks, shuffle -> playerViewModel.playQueue(tracks, 0, shuffle) },
                        onPlayTrack = playerViewModel::playTrack,
                        onToggleLike = playerViewModel::toggleLike,
                        onMoreTrack = { track -> trackMenuContext = TrackMenuContext(track) },
                        onRetry = vm::reload,
                    )
                }

                composable<UserPlaylistRoute> {
                    val vm: UserPlaylistDetailViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    CollectionDetailScreen(
                        uiState = state,
                        playbackState = playbackState,
                        likedTrackIds = likedTrackIds,
                        onBack = { navController.popBackStack() },
                        onPlayAll = { tracks, shuffle -> playerViewModel.playQueue(tracks, 0, shuffle) },
                        onPlayTrack = playerViewModel::playTrack,
                        onToggleLike = playerViewModel::toggleLike,
                        onMoreTrack = { track ->
                            trackMenuContext = TrackMenuContext(
                                track = track,
                                removeFromPlaylistAction = { vm.removeTrack(track.id) },
                            )
                        },
                        onRenamePlaylist = vm::rename,
                        onDeletePlaylist = vm::delete,
                    )
                }

                composable<LikedSongsRoute> {
                    val vm: LikedSongsViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    CollectionDetailScreen(
                        uiState = state,
                        playbackState = playbackState,
                        likedTrackIds = likedTrackIds,
                        onBack = { navController.popBackStack() },
                        onPlayAll = { tracks, shuffle -> playerViewModel.playQueue(tracks, 0, shuffle) },
                        onPlayTrack = playerViewModel::playTrack,
                        onToggleLike = playerViewModel::toggleLike,
                        onMoreTrack = { track -> trackMenuContext = TrackMenuContext(track) },
                    )
                }

                composable<LocalMusicRoute> {
                    val vm: LocalMusicViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(audioPermissionRevision) {
                        vm.rescan()
                    }
                    CollectionDetailScreen(
                        uiState = state,
                        playbackState = playbackState,
                        likedTrackIds = likedTrackIds,
                        onBack = { navController.popBackStack() },
                        onPlayAll = { tracks, shuffle -> playerViewModel.playQueue(tracks, 0, shuffle) },
                        onPlayTrack = playerViewModel::playTrack,
                        onToggleLike = playerViewModel::toggleLike,
                        onMoreTrack = { track -> trackMenuContext = TrackMenuContext(track) },
                        onRetry = vm::rescan,
                        onRequestAudioPermission = onRequestAudioPermission,
                    )
                }

                composable<RecentlyPlayedRoute> {
                    val vm: RecentlyPlayedViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    CollectionDetailScreen(
                        uiState = state,
                        playbackState = playbackState,
                        likedTrackIds = likedTrackIds,
                        onBack = { navController.popBackStack() },
                        onPlayAll = { tracks, shuffle -> playerViewModel.playQueue(tracks, 0, shuffle) },
                        onPlayTrack = playerViewModel::playTrack,
                        onToggleLike = playerViewModel::toggleLike,
                        onMoreTrack = { track -> trackMenuContext = TrackMenuContext(track) },
                    )
                }

                composable<ArtistDetailRoute> {
                    val vm: ArtistDetailViewModel = hiltViewModel()
                    val state by vm.uiState.collectAsStateWithLifecycle()
                    ArtistDetailScreen(
                        uiState = state,
                        playbackState = playbackState,
                        likedTrackIds = likedTrackIds,
                        onBack = { navController.popBackStack() },
                        onRetry = vm::reload,
                        onPlayAll = { tracks, shuffle -> playerViewModel.playQueue(tracks, 0, shuffle) },
                        onPlayTrack = playerViewModel::playTrack,
                        onToggleLike = playerViewModel::toggleLike,
                        onMoreTrack = { track -> trackMenuContext = TrackMenuContext(track) },
                        onOpenAlbum = { album ->
                            navController.navigate(
                                AudiusCollectionRoute(
                                    collectionId = album.id,
                                    title = album.title,
                                    isAlbum = album.isAlbum,
                                ),
                            )
                        },
                    )
                }
            }
        }

        // Full-Screen Now Playing Overlay
        AnimatedVisibility(
            visible = showNowPlaying && playbackState.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val activeTrack = playbackState.currentTrack
            if (activeTrack != null) {
                NowPlayingScreen(
                    playbackState = playbackState,
                    isLiked = activeTrack.id in likedTrackIds,
                    onCollapse = { showNowPlaying = false },
                    onTogglePlayPause = playerViewModel::togglePlayPause,
                    onSkipNext = playerViewModel::skipNext,
                    onSkipPrevious = playerViewModel::skipPrevious,
                    onSeekTo = playerViewModel::seekTo,
                    onToggleShuffle = playerViewModel::toggleShuffle,
                    onCycleRepeat = playerViewModel::cycleRepeatMode,
                    onToggleLike = { playerViewModel.toggleLike(activeTrack) },
                    onOpenQueue = { showQueueSheet = true },
                    onAddToPlaylist = { addToPlaylistTrack = activeTrack },
                    onMoreClick = { trackMenuContext = TrackMenuContext(activeTrack) },
                    onArtistClick = navigateToArtist,
                )
            }
        }

        // Up Next Queue Sheet
        if (showQueueSheet) {
            QueueBottomSheet(
                playbackState = playbackState,
                onDismiss = { showQueueSheet = false },
                onSelectIndex = { index ->
                    playerViewModel.jumpToQueueIndex(index)
                },
                onRemoveIndex = playerViewModel::removeFromQueue,
                onMoveItem = playerViewModel::moveQueueItem,
            )
        }

        // Track Actions Sheet
        trackMenuContext?.let { ctx ->
            TrackActionsSheet(
                track = ctx.track,
                isLiked = ctx.track.id in likedTrackIds,
                canRemoveFromPlaylist = ctx.removeFromPlaylistAction != null,
                onDismiss = { trackMenuContext = null },
                onToggleLike = { playerViewModel.toggleLike(ctx.track) },
                onPlayNext = { playerViewModel.playNext(ctx.track) },
                onAddToQueue = { playerViewModel.addToQueue(ctx.track) },
                onAddToPlaylist = { addToPlaylistTrack = ctx.track },
                onOpenArtist = navigateToArtist,
                onRemoveFromPlaylist = ctx.removeFromPlaylistAction,
            )
        }

        // Add to Playlist Sheet
        addToPlaylistTrack?.let { track ->
            AddToPlaylistSheet(
                track = track,
                playlists = playlists,
                onDismiss = { addToPlaylistTrack = null },
                onCreateNewPlaylist = {
                    addToPlaylistTrack = null
                    createPlaylistForTrack = track
                },
                onSelectPlaylist = { playlist ->
                    playerViewModel.addTrackToPlaylist(playlist, track)
                    addToPlaylistTrack = null
                },
            )
        }

        // Create New Playlist (and immediately add track)
        createPlaylistForTrack?.let { track ->
            CreatePlaylistDialog(
                onDismiss = { createPlaylistForTrack = null },
                onConfirm = { name, description ->
                    playerViewModel.createPlaylistAndAddTrack(name, description, track)
                    createPlaylistForTrack = null
                },
            )
        }
    }
}
