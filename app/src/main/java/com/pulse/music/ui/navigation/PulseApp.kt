package com.pulse.music.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pulse.music.UpdatePrompt
import com.pulse.music.UpdateSettings
import com.pulse.music.UpdateViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pulse.music.domain.model.Track
import com.pulse.music.domain.model.TrackSource
import com.pulse.music.ui.components.AddToPlaylistSheet
import com.pulse.music.ui.components.CreatePlaylistDialog
import com.pulse.music.ui.components.LocalBottomChromePadding
import com.pulse.music.ui.components.SpotifyLibraryIcon
import com.pulse.music.ui.components.TrackActionsSheet
import com.pulse.music.ui.components.rememberPlayerMotion
import com.pulse.music.ui.components.rememberNoRippleInteractionSource
import com.pulse.music.ui.detail.ArtistDetailScreen
import com.pulse.music.ui.detail.ArtistDetailViewModel
import com.pulse.music.ui.detail.CatalogCollectionViewModel
import com.pulse.music.ui.detail.CollectionDetailScreen
import com.pulse.music.ui.detail.LikedSongsViewModel
import com.pulse.music.ui.detail.LocalMusicViewModel
import com.pulse.music.ui.detail.RecentlyPlayedViewModel
import com.pulse.music.ui.detail.MatchSheet
import com.pulse.music.ui.detail.UserPlaylistDetailViewModel
import com.pulse.music.ui.home.HomeScreen
import com.pulse.music.ui.home.HomeViewModel
import com.pulse.music.ui.library.LibraryScreen
import com.pulse.music.ui.library.LibraryViewModel
import com.pulse.music.ui.library.ImportProgress
import com.pulse.music.ui.player.PlayerLayers
import com.pulse.music.ui.player.JamSheet
import com.pulse.music.ui.player.PlayerViewModel
import com.pulse.music.ui.player.QueueBottomSheet
import com.pulse.music.ui.search.SearchScreen
import com.pulse.music.ui.search.SearchViewModel
import com.pulse.music.ui.theme.PulseBackground
import com.pulse.music.ui.theme.PulseTextPrimary
import com.pulse.music.ui.theme.PulseTextSecondary

private enum class TopTab(val label: String) {
    HOME("Home"),
    SEARCH("Search"),
    LIBRARY("Your Library"),
}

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
    val library: LibraryViewModel = hiltViewModel()
    val snackbarHostState = remember { SnackbarHostState() }

    val playback = playerViewModel.playbackState.collectAsStateWithLifecycle()
    // A clock tick only changes the player, never the lists behind it.
    val playbackState by remember(playback) {
        derivedStateOf { playback.value.copy(positionMs = 0L) }
    }
    val motion = rememberPlayerMotion(playbackState, playerViewModel::skipNext, playerViewModel::swipePrevious)
    val updates: UpdateViewModel = viewModel()
    UpdatePrompt(updates, playbackState.isPlaying || playbackState.isBuffering)
    val enrichedArtworkUrl by playerViewModel.enrichedArtworkUrl.collectAsStateWithLifecycle()
    val likedTrackIds by playerViewModel.likedTrackIds.collectAsStateWithLifecycle()
    val playlists by playerViewModel.playlists.collectAsStateWithLifecycle()

    val jam by playerViewModel.jam.state.collectAsStateWithLifecycle()
    var showJam by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var trackMenuContext by remember { mutableStateOf<TrackMenuContext?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<Track?>(null) }
    var createPlaylistForTrack by remember { mutableStateOf<Track?>(null) }

    LaunchedEffect(openNowPlayingSignal) {
        if (openNowPlayingSignal > 0 && playbackState.currentTrack != null) {
            motion.expand()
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

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val onTabs = navBackStackEntry?.destination?.hasRoute<HomeRoute>() == true
    val pager = rememberPagerState { TopTab.entries.size }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val navigateToTopTab: (TopTab) -> Unit = { tab ->
        if (!onTabs) navController.popBackStack<HomeRoute>(inclusive = false)
        scope.launch { pager.animateScrollToPage(tab.ordinal) }
    }
    LaunchedEffect(pager.currentPage) { focusManager.clearFocus() }

    val navigateToArtist: (String, String) -> Unit = { artistId, artistName ->
        motion.collapse()
        navController.navigate(
            ArtistDetailRoute(
                artistId = artistId,
                artistName = artistName,
            ),
        )
    }

    val navBarInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hasMiniPlayer = playbackState.currentTrack != null
    val bottomChromeHeight = navBarInsetBottom + 58.dp + if (hasMiniPlayer) 64.dp else 0.dp

    CompositionLocalProvider(LocalBottomChromePadding provides bottomChromeHeight) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PulseBackground),
        ) {
            // Full-bleed NavHost so lists scroll seamlessly behind the translucent Spotify bottom fade
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    // The detail screen stays stationary underneath the moving player.
                    if (!onTabs && hasMiniPlayer) compositingStrategy = CompositingStrategy.Offscreen
                },
                enterTransition = { fadeIn(tween(180)) },
                exitTransition = { fadeOut(tween(150)) },
            ) {
                composable<SettingsRoute> {
                    UpdateSettings(updates, playbackState.isPlaying || playbackState.isBuffering, onBack = { navController.popBackStack() })
                }
                composable<HomeRoute> {
                    BackHandler(enabled = pager.currentPage != 0 && !motion.isOpen) {
                        navigateToTopTab(TopTab.HOME)
                    }
                    HorizontalPager(
                        state = pager,
                        modifier = Modifier.fillMaxSize(),
                        beyondViewportPageCount = TopTab.entries.size - 1,
                    ) { page ->
                        val layer = Modifier.graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        when (TopTab.entries[page]) {
                            TopTab.HOME -> {
                                val vm: HomeViewModel = hiltViewModel()
                                val state by vm.uiState.collectAsStateWithLifecycle()
                                HomeScreen(
                                    modifier = layer,
                                    onJam = { showJam = true },
                                    jamActive = jam.active,
                                    onSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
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
                                            CatalogCollectionRoute(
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
                            TopTab.SEARCH -> {
                                val vm: SearchViewModel = hiltViewModel()
                                val state by vm.uiState.collectAsStateWithLifecycle()
                                SearchScreen(
                                    onSave = playerViewModel::saveLiked,
                                    onQueue = playerViewModel::addToQueue,
                                    modifier = layer,
                                    uiState = state,
                                    playbackState = playbackState,
                                    likedTrackIds = likedTrackIds,
                                    onQueryChange = vm::onQueryChange,
                                    onClearQuery = vm::clearQuery,
                                    onRemoveRecentQuery = vm::removeRecentQuery,
                                    onSelectFilter = vm::selectFilter,
                                    onPlayTrack = playerViewModel::playTrack,
                                    onToggleLike = playerViewModel::toggleLike,
                                    onMoreTrack = { track -> trackMenuContext = TrackMenuContext(track) },
                                    onOpenArtist = { artist -> navigateToArtist(artist.id, artist.name) },
                                    onOpenAlbum = { album ->
                                        navController.navigate(
                                            CatalogCollectionRoute(
                                                collectionId = album.id,
                                                title = album.title,
                                                isAlbum = album.isAlbum,
                                            ),
                                        )
                                    },
                                )
                            }
                            TopTab.LIBRARY -> {
                                val vm = library
                                val state by vm.uiState.collectAsStateWithLifecycle()
                                val playlistImport by vm.playlistImport.collectAsStateWithLifecycle()
                                LaunchedEffect(audioPermissionRevision) {
                                    vm.refreshLocalAudio()
                                }
                                LibraryScreen(
                                    modifier = layer,
                                    uiState = state,
                                    playbackState = playbackState,
                                    likedTrackIds = likedTrackIds,
                                    onSelectFilter = vm::selectFilter,
                                    onCreatePlaylist = vm::createPlaylist,
                                    playlistImport = playlistImport,
                                    onImportPlaylist = vm::importSpotifyPlaylist,
                                    onRenamePlaylist = vm::renamePlaylist,
                                    onDeletePlaylist = vm::deletePlaylist,
                                    onOpenSearch = { navigateToTopTab(TopTab.SEARCH) },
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
                        }
                    }
                }

                composable<CatalogCollectionRoute> {
                    val vm: CatalogCollectionViewModel = hiltViewModel()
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
                        onOpenArtist = navigateToArtist,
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
                        onShowMissing = vm::showMissing,
                        onRenamePlaylist = vm::rename,
                        onDeletePlaylist = vm::delete,
                    )
                    val match by vm.match.collectAsStateWithLifecycle()
                    match?.let {
                        MatchSheet(
                            state = it,
                            tracks = state.missingTracks,
                            open = vm::openMatch,
                            search = vm::searchMatches,
                            choose = vm::chooseMatch,
                            back = vm::showMissing,
                            close = vm::closeMatch,
                        )
                    }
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
                                CatalogCollectionRoute(
                                    collectionId = album.id,
                                    title = album.title,
                                    isAlbum = album.isAlbum,
                                ),
                            )
                        },
                    )
                }
            }

            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = bottomChromeHeight + 8.dp)) {
                SnackbarHost(hostState = snackbarHostState)
                val progress by library.playlistImport.collectAsStateWithLifecycle()
                ImportProgress(progress, library::closePlaylistImport) { id ->
                    navController.navigate(UserPlaylistRoute(id))
                }
            }

            // Floating Spotify Translucent Black-Fade Chrome (Mini-Player + 3-Tab Bottom Bar)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.25f to Color(0xB8000000),
                                0.58f to Color(0xF0000000),
                                1.0f to Color(0xFF000000),
                            ),
                        ),
                    )
                    .padding(top = 14.dp),
            ) {
                if (hasMiniPlayer) Spacer(modifier = Modifier.height(60.dp))

                // Compact Spotify 3-Tab Bottom Navigation Bar (Home, Search, Your Library)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .height(54.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TopTab.entries.forEach { tab ->
                        val selected = pager.currentPage == tab.ordinal
                        val tint = if (selected) PulseTextPrimary else PulseTextSecondary
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(
                                    interactionSource = rememberNoRippleInteractionSource(),
                                    indication = null,
                                    onClick = { navigateToTopTab(tab) },
                                )
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            when (tab) {
                                TopTab.HOME -> Icon(
                                    imageVector = if (selected) Icons.Rounded.Home else Icons.Outlined.Home,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(25.dp),
                                )

                                TopTab.SEARCH -> Icon(
                                    imageVector = if (selected) Icons.Rounded.Search else Icons.Outlined.Search,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(25.dp),
                                )

                                TopTab.LIBRARY -> SpotifyLibraryIcon(
                                    selected = selected,
                                    tint = tint,
                                    modifier = Modifier.size(23.dp),
                                )
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (hasMiniPlayer) {
                BackHandler(enabled = motion.isOpen, onBack = motion::collapse)
                PlayerLayers(
                    playback = playback,
                    motion = motion,
                    bottomChromeHeight = bottomChromeHeight - 8.dp,
                    playerViewModel = playerViewModel,
                    enrichedArtworkUrl = enrichedArtworkUrl,
                    likedTrackIds = likedTrackIds,
                    onOpenQueue = { showQueueSheet = true },
                    onJam = { showJam = true },
                    jamActive = jam.active,
                    onAddToPlaylist = { addToPlaylistTrack = it },
                    onMoreClick = { trackMenuContext = TrackMenuContext(it) },
                    onArtistClick = navigateToArtist,
                )
            }

            if (showJam) {
                JamSheet(
                    state = jam,
                    onCreate = playerViewModel.jam::create,
                    onJoin = playerViewModel::joinJam,
                    onLeave = playerViewModel.jam::leave,
                    onChoose = {
                        showJam = false
                        motion.collapse()
                        navController.navigate(LocalMusicRoute) { launchSingleTop = true }
                    },
                    onDismiss = { showJam = false },
                )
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
}
