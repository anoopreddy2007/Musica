package com.musica.app.navigation

import android.net.Uri

sealed class Screen(
    val route: String,
    val title: String
) {
    data object Home : Screen(
        route = "home",
        title = "Home"
    )

    data object NowPlaying : Screen(
        route = "now_playing",
        title = "Now Playing"
    )

    data object Explore : Screen(
        route = "explore",
        title = "Explore"
    )

    data object Search : Screen(
        route = "search",
        title = "Search"
    )

    data object Library : Screen(
        route = "library",
        title = "Library"
    )

    data object LikedSongs : Screen(
        route = "liked_songs",
        title = "Liked Songs"
    )

    data object History : Screen(
        route = "history",
        title = "History"
    )

    data object Stats : Screen(
        route = "stats",
        title = "Stats"
    )

    data object Playlist : Screen(
        route = "playlist/{playlistId}",
        title = "Playlist"
    )

    data object Artist : Screen(
        route = "artist/{channelId}?name={name}",
        title = "Artist"
    ) {
        fun createRoute(channelId: String, name: String): String {
            return "artist/${Uri.encode(channelId)}?name=${Uri.encode(name)}"
        }
    }

    data object Album : Screen(
        route = "album/{playlistId}?title={title}&artist={artist}",
        title = "Album"
    ) {
        fun createRoute(playlistId: String, title: String, artist: String): String {
            return "album/${Uri.encode(playlistId)}?title=${Uri.encode(title)}&artist=${Uri.encode(artist)}"
        }
    }

    data object Settings : Screen(
        route = "settings",
        title = "Settings"
    )

    data object Downloads : Screen(
        route = "downloads",
        title = "Downloads"
    )
}