package com.musica.app.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.musica.app.data.local.LikedSongEntity
import com.musica.app.data.local.PlaylistEntity
import com.musica.app.data.local.toSong
import com.musica.app.data.model.Song
import com.musica.app.navigation.Screen
import com.musica.app.ui.components.PlaylistCoverImage
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.player.PlaybackViewModel
import com.musica.app.util.ThumbnailUtils

private val homeMoodChips = listOf(
    "Work out",
    "Relax",
    "Commute",
    "Energise",
    "Chill",
    "Focus"
)

private fun LikedSongEntity.toDomainSong(): Song {
    return Song(
        videoId = videoId,
        title = title,
        artists = if (artists.isBlank()) {
            emptyList()
        } else {
            artists.split(",").map { it.trim() }.filter { it.isNotBlank() }
        },
        album = album,
        duration = duration,
        thumbnail = thumbnail
    )
}

@Composable
fun HomeScreen(
    navController: NavController,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel
) {
    val history by libraryViewModel.history.collectAsState()
    val likedSongs by libraryViewModel.likedSongs.collectAsState()
    val playlists by libraryViewModel.playlists.collectAsState()
    val currentSong by playbackViewModel.currentSong.collectAsState()

    var selectedMood by remember { mutableStateOf<String?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val uniqueRecentSongs = remember<List<Song>>(history) {
        history
            .map { it.toSong() }
            .distinctBy { it.videoId }
    }

    val likedAsSongs = remember<List<Song>>(likedSongs) {
        likedSongs.map { it.toDomainSong() }
    }

    val featuredSongs = remember<List<Song>>(currentSong, uniqueRecentSongs, likedAsSongs) {
        val list = mutableListOf<Song>()
        currentSong?.let { list.add(it) }
        uniqueRecentSongs.forEach { song ->
            if (list.none { it.videoId == song.videoId }) list.add(song)
        }
        likedAsSongs.forEach { song ->
            if (list.none { it.videoId == song.videoId }) list.add(song)
        }
        list.take(8)
    }

    val speedDialRows = remember<List<List<Song>>>(uniqueRecentSongs, likedAsSongs) {
        (uniqueRecentSongs + likedAsSongs)
            .distinctBy { it.videoId }
            .take(6)
            .chunked(3)
    }

    val dailyDiscoverSongs = remember<List<Song>>(uniqueRecentSongs, likedAsSongs) {
        (likedAsSongs + uniqueRecentSongs)
            .distinctBy { it.videoId }
            .take(10)
    }

    val sortedPlaylists = remember(playlists) {
        playlists.sortedByDescending { it.createdAt }
    }

    val isLibraryEmpty =
        history.isEmpty() && likedSongs.isEmpty() && playlists.isEmpty() && currentSong == null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 165.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ==========================================
            // TOP BAR
            // ==========================================
            item(key = "home_top_bar", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Musica",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { navController.navigate(Screen.History.route) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "History",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }

                        IconButton(
                            onClick = { navController.navigate(Screen.Stats.route) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.QueryStats,
                                contentDescription = "Stats",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }

                        IconButton(
                            onClick = { navController.navigate(Screen.Settings.route) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(
                                        BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // ==========================================
            // MOOD CHIPS ROW
            // ==========================================
            item(key = "home_mood_chips", contentType = "chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    homeMoodChips.forEach { mood ->
                        val isSelected = selectedMood == mood
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) {
                                        Color.White.copy(alpha = 0.24f)
                                    } else {
                                        Color.White.copy(alpha = 0.08f)
                                    }
                                )
                                .border(
                                    BorderStroke(
                                        1.dp,
                                        if (isSelected) Color.White.copy(alpha = 0.4f)
                                        else Color.White.copy(alpha = 0.10f)
                                    ),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedMood = mood
                                    navController.currentBackStackEntry
                                        ?.savedStateHandle
                                        ?.set("initial_genre", mood)
                                    navController.navigate(Screen.Explore.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = mood,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (isLibraryEmpty) {
                item(key = "home_empty_card", contentType = "empty") {
                    EmptyLibraryCard(
                        onSearchClick = { navController.navigate(Screen.Search.route) },
                        onExploreClick = { navController.navigate(Screen.Explore.route) }
                    )
                }
            } else {
                // ==========================================
                // FEATURED HERO CAROUSEL
                // ==========================================
                if (featuredSongs.isNotEmpty()) {
                    item(key = "home_hero_carousel", contentType = "carousel") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = featuredSongs,
                                key = { "hero_${it.videoId}" },
                                contentType = { "hero_card" }
                            ) { song ->
                                FeaturedHeroCard(
                                    song = song,
                                    onClick = { playbackViewModel.playSong(song) }
                                )
                            }
                        }
                    }
                }

                // ==========================================
                // SPEED DIAL (3x2 VIRTUALIZED GRID)
                // ==========================================
                if (speedDialRows.isNotEmpty()) {
                    item(key = "speed_dial_header", contentType = "section_header") {
                        Text(
                            text = "Speed dial",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    itemsIndexed(
                        items = speedDialRows,
                        key = { index, row -> "speed_row_${index}_${row.firstOrNull()?.videoId}" },
                        contentType = { _, _ -> "speed_dial_row" }
                    ) { _, rowSongs ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowSongs.forEach { song ->
                                SpeedDialTile(
                                    song = song,
                                    modifier = Modifier.weight(1f),
                                    onClick = { playbackViewModel.playSong(song) }
                                )
                            }
                            repeat(3 - rowSongs.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // ==========================================
                // LISTEN AGAIN (PLAYLISTS + LIKED MUSIC)
                // ==========================================
                item(key = "listen_again_section", contentType = "carousel") {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "YOUR LIBRARY",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "Listen again",
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            TextButton(
                                onClick = { navController.navigate(Screen.Library.route) }
                            ) {
                                Text(
                                    text = "See all",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 13.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item(key = "liked_auto_playlist", contentType = "playlist_card") {
                                LikedMusicAutoCard(
                                    count = likedSongs.size,
                                    onClick = { navController.navigate(Screen.LikedSongs.route) }
                                )
                            }

                            items(
                                items = sortedPlaylists,
                                key = { "home_pl_${it.id}" },
                                contentType = { "playlist_card" }
                            ) { playlist ->
                                val playlistSongs by remember(playlist.id) {
                                    libraryViewModel.getPlaylistSongs(playlist.id)
                                }.collectAsState(initial = emptyList())

                                val firstSong = remember(playlistSongs) {
                                    playlistSongs.firstOrNull()?.toSong()
                                }

                                HomePlaylistCard(
                                    playlist = playlist,
                                    songCount = playlistSongs.size,
                                    firstSong = firstSong,
                                    onClick = {
                                        navController.navigate("playlist/${playlist.id}")
                                    }
                                )
                            }

                            item(key = "create_pl_card", contentType = "playlist_card") {
                                CreatePlaylistCard(
                                    onClick = { showCreatePlaylistDialog = true }
                                )
                            }
                        }
                    }
                }

                // ==========================================
                // YOUR DAILY DISCOVER (VIRTUALIZED ITEMS)
                // ==========================================
                if (dailyDiscoverSongs.isNotEmpty()) {
                    item(key = "daily_discover_header", contentType = "section_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Your daily discover",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .border(
                                        BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                        CircleShape
                                    )
                                    .clickable {
                                        playbackViewModel.playSongs(
                                            dailyDiscoverSongs,
                                            shuffle = false
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Play all",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    itemsIndexed(
                        items = dailyDiscoverSongs,
                        key = { _, song -> "discover_${song.videoId}" },
                        contentType = { _, _ -> "discover_song_card" }
                    ) { index, song ->
                        DiscoverSongCard(
                            song = song,
                            onClick = {
                                playbackViewModel.playSongs(
                                    dailyDiscoverSongs.drop(index),
                                    shuffle = false
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("Create playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { if (it.length <= 80) newPlaylistName = it },
                    label = { Text("Playlist name (1–80 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newPlaylistName.trim().isNotEmpty(),
                    onClick = {
                        libraryViewModel.createPlaylist(newPlaylistName.trim())
                        newPlaylistName = ""
                        showCreatePlaylistDialog = false
                    }
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FeaturedHeroCard(
    song: Song,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val widthPx = with(LocalDensity.current) { 265.dp.roundToPx() }
    val heightPx = with(LocalDensity.current) { 275.dp.roundToPx() }

    val primaryUrl = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 540)
    }
    var activeUrl by remember(primaryUrl) { mutableStateOf(primaryUrl) }

    val imageRequest = remember(activeUrl, widthPx, heightPx) {
        ImageRequest.Builder(context)
            .data(activeUrl)
            .size(widthPx, heightPx)
            .crossfade(false)
            .allowHardware(true)
            .build()
    }

    val artistText = remember(song.artists) { song.artists.joinToString(", ") }

    Box(
        modifier = Modifier
            .width(265.dp)
            .height(275.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = song.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(song.videoId)
                if (activeUrl != fallback) activeUrl = fallback
            },
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.85f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(14.dp)
        ) {
            Text(
                text = song.title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = artistText,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpeedDialTile(
    song: Song,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val tilePx = with(LocalDensity.current) { 120.dp.roundToPx() }

    val primaryUrl = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 280)
    }
    var activeUrl by remember(primaryUrl) { mutableStateOf(primaryUrl) }

    val imageRequest = remember(activeUrl, tilePx) {
        ImageRequest.Builder(context)
            .data(activeUrl)
            .size(tilePx, tilePx)
            .crossfade(false)
            .allowHardware(true)
            .build()
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = song.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(song.videoId)
                if (activeUrl != fallback) activeUrl = fallback
            },
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.45f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.86f)
                    )
                )
        )

        Text(
            text = song.title,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
        )
    }
}

@Composable
private fun LikedMusicAutoCard(
    count: Int,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(148.dp)
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(148.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF7B61FF),
                            Color(0xFFE056FD)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = "Liked music",
                tint = Color.White,
                modifier = Modifier.size(56.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Liked music",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = if (count == 1) "1 track" else "$count tracks",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun HomePlaylistCard(
    playlist: PlaylistEntity,
    songCount: Int,
    firstSong: Song?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(148.dp)
            .clickable { onClick() }
    ) {
        PlaylistCoverImage(
            firstSong = firstSong,
            contentDescription = playlist.name,
            size = 148.dp,
            cornerRadius = 14.dp,
            iconSize = 44.dp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = playlist.name,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = if (songCount == 1) "1 track" else "$songCount tracks",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp
        )
    }
}

@Composable
private fun CreatePlaylistCard(
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(148.dp)
            .height(148.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = "Create playlist",
            tint = Color.White,
            modifier = Modifier.size(34.dp)
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Create playlist",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun DiscoverSongCard(
    song: Song,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val thumbPx = with(LocalDensity.current) { 50.dp.roundToPx() }

    val primaryUrl = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 240)
    }
    var activeUrl by remember(primaryUrl) { mutableStateOf(primaryUrl) }

    val imageRequest = remember(activeUrl, thumbPx) {
        ImageRequest.Builder(context)
            .data(activeUrl)
            .size(thumbPx, thumbPx)
            .crossfade(false)
            .allowHardware(true)
            .build()
    }

    val artistText = remember(song.artists) { song.artists.joinToString(", ") }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable { onClick() }
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = song.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(song.videoId)
                if (activeUrl != fallback) activeUrl = fallback
            },
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = artistText,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.Default.PlayArrow,
            contentDescription = "Play",
            tint = Color.White.copy(alpha = 0.78f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun EmptyLibraryCard(
    onSearchClick: () -> Unit,
    onExploreClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Your library is empty",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Search for your favorite songs or explore trending music to get started.",
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onSearchClick) {
                Text("Search Music")
            }
            OutlinedButton(onClick = onExploreClick) {
                Text("Explore", color = Color.White)
            }
        }
    }
}