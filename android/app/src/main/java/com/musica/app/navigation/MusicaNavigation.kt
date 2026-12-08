package com.musica.app.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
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
import com.musica.app.ui.home.HomeScreen
import com.musica.app.ui.history.HistoryScreen
import com.musica.app.ui.library.LibraryScreen
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.library.LibraryViewModelFactory
import com.musica.app.ui.library.LikedSongsScreen
import com.musica.app.ui.playlist.PlaylistScreen
import com.musica.app.ui.player.NowPlayingScreen
import com.musica.app.ui.player.PlaybackViewModel
import com.musica.app.ui.search.SearchScreen
import com.musica.app.ui.settings.SettingsScreen
import com.musica.app.ui.stats.StatsScreen
import com.musica.app.ui.stats.StatsViewModel
import com.musica.app.ui.stats.StatsViewModelFactory


@Composable
fun MusicaNavigation(
    appSettings: AppSettings? = null,
    incomingVideoId: String? = null,
    onIncomingVideoConsumed: () -> Unit = {}
) {

    val navController =
        rememberNavController()

    val context =
        LocalContext.current

    val resolvedAppSettings =
        remember(appSettings) {
            appSettings ?: AppSettings(context)
        }


    // ==========================================
    // DATABASE
    // ==========================================

    val database =
        remember {
            DatabaseProvider.getDatabase(
                context
            )
        }


    // ==========================================
    // LIBRARY REPOSITORY
    // ==========================================

    val libraryRepository =
        remember {

            com.musica.app.data.repository.LibraryRepository(

                database.likedSongDao(),

                database.historyDao(),

                database.playlistDao(),

                database.playlistSongDao()
            )
        }


    // ==========================================
    // LIBRARY VIEWMODEL
    // ==========================================

    val libraryViewModel: LibraryViewModel =
        viewModel(
            factory =
                LibraryViewModelFactory(
                    libraryRepository
                )
        )


    // ==========================================
    // STATS / TOP 50
    // ==========================================

    val statsRepository =
        remember {

            StatsRepository(
                historyDao = database.historyDao(),
                playlistDao = database.playlistDao(),
                playlistSongDao = database.playlistSongDao()
            )
        }


    val statsViewModel: StatsViewModel =
        viewModel(
            factory =
                StatsViewModelFactory(
                    statsRepository
                )
        )

    // ==========================================
    // PLAYBACK VIEWMODEL (SHARED)
    // ==========================================

    val playbackViewModel: PlaybackViewModel =
        viewModel()

    val currentSong by playbackViewModel.currentSong.collectAsState()
    val isPlaying by playbackViewModel.isPlaying.collectAsState()
    val isPlaybackLoading by playbackViewModel.isLoading.collectAsState()

    LaunchedEffect(incomingVideoId) {
        if (!incomingVideoId.isNullOrBlank()) {
            playbackViewModel.playByVideoId(incomingVideoId)
            onIncomingVideoConsumed()
            navController.navigate(Screen.NowPlaying.route)
        }
    }


    // ==========================================
    // BOTTOM NAVIGATION
    // ==========================================

    val bottomScreens =
        listOf(
            Screen.Home,
            Screen.Explore,
            Screen.Search,
            Screen.Library
        )

    val navBackStackEntry by
        navController
            .currentBackStackEntryAsState()

    val currentDestination =
        navBackStackEntry?.destination


    // ==========================================
    // SCAFFOLD
    // ==========================================

    Scaffold(

        bottomBar = {

            if (currentDestination?.route != Screen.NowPlaying.route) {

                Column {

                    MiniPlayer(
                        song = currentSong,
                        isPlaying = isPlaying,
                        isLoading = isPlaybackLoading,
                        onPlayPause = {
                            playbackViewModel.togglePlayPause()
                        },
                        onNext = {
                            playbackViewModel.nextSong()
                        },
                        onOpenPlayer = {
                            navController.navigate(
                                Screen.NowPlaying.route
                            )
                        },
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 6.dp
                        )
                    )

                    NavigationBar {

                        bottomScreens.forEach { screen ->

                            val icon =
                                when (screen) {

                                    Screen.Home ->
                                        Icons.Default.Home

                                    Screen.Explore ->
                                        Icons.Default.Search

                                    Screen.Search ->
                                        Icons.Default.Search

                                    Screen.Library ->
                                        Icons.Default.LibraryMusic

                                    else ->
                                        Icons.Default.Home
                                }


                            NavigationBarItem(

                                selected =
                                    currentDestination
                                        ?.hierarchy
                                        ?.any {
                                            it.route ==
                                                screen.route
                                        } == true,


                                onClick = {

                                    navController.navigate(
                                        screen.route
                                    ) {

                                        popUpTo(
                                            navController.graph
                                                .startDestinationId
                                        ) {

                                            saveState =
                                                true
                                        }

                                        launchSingleTop =
                                            true

                                        restoreState =
                                            true
                                    }
                                },


                                icon = {

                                    Icon(

                                        imageVector =
                                            icon,

                                        contentDescription =
                                            screen.title
                                    )
                                },


                                label = {

                                    Text(
                                        text =
                                            screen.title
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

    ) { innerPadding ->


        // ==========================================
        // NAVIGATION HOST
        // ==========================================

        NavHost(

            navController =
                navController,

            startDestination =
                Screen.Home.route,

            modifier =
                Modifier.padding(
                    innerPadding
                )

        ) {


            // ======================================
            // HOME
            // ======================================

            composable(
                Screen.Home.route
            ) {

                HomeScreen(
                    navController = navController,
                    libraryViewModel = libraryViewModel,
                    playbackViewModel = playbackViewModel
                )
            }


            // ======================================
            // EXPLORE
            // ======================================

            composable(
                Screen.Explore.route
            ) {

                ExploreScreen(
                    navController = navController,
                    libraryViewModel = libraryViewModel,
                    playbackViewModel = playbackViewModel
                )
            }


            // ======================================
            // SEARCH
            // ======================================

            composable(
                Screen.Search.route
            ) {

                SearchScreen(
                    navController = navController,
                    libraryViewModel = libraryViewModel,
                    playbackViewModel = playbackViewModel
                )
            }


            // ======================================
            // LIBRARY
            // ======================================

            composable(
                Screen.Library.route
            ) {

                LibraryScreen(
                    navController = navController,
                    libraryViewModel = libraryViewModel
                )
            }


            // ======================================
            // LIKED SONGS
            // ======================================

            composable(
                Screen.LikedSongs.route
            ) {

                LikedSongsScreen(
                    navController = navController,
                    libraryViewModel = libraryViewModel,
                    playbackViewModel = playbackViewModel
                )
            }


            // ======================================
            // HISTORY
            // ======================================

            composable(
                Screen.History.route
            ) {

                HistoryScreen(

                    libraryViewModel =
                        libraryViewModel,

                    playbackViewModel =
                        playbackViewModel,

                    navController =
                        navController
                )
            }


            // ======================================
            // STATS / TOP 50
            // ======================================

            composable(
                Screen.Stats.route
            ) {

                StatsScreen(

                    viewModel =
                        statsViewModel,

                    playbackViewModel =
                        playbackViewModel,

                    navController =
                        navController
                )
            }


            // ======================================
            // PLAYLIST DETAIL
            // ======================================

            composable(

                route =
                    Screen.Playlist.route,

                arguments =
                    listOf(

                        navArgument(
                            "playlistId"
                        ) {

                            type =
                                NavType.LongType
                        }
                    )

            ) { backStackEntry ->


                val playlistId =
                    backStackEntry
                        .arguments
                        ?.getLong(
                            "playlistId"
                        )
                        ?: 0L


                PlaylistScreen(

                    playlistId =
                        playlistId,

                    navController =
                        navController,

                    libraryViewModel =
                        libraryViewModel,

                    playbackViewModel =
                        playbackViewModel
                )
            }


            // ======================================
            // ARTIST DETAIL
            // ======================================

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


            // ======================================
            // ALBUM DETAIL
            // ======================================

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


            // ======================================
            // NOW PLAYING
            // ======================================

            composable(
                Screen.NowPlaying.route
            ) {

                NowPlayingScreen(

                    playbackViewModel =
                        playbackViewModel,

                    libraryViewModel =
                        libraryViewModel,

                    onBack = {

                        navController
                            .popBackStack()
                    }
                )
            }


            // ======================================
            // SETTINGS
            // ======================================

            composable(
                Screen.Settings.route
            ) {

                SettingsScreen(
                    navController = navController,
                    appSettings = resolvedAppSettings,
                    libraryViewModel = libraryViewModel
                )
            }
        }
    }
}