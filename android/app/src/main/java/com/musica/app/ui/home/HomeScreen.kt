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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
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

    val speedDialSongs = remember<List<Song>>(uniqueRecentSongs, likedAsSongs) {
        (uniqueRecentSongs + likedAsSongs)
            .distinctBy { it.videoId }
            .take(6)
    }

    val dailyDiscoverSongs = remember<List<Song>>(uniqueRecentSongs, likedAsSongs) {
        (likedAsSongs + uniqueRecentSongs)
            .distinctBy { it.videoId }
            .take(10)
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
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // ==========================================
            // TOP BAR
            // ==========================================
            item {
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
            item {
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
                                    selectedMood = if (isSelected) null else mood
                                    navController.navigate(Screen.Explore.route)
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
                item {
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
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = featuredSongs,
                                key = { "hero_${it.videoId}" }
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
                // SPEED DIAL (3x2 COMPACT SQUARE GRID)
                // ==========================================
                if (speedDialSongs.isNotEmpty()) {
                    item {
                        Text(
                            text = "Speed dial",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        val rows = speedDialSongs.chunked(3)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { rowSongs ->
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
                    }
                }

                // ==========================================
                // LISTEN AGAIN (PLAYLISTS + LIKED MUSIC)
                // ==========================================
                item {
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
                        item(key = "liked_auto_playlist") {
                            LikedMusicAutoCard(
                                count = likedSongs.size,
                                onClick = { navController.navigate(Screen.LikedSongs.route) }
                            )
                        }

                        items(
                            items = playlists.sortedByDescending { it.createdAt },
                            key = { "home_pl_${it.id}" }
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

                        item(key = "create_pl_card") {
                            CreatePlaylistCard(
                                onClick = { showCreatePlaylistDialog = true }
                            )
                        }
                    }
                }

                // ==========================================
                // YOUR DAILY DISCOVER
                // ==========================================
                if (dailyDiscoverSongs.isNotEmpty()) {
                    item {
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

                        Spacer(modifier = Modifier.height(12.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            dailyDiscoverSongs.forEachIndexed { index, song ->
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
    val highResThumb = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 720)
    }
    var thumbModel by remember(highResThumb) { mutableStateOf<Any?>(highResThumb) }

    Box(
        modifier = Modifier
            .width(265.dp)
            .height(275.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = thumbModel,
            contentDescription = song.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(song.videoId)
                if (thumbModel != fallback) thumbModel = fallback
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
                text = song.artists.joinToString(", "),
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
    val highResThumb = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 420)
    }
    var thumbModel by remember(highResThumb) { mutableStateOf<Any?>(highResThumb) }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = thumbModel,
            contentDescription = song.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(song.videoId)
                if (thumbModel != fallback) thumbModel = fallback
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
    val highResThumb = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 300)
    }
    var thumbModel by remember(highResThumb) { mutableStateOf<Any?>(highResThumb) }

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
            model = thumbModel,
            contentDescription = song.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(song.videoId)
                if (thumbModel != fallback) thumbModel = fallback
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
                text = song.artists.joinToString(", "),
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