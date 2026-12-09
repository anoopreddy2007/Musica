package com.musica.app.ui.home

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.musica.app.data.local.PlaylistEntity
import com.musica.app.data.local.toSong
import com.musica.app.data.model.Song
import com.musica.app.navigation.Screen
import com.musica.app.ui.components.PlaylistCoverImage
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.player.PlaybackViewModel
import com.musica.app.util.ThumbnailUtils
import java.util.Calendar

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

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val uniqueRecentSongs = remember(history) {
        history
            .map { it.toSong() }
            .distinctBy { it.videoId }
    }

    val continueListeningSongs = remember(currentSong, uniqueRecentSongs) {
        val list = mutableListOf<Song>()
        if (currentSong != null) {
            list.add(currentSong!!)
        }
        uniqueRecentSongs.forEach { song ->
            if (list.none { it.videoId == song.videoId }) {
                list.add(song)
            }
        }
        list.take(6)
    }

    val isLibraryEmpty =
        history.isEmpty() && likedSongs.isEmpty() && playlists.isEmpty() && currentSong == null

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Musica",
                            color = Color.White,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = greeting,
                            color = Color.Gray,
                            fontSize = 14.sp
                        )
                    }

                    IconButton(
                        onClick = { navController.navigate(Screen.Search.route) }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = Color.White
                        )
                    }
                }
            }

            if (isLibraryEmpty) {
                item {
                    EmptyLibraryCard(
                        onSearchClick = {
                            navController.navigate(Screen.Search.route)
                        },
                        onExploreClick = {
                            navController.navigate(Screen.Explore.route)
                        }
                    )
                }
            } else {
                if (continueListeningSongs.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Continue listening",
                            action = "History",
                            onActionClick = {
                                navController.navigate(Screen.History.route)
                            }
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(
                                items = continueListeningSongs,
                                key = { it.videoId }
                            ) { song ->
                                ListeningCard(
                                    song = song,
                                    onClick = { playbackViewModel.playSong(song) }
                                )
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Your playlists",
                        action = "See all",
                        onActionClick = {
                            navController.navigate(Screen.Library.route)
                        }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(
                            items = playlists.sortedByDescending { it.createdAt },
                            key = { it.id }
                        ) { playlist ->
                            val playlistSongs by remember(playlist.id) {
                                libraryViewModel.getPlaylistSongs(playlist.id)
                            }.collectAsState(initial = emptyList())

                            val firstSong = remember(playlistSongs) {
                                playlistSongs.firstOrNull()?.toSong()
                            }

                            HomePlaylistCard(
                                playlist = playlist,
                                firstSong = firstSong,
                                onClick = {
                                    navController.navigate("playlist/${playlist.id}")
                                }
                            )
                        }

                        item {
                            CreatePlaylistCard(
                                onClick = { showCreatePlaylistDialog = true }
                            )
                        }
                    }
                }

                if (uniqueRecentSongs.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Recently played",
                            action = "See all",
                            onActionClick = {
                                navController.navigate(Screen.History.route)
                            }
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            uniqueRecentSongs.take(12).forEach { song ->
                                HomeSongRow(
                                    song = song,
                                    onClick = { playbackViewModel.playSong(song) }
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
                    onValueChange = {
                        if (it.length <= 80) newPlaylistName = it
                    },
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
private fun EmptyLibraryCard(
    onSearchClick: () -> Unit,
    onExploreClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF181818))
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
            color = Color.Gray,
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

@Composable
private fun SectionHeader(
    title: String,
    action: String,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = action,
            color = Color.LightGray,
            fontSize = 13.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable { onActionClick() }
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ListeningCard(
    song: Song,
    onClick: () -> Unit
) {
    val highResThumb = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 540)
    }
    var thumbModel by remember(highResThumb) { mutableStateOf<Any?>(highResThumb) }

    Column(
        modifier = Modifier
            .width(145.dp)
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = thumbModel,
            contentDescription = song.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(song.videoId)
                if (thumbModel != fallback) {
                    thumbModel = fallback
                }
            },
            modifier = Modifier
                .size(145.dp)
                .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = song.title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = song.artists.joinToString(", "),
            color = Color.Gray,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HomePlaylistCard(
    playlist: PlaylistEntity,
    firstSong: Song?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(145.dp)
            .clickable { onClick() }
    ) {
        PlaylistCoverImage(
            firstSong = firstSong,
            contentDescription = playlist.name,
            size = 145.dp,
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
    }
}

@Composable
private fun CreatePlaylistCard(
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(145.dp)
            .height(145.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF181818))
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
private fun HomeSongRow(
    song: Song,
    onClick: () -> Unit
) {
    val highResThumb = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 360)
    }
    var thumbModel by remember(highResThumb) { mutableStateOf<Any?>(highResThumb) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = thumbModel,
            contentDescription = song.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(song.videoId)
                if (thumbModel != fallback) {
                    thumbModel = fallback
                }
            },
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(7.dp)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = song.artists.joinToString(", "),
                color = Color.Gray,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}