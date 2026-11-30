package com.musicflow.app.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.musicflow.app.AppContainer
import com.musicflow.app.R
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.ui.components.AddToPlaylistDialog
import com.musicflow.app.ui.components.UnifiedMiniPlayerBar
import com.musicflow.app.ui.home.HomeScreen
import com.musicflow.app.ui.home.HomeViewModel
import com.musicflow.app.ui.library.LibraryScreen
import com.musicflow.app.ui.library.LibraryViewModel
import com.musicflow.app.ui.music.MusicScreen
import com.musicflow.app.ui.music.MusicViewModel
import com.musicflow.app.ui.player.PlayerScreen
import com.musicflow.app.ui.search.SearchScreen
import com.musicflow.app.ui.search.SearchViewModel
import com.musicflow.app.ui.settings.SettingsScreen
import com.musicflow.app.ui.settings.SettingsViewModel
import com.musicflow.app.ui.videos.VideosScreen
import com.musicflow.app.ui.videos.VideosViewModel
import kotlinx.coroutines.launch

enum class BottomNavTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home),
    MUSIC("music", R.string.nav_music, Icons.Rounded.MusicNote),
    VIDEOS("videos", R.string.nav_videos, Icons.Rounded.PlayCircle),
    LIBRARY("library", R.string.nav_library, Icons.Rounded.LibraryMusic),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings)
}

private const val ROUTE_SEARCH = "search"

@Composable
fun MusicFlowAppRoot(
    container: AppContainer,
    isInPipMode: Boolean
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container))
    val musicViewModel: MusicViewModel = viewModel(factory = MusicViewModel.Factory(container))
    val videosViewModel: VideosViewModel = viewModel(factory = VideosViewModel.Factory(container))
    val libraryViewModel: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory(container))
    val searchViewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory(container))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container))

    val playbackState by container.playerController.playbackState.collectAsStateWithLifecycle()
    val favoriteIds by container.libraryRepository.favoriteIds.collectAsStateWithLifecycle(initialValue = emptySet())
    val playlists by container.libraryRepository.playlists.collectAsStateWithLifecycle(initialValue = emptyList())

    var isPlayerExpanded by remember { mutableStateOf(false) }
    var trackForPlaylist by remember { mutableStateOf<MediaTrack?>(null) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Pressing Back collapses the expanded player to the mini-player while native Media3 audio keeps playing!
    BackHandler(enabled = isPlayerExpanded) {
        isPlayerExpanded = false
    }

    fun navigateTab(route: String) {
        isPlayerExpanded = false
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openSearch() {
        isPlayerExpanded = false
        navController.navigate(ROUTE_SEARCH) { launchSingleTop = true }
    }

    fun playQueueAndOpen(tracks: List<MediaTrack>, startIndex: Int, forceVideo: Boolean?) {
        container.playerController.playQueue(tracks, startIndex, forceVideo)
        isPlayerExpanded = true
    }

    fun toggleFavorite(track: MediaTrack) {
        scope.launch { container.libraryRepository.toggleFavorite(track) }
    }

    trackForPlaylist?.let { target ->
        AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { trackForPlaylist = null },
            onSelectPlaylist = { pid -> scope.launch { container.libraryRepository.addToPlaylist(pid, target) } },
            onCreateAndAdd = { name ->
                scope.launch {
                    val id = container.libraryRepository.createPlaylist(name)
                    if (id > 0L) container.libraryRepository.addToPlaylist(id, target)
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                if (!isInPipMode && !isPlayerExpanded) {
                    Column {
                        if (playbackState.currentTrack != null) {
                            UnifiedMiniPlayerBar(
                                state = playbackState,
                                onExpand = { isPlayerExpanded = true },
                                onTogglePlayPause = { container.playerController.togglePlayPause() },
                                onStop = { container.playerController.stop() },
                                onNext = { container.playerController.skipNext() }
                            )
                        }
                        NavigationBar {
                            BottomNavTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = { navigateTab(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                                    label = { Text(stringResource(tab.labelRes)) }
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                NavHost(navController = navController, startDestination = BottomNavTab.HOME.route) {
                    composable(BottomNavTab.HOME.route) {
                        HomeScreen(
                            viewModel = homeViewModel,
                            currentPlayingId = playbackState.currentTrack?.id,
                            favoriteIds = favoriteIds,
                            onOpenSearch = ::openSearch,
                            onPlayQueue = ::playQueueAndOpen,
                            onToggleFavorite = ::toggleFavorite,
                            onAddToPlaylist = { trackForPlaylist = it }
                        )
                    }
                    composable(BottomNavTab.MUSIC.route) {
                        MusicScreen(
                            viewModel = musicViewModel,
                            currentPlayingId = playbackState.currentTrack?.id,
                            favoriteIds = favoriteIds,
                            onOpenSearch = ::openSearch,
                            onPlayQueue = ::playQueueAndOpen,
                            onToggleFavorite = ::toggleFavorite,
                            onAddToPlaylist = { trackForPlaylist = it }
                        )
                    }
                    composable(BottomNavTab.VIDEOS.route) {
                        VideosScreen(
                            viewModel = videosViewModel,
                            currentPlayingId = playbackState.currentTrack?.id,
                            favoriteIds = favoriteIds,
                            onOpenSearch = ::openSearch,
                            onPlayQueue = ::playQueueAndOpen,
                            onToggleFavorite = ::toggleFavorite,
                            onAddToPlaylist = { trackForPlaylist = it }
                        )
                    }
                    composable(BottomNavTab.LIBRARY.route) {
                        LibraryScreen(
                            viewModel = libraryViewModel,
                            currentPlayingId = playbackState.currentTrack?.id,
                            favoriteIds = favoriteIds,
                            onPlayQueue = ::playQueueAndOpen,
                            onToggleFavorite = ::toggleFavorite,
                            onAddToPlaylist = { trackForPlaylist = it }
                        )
                    }
                    composable(BottomNavTab.SETTINGS.route) {
                        SettingsScreen(viewModel = settingsViewModel)
                    }
                    composable(ROUTE_SEARCH) {
                        SearchScreen(
                            viewModel = searchViewModel,
                            currentPlayingId = playbackState.currentTrack?.id,
                            favoriteIds = favoriteIds,
                            onBack = { navController.popBackStack() },
                            onPlayQueue = ::playQueueAndOpen,
                            onToggleFavorite = ::toggleFavorite,
                            onAddToPlaylist = { trackForPlaylist = it }
                        )
                    }
                }
            }
        }

        // Expanded Native Player Sheet (collapsing cleanly keeps ExoPlayer playing in MusicPlaybackService!)
        if ((isPlayerExpanded || isInPipMode) && playbackState.currentTrack != null) {
            val currentId = playbackState.currentTrack?.id
            PlayerScreen(
                playbackState = playbackState,
                controller = container.playerController,
                isFavorite = currentId != null && currentId in favoriteIds,
                isInPipMode = isInPipMode,
                onCollapse = { isPlayerExpanded = false },
                onToggleFavorite = ::toggleFavorite,
                onAddToPlaylist = { trackForPlaylist = it }
            )
        }
    }
}
