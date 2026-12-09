package com.musica.app.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.musica.app.data.local.AppSettings
import com.musica.app.data.local.DatabaseProvider
import com.musica.app.data.repository.StatsRepository
import com.musica.app.ui.artist.AlbumScreen
import com.musica.app.ui.artist.ArtistScreen
import com.musica.app.ui.components.MiniPlayer
import com.musica.app.ui.explore.ExploreScreen
import com.musica.app.ui.history.HistoryScreen
import com.musica.app.ui.home.HomeScreen
import com.musica.app.ui.library.LibraryScreen
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.library.LibraryViewModelFactory
import com.musica.app.ui.library.LikedSongsScreen
import com.musica.app.ui.player.NowPlayingScreen
import com.musica.app.ui.player.PlaybackViewModel
import com.musica.app.ui.playlist.PlaylistScreen
import com.musica.app.ui.search.SearchScreen
import com.musica.app.ui.settings.SettingsScreen
import com.musica.app.ui.stats.StatsScreen
import com.musica.app.ui.stats.StatsViewModel
import com.musica.app.ui.stats.StatsViewModelFactory
import com.musica.app.ui.theme.DynamicAlbumColors
import com.musica.app.ui.theme.rememberDynamicAlbumColors
import com.musica.app.util.ThumbnailUtils

@Composable
fun MusicaNavigation(
    appSettings: AppSettings? = null,
    incomingVideoId: String? = null,
    onIncomingVideoConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val resolvedAppSettings = remember(appSettings) {
        appSettings ?: AppSettings(context)
    }

    // ==========================================
    // DATABASE & REPOSITORIES
    // ==========================================

    val database = remember {
        DatabaseProvider.getDatabase(context)
    }

    val libraryRepository = remember {
        com.musica.app.data.repository.LibraryRepository(
            database.likedSongDao(),
            database.historyDao(),
            database.playlistDao(),
            database.playlistSongDao()
        )
    }

    val libraryViewModel: LibraryViewModel = viewModel(
        factory = LibraryViewModelFactory(libraryRepository)
    )

    val statsRepository = remember {
        StatsRepository(
            historyDao = database.historyDao(),
            playlistDao = database.playlistDao(),
            playlistSongDao = database.playlistSongDao()
        )
    }

    val statsViewModel: StatsViewModel = viewModel(
        factory = StatsViewModelFactory(statsRepository)
    )

    // ==========================================
    // PLAYBACK VIEWMODEL & DYNAMIC SONG THEME
    // ==========================================

    val playbackViewModel: PlaybackViewModel = viewModel()

    val currentSong by playbackViewModel.currentSong.collectAsState()
    val isPlaying by playbackViewModel.isPlaying.collectAsState()
    val isPlaybackLoading by playbackViewModel.isLoading.collectAsState()

    val highResThumb = remember(currentSong?.videoId, currentSong?.thumbnail) {
        currentSong?.let {
            ThumbnailUtils.toHighRes(it.thumbnail, it.videoId, targetSizePx = 720)
        }
    }
    val rawAlbumColors = rememberDynamicAlbumColors(highResThumb ?: currentSong?.thumbnail)
    val animSpec = tween<Color>(durationMillis = 550)
    val albumTheme = DynamicAlbumColors(
        seed = animateColorAsState(rawAlbumColors.seed, animSpec, label = "nav_seed").value,
        gradientTop = animateColorAsState(rawAlbumColors.gradientTop, animSpec, label = "nav_top").value,
        gradientMid = animateColorAsState(rawAlbumColors.gradientMid, animSpec, label = "nav_mid").value,
        gradientBottom = animateColorAsState(rawAlbumColors.gradientBottom, animSpec, label = "nav_bot").value,
        surfaceContainer = animateColorAsState(rawAlbumColors.surfaceContainer, animSpec, label = "nav_surf").value,
        surfaceElevated = animateColorAsState(rawAlbumColors.surfaceElevated, animSpec, label = "nav_elev").value,
        accent = animateColorAsState(rawAlbumColors.accent, animSpec, label = "nav_acc").value,
        onAccent = animateColorAsState(rawAlbumColors.onAccent, animSpec, label = "nav_onAcc").value
    )

    LaunchedEffect(incomingVideoId) {
        if (!incomingVideoId.isNullOrBlank()) {
            playbackViewModel.playByVideoId(incomingVideoId)
            onIncomingVideoConsumed()
            navController.navigate(Screen.NowPlaying.route)
        }
    }

    // ==========================================
    // FLOATING BOTTOM NAVIGATION ITEMS
    // ==========================================

    val bottomScreens = listOf(
        Screen.Home,
        Screen.Search,
        Screen.Explore,
        Screen.Library
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isNowPlaying = currentDestination?.route == Screen.NowPlaying.route

    // ==========================================
    // SCAFFOLD WITH FLOATING CAPSULE DOCK
    // ==========================================

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (!isNowPlaying) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.35f to albumTheme.gradientBottom.copy(alpha = 0.85f),
                                1.0f to albumTheme.gradientBottom
                            )
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MiniPlayer(
                        song = currentSong,
                        isPlaying = isPlaying,
                        isLoading = isPlaybackLoading,
                        albumTheme = albumTheme,
                        onPrevious = { playbackViewModel.previousSong() },
                        onPlayPause = { playbackViewModel.togglePlayPause() },
                        onNext = { playbackViewModel.nextSong() },
                        onOpenPlayer = { navController.navigate(Screen.NowPlaying.route) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Floating Pill Dock (Home, Search, Explore, Library)
                        Row(
                            modifier = Modifier
                                .height(58.dp)
                                .shadow(16.dp, CircleShape)
                                .clip(CircleShape)
                                .background(albumTheme.surfaceContainer.copy(alpha = 0.94f))
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                    CircleShape
                                )
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            bottomScreens.forEach { screen ->
                                val selected = currentDestination
                                    ?.hierarchy
                                    ?.any { it.route == screen.route } == true

                                val icon = when (screen) {
                                    Screen.Home -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
                                    Screen.Search -> if (selected) Icons.Filled.Search else Icons.Outlined.Search
                                    Screen.Explore -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
                                    Screen.Library -> if (selected) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic
                                    else -> Icons.Filled.Home
                                }

                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) {
                                                albumTheme.accent.copy(alpha = 0.24f)
                                            } else {
                                                Color.Transparent
                                            }
                                        )
                                        .clickable {
                                            val startDestId = navController.graph.findStartDestination().id
                                            if (screen == Screen.Home) {
                                                // Always clear sub-screens (Stats, Settings, Playlist, Artist, Album) back to Home
                                                val popped = navController.popBackStack(
                                                    route = Screen.Home.route,
                                                    inclusive = false
                                                )
                                                if (!popped) {
                                                    navController.navigate(Screen.Home.route) {
                                                        popUpTo(startDestId) {
                                                            inclusive = false
                                                            saveState = false
                                                        }
                                                        launchSingleTop = true
                                                        restoreState = false
                                                    }
                                                }
                                            } else {
                                                navController.navigate(screen.route) {
                                                    popUpTo(startDestId) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = screen.title,
                                        tint = if (selected) albumTheme.accent else Color.White.copy(alpha = 0.72f),
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }
                        }

                        // Detached Right Circular Action Button ("..." -> Opens Now Playing / Settings)
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .shadow(16.dp, CircleShape)
                                .clip(CircleShape)
                                .background(albumTheme.accent.copy(alpha = 0.85f))
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                                    CircleShape
                                )
                                .clickable {
                                    if (currentSong != null) {
                                        navController.navigate(Screen.NowPlaying.route)
                                    } else {
                                        navController.navigate(Screen.Settings.route)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MoreHoriz,
                                contentDescription = "More",
                                tint = albumTheme.onAccent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to albumTheme.gradientTop,
                        0.45f to albumTheme.gradientMid,
                        1.0f to albumTheme.gradientBottom
                    )
                )
        ) {
            NavHost(
                navController = navController,
                startDestination = Screen.Home.route,
                modifier = Modifier.fillMaxSize()
            ) {
                composable(Screen.Home.route) {
                    HomeScreen(
                        navController = navController,
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel
                    )
                }

                composable(Screen.Explore.route) {
                    ExploreScreen(
                        navController = navController,
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel
                    )
                }

                composable(Screen.Search.route) {
                    SearchScreen(
                        navController = navController,
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel
                    )
                }

                composable(Screen.Library.route) {
                    LibraryScreen(
                        navController = navController,
                        libraryViewModel = libraryViewModel
                    )
                }

                composable(Screen.LikedSongs.route) {
                    LikedSongsScreen(
                        navController = navController,
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel
                    )
                }

                composable(Screen.History.route) {
                    HistoryScreen(
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel,
                        navController = navController
                    )
                }

                composable(Screen.Stats.route) {
                    StatsScreen(
                        viewModel = statsViewModel,
                        playbackViewModel = playbackViewModel,
                        navController = navController
                    )
                }

                composable(
                    route = Screen.Playlist.route,
                    arguments = listOf(
                        navArgument("playlistId") { type = NavType.LongType }
                    )
                ) { backStackEntry ->
                    val playlistId = backStackEntry.arguments?.getLong("playlistId") ?: 0L
                    PlaylistScreen(
                        playlistId = playlistId,
                        navController = navController,
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel
                    )
                }

                composable(
                    route = Screen.Artist.route,
                    arguments = listOf(
                        navArgument("channelId") { type = NavType.StringType },
                        navArgument("name") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { backStackEntry ->
                    val channelId = backStackEntry.arguments?.getString("channelId").orEmpty()
                    val name = backStackEntry.arguments?.getString("name").orEmpty()

                    ArtistScreen(
                        channelId = channelId,
                        artistNameHint = name,
                        navController = navController,
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel
                    )
                }

                composable(
                    route = Screen.Album.route,
                    arguments = listOf(
                        navArgument("playlistId") { type = NavType.StringType },
                        navArgument("title") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                        navArgument("artist") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { backStackEntry ->
                    val playlistId = backStackEntry.arguments?.getString("playlistId").orEmpty()
                    val title = backStackEntry.arguments?.getString("title").orEmpty()
                    val artist = backStackEntry.arguments?.getString("artist").orEmpty()

                    AlbumScreen(
                        playlistId = playlistId,
                        titleHint = title,
                        artistHint = artist,
                        navController = navController,
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel
                    )
                }

                composable(Screen.NowPlaying.route) {
                    NowPlayingScreen(
                        playbackViewModel = playbackViewModel,
                        libraryViewModel = libraryViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Screen.Settings.route) {
                    SettingsScreen(
                        navController = navController,
                        appSettings = resolvedAppSettings,
                        libraryViewModel = libraryViewModel
                    )
                }
            }
        }
    }
}