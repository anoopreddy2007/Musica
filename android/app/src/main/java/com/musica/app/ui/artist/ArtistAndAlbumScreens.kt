package com.musica.app.ui.artist

import android.widget.Toast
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.musica.app.data.extractor.ArtistAlbumExtractor
import com.musica.app.data.model.AlbumDetail
import com.musica.app.data.model.AlbumResult
import com.musica.app.data.model.ArtistProfile
import com.musica.app.data.model.Song
import com.musica.app.navigation.Screen
import com.musica.app.ui.components.PlaylistPickerDialog
import com.musica.app.ui.components.SongRowItem
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.player.PlaybackViewModel
import kotlinx.coroutines.launch

// =====================================================
// ARTIST SCREEN
// =====================================================

@Composable
fun ArtistScreen(
    channelId: String,
    artistNameHint: String,
    navController: NavController,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel
) {
    var profile by remember { mutableStateOf<ArtistProfile?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }

    val currentSong by playbackViewModel.currentSong.collectAsState()
    val isPlaying by playbackViewModel.isPlaying.collectAsState()
    val isPlaybackLoading by playbackViewModel.isLoading.collectAsState()

    LaunchedEffect(channelId) {
        isLoading = true
        profile = ArtistAlbumExtractor.fetchArtistProfile(channelId, artistNameHint)
        isLoading = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
            return@Box
        }

        val artist = profile
        if (artist == null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Could not load artist",
                    color = Color.Gray,
                    fontSize = 16.sp
                )
            }
            return@Box
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp)
        ) {
            // 1. CIRCULAR ARTIST PHOTO + NAME HEADER
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    }

                    if (!artist.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = artist.avatarUrl,
                            contentDescription = artist.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(156.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(156.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF202020)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.Gray,
                                modifier = Modifier.size(68.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = artist.name,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 2. TOP 5 SONGS
            if (artist.topSongs.isNotEmpty()) {
                item {
                    SectionHeading("Top 5 Songs")
                }

                itemsIndexed(
                    items = artist.topSongs,
                    key = { index, song -> "top_${song.videoId}_$index" }
                ) { _, song ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        SongRowItem(
                            song = song,
                            libraryViewModel = libraryViewModel,
                            playbackViewModel = playbackViewModel,
                            isCurrentSong = currentSong?.videoId == song.videoId,
                            isPlaying = isPlaying,
                            isPlaybackLoading = isPlaybackLoading,
                            onAddToPlaylist = { playlistPickerSong = it }
                        )
                    }
                }
            }

            // 3. ALBUMS
            if (artist.albums.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeading("Albums")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(artist.albums, key = { it.playlistId }) { album ->
                            ArtistAlbumCard(
                                album = album,
                                onClick = {
                                    navController.navigate(
                                        Screen.Album.createRoute(
                                            playlistId = album.playlistId,
                                            title = album.title,
                                            artist = album.artistName.ifBlank { artist.name }
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // 4. ALL SONGS
            if (artist.allSongs.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeading("All Songs")
                }

                itemsIndexed(
                    items = artist.allSongs,
                    key = { index, song -> "all_${song.videoId}_$index" }
                ) { _, song ->
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        SongRowItem(
                            song = song,
                            libraryViewModel = libraryViewModel,
                            playbackViewModel = playbackViewModel,
                            isCurrentSong = currentSong?.videoId == song.videoId,
                            isPlaying = isPlaying,
                            isPlaybackLoading = isPlaybackLoading,
                            onAddToPlaylist = { playlistPickerSong = it }
                        )
                    }
                }
            }
        }
    }

    playlistPickerSong?.let { songToAdd ->
        PlaylistPickerDialog(
            song = songToAdd,
            libraryViewModel = libraryViewModel,
            onDismiss = { playlistPickerSong = null }
        )
    }
}

// =====================================================
// ALBUM SCREEN
// =====================================================

@Composable
fun AlbumScreen(
    playlistId: String,
    titleHint: String,
    artistHint: String,
    navController: NavController,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var album by remember { mutableStateOf<AlbumDetail?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }

    val currentSong by playbackViewModel.currentSong.collectAsState()
    val isPlaying by playbackViewModel.isPlaying.collectAsState()
    val isPlaybackLoading by playbackViewModel.isLoading.collectAsState()

    LaunchedEffect(playlistId) {
        isLoading = true
        album = ArtistAlbumExtractor.fetchAlbumDetail(
            playlistId = playlistId,
            fallbackTitle = titleHint,
            fallbackArtist = artistHint
        )
        isLoading = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center)
            )
            return@Box
        }

        val detail = album
        if (detail == null) {
            Text(
                text = "Could not load album",
                color = Color.Gray,
                modifier = Modifier.align(Alignment.Center)
            )
            return@Box
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 140.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    }

                    if (!detail.thumbnailUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = detail.thumbnailUrl,
                            contentDescription = detail.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(190.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(190.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1E1E1E)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Album,
                                contentDescription = null,
                                tint = Color.Gray,
                                modifier = Modifier.size(72.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = detail.title,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )

                    if (detail.artistName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = detail.artistName,
                            color = Color.LightGray,
                            fontSize = 14.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.White)
                                .clickable(enabled = detail.songs.isNotEmpty()) {
                                    playbackViewModel.playSongs(detail.songs, shuffle = false)
                                    navController.navigate(Screen.NowPlaying.route)
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Play album",
                                tint = Color.Black
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Play",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        IconButton(
                            onClick = {
                                if (detail.songs.isNotEmpty()) {
                                    playbackViewModel.playSongs(detail.songs, shuffle = true)
                                    navController.navigate(Screen.NowPlaying.route)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = "Shuffle album",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = {
                                if (detail.songs.isNotEmpty()) {
                                    scope.launch {
                                        val summary = libraryViewModel.importCsvAsNewPlaylist(
                                            playlistName = detail.title.take(80),
                                            songs = detail.songs,
                                            failedRows = 0
                                        )
                                        Toast.makeText(
                                            context,
                                            "Saved \"${detail.title}\" (${summary.added} songs) to Library",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlaylistAdd,
                                contentDescription = "Save album as playlist",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = detail.songs,
                key = { index, song -> "${song.videoId}_$index" }
            ) { _, song ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    SongRowItem(
                        song = song,
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel,
                        isCurrentSong = currentSong?.videoId == song.videoId,
                        isPlaying = isPlaying,
                        isPlaybackLoading = isPlaybackLoading,
                        onAddToPlaylist = { playlistPickerSong = it }
                    )
                }
            }
        }
    }

    playlistPickerSong?.let { songToAdd ->
        PlaylistPickerDialog(
            song = songToAdd,
            libraryViewModel = libraryViewModel,
            onDismiss = { playlistPickerSong = null }
        )
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        text = title,
        color = Color.White,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun ArtistAlbumCard(
    album: AlbumResult,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = album.thumbnailUrl,
            contentDescription = album.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(142.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1E1E1E))
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = album.title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.artistName,
            color = Color.Gray,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}