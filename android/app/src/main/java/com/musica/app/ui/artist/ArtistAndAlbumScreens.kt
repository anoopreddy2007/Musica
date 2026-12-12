package com.musica.app.ui.artist

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.musica.app.ui.theme.DynamicAlbumColors
import com.musica.app.ui.theme.rememberDynamicAlbumColors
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
    var retryTrigger by remember { mutableIntStateOf(0) }
    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }

    val currentSong by playbackViewModel.currentSong.collectAsState()
    val isPlaying by playbackViewModel.isPlaying.collectAsState()
    val isPlaybackLoading by playbackViewModel.isLoading.collectAsState()

    LaunchedEffect(channelId, retryTrigger) {
        isLoading = true
        profile = ArtistAlbumExtractor.fetchArtistProfile(channelId, artistNameHint)
        isLoading = false
    }

    val rawTheme = rememberDynamicAlbumColors(imageUrl = profile?.avatarUrl)
    val animSpec = tween<Color>(durationMillis = 500)
    val theme = DynamicAlbumColors(
        seed = animateColorAsState(rawTheme.seed, animSpec, label = "art_seed").value,
        gradientTop = animateColorAsState(rawTheme.gradientTop, animSpec, label = "art_top").value,
        gradientMid = animateColorAsState(rawTheme.gradientMid, animSpec, label = "art_mid").value,
        gradientBottom = animateColorAsState(rawTheme.gradientBottom, animSpec, label = "art_bot").value,
        surfaceContainer = animateColorAsState(rawTheme.surfaceContainer, animSpec, label = "art_surf").value,
        surfaceElevated = animateColorAsState(rawTheme.surfaceElevated, animSpec, label = "art_elev").value,
        accent = animateColorAsState(rawTheme.accent, animSpec, label = "art_acc").value,
        onAccent = animateColorAsState(rawTheme.onAccent, animSpec, label = "art_onAcc").value
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to theme.gradientTop,
                    0.45f to theme.gradientMid,
                    1.0f to theme.gradientBottom
                )
            )
            .statusBarsPadding()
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
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Could not load artist",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Check your connection and try again.",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { navController.popBackStack() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Go Back")
                    }
                    Button(
                        onClick = { retryTrigger++ },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                }
            }
            return@Box
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 165.dp)
        ) {
            // 1. HERO ARTIST HEADER
            item(key = "artist_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.35f))
                                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)), CircleShape)
                                .clickable { navController.popBackStack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .size(168.dp)
                            .shadow(18.dp, CircleShape)
                            .clip(CircleShape)
                            .border(BorderStroke(2.dp, Color.White.copy(alpha = 0.18f)), CircleShape)
                            .background(theme.surfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!artist.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = artist.avatarUrl,
                                contentDescription = artist.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(72.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = artist.name,
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = buildString {
                            append("Artist")
                            if (artist.allSongs.isNotEmpty()) append(" • ${artist.allSongs.size} tracks")
                            if (artist.albums.isNotEmpty()) append(" • ${artist.albums.size} albums")
                        },
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 13.sp
                    )

                    if (artist.allSongs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable {
                                        playbackViewModel.playSongs(artist.allSongs, shuffle = false)
                                        navController.navigate(Screen.NowPlaying.route)
                                    }
                                    .padding(horizontal = 24.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play artist",
                                    tint = Color.Black,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Play",
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(theme.surfaceElevated.copy(alpha = 0.85f))
                                    .border(
                                        BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                        CircleShape
                                    )
                                    .clickable {
                                        playbackViewModel.playSongs(artist.allSongs, shuffle = true)
                                        navController.navigate(Screen.NowPlaying.route)
                                    }
                                    .padding(horizontal = 20.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shuffle,
                                    contentDescription = "Shuffle artist",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Shuffle",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            // 2. TOP 5 SONGS
            if (artist.topSongs.isNotEmpty()) {
                item(key = "top_songs_header") {
                    Spacer(modifier = Modifier.height(8.dp))
                    SectionHeading("Top Songs")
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

            // 3. ALBUMS CAROUSEL
            if (artist.albums.isNotEmpty()) {
                item(key = "artist_albums_section") {
                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeading("Albums & Releases")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(artist.albums, key = { it.playlistId }) { album ->
                            ArtistAlbumCard(
                                album = album,
                                surfaceColor = theme.surfaceContainer,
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
            if (artist.allSongs.size > artist.topSongs.size) {
                item(key = "all_songs_header") {
                    Spacer(modifier = Modifier.height(18.dp))
                    SectionHeading("More Songs")
                }

                itemsIndexed(
                    items = artist.allSongs.drop(artist.topSongs.size),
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
    var retryTrigger by remember { mutableIntStateOf(0) }
    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }

    val currentSong by playbackViewModel.currentSong.collectAsState()
    val isPlaying by playbackViewModel.isPlaying.collectAsState()
    val isPlaybackLoading by playbackViewModel.isLoading.collectAsState()

    LaunchedEffect(playlistId, retryTrigger) {
        isLoading = true
        album = ArtistAlbumExtractor.fetchAlbumDetail(
            playlistId = playlistId,
            fallbackTitle = titleHint,
            fallbackArtist = artistHint
        )
        isLoading = false
    }

    val rawTheme = rememberDynamicAlbumColors(imageUrl = album?.thumbnailUrl)
    val animSpec = tween<Color>(durationMillis = 500)
    val theme = DynamicAlbumColors(
        seed = animateColorAsState(rawTheme.seed, animSpec, label = "alb_seed").value,
        gradientTop = animateColorAsState(rawTheme.gradientTop, animSpec, label = "alb_top").value,
        gradientMid = animateColorAsState(rawTheme.gradientMid, animSpec, label = "alb_mid").value,
        gradientBottom = animateColorAsState(rawTheme.gradientBottom, animSpec, label = "alb_bot").value,
        surfaceContainer = animateColorAsState(rawTheme.surfaceContainer, animSpec, label = "alb_surf").value,
        surfaceElevated = animateColorAsState(rawTheme.surfaceElevated, animSpec, label = "alb_elev").value,
        accent = animateColorAsState(rawTheme.accent, animSpec, label = "alb_acc").value,
        onAccent = animateColorAsState(rawTheme.onAccent, animSpec, label = "alb_onAcc").value
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to theme.gradientTop,
                    0.45f to theme.gradientMid,
                    1.0f to theme.gradientBottom
                )
            )
            .statusBarsPadding()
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
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Could not load album",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = titleHint.ifBlank { "Unable to fetch tracks for this album." },
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { navController.popBackStack() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Go Back")
                    }
                    Button(
                        onClick = { retryTrigger++ },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                }
            }
            return@Box
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 165.dp)
        ) {
            item(key = "album_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.35f))
                                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)), CircleShape)
                                .clickable { navController.popBackStack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Box(
                        modifier = Modifier
                            .size(206.dp)
                            .shadow(20.dp, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                RoundedCornerShape(18.dp)
                            )
                            .background(theme.surfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!detail.thumbnailUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = detail.thumbnailUrl,
                                contentDescription = detail.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Album,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(76.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = detail.title,
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = buildString {
                            if (detail.artistName.isNotBlank()) {
                                append(detail.artistName)
                                append(" • ")
                            }
                            append(if (detail.songs.size == 1) "1 song" else "${detail.songs.size} songs")
                        },
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable(enabled = detail.songs.isNotEmpty()) {
                                    playbackViewModel.playSongs(detail.songs, shuffle = false)
                                    navController.navigate(Screen.NowPlaying.route)
                                }
                                .padding(horizontal = 24.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Play album",
                                tint = Color.Black,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Play",
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(theme.surfaceElevated.copy(alpha = 0.85f))
                                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)), CircleShape)
                                .clickable(enabled = detail.songs.isNotEmpty()) {
                                    playbackViewModel.playSongs(detail.songs, shuffle = true)
                                    navController.navigate(Screen.NowPlaying.route)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = "Shuffle album",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(theme.surfaceElevated.copy(alpha = 0.85f))
                                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)), CircleShape)
                                .clickable(enabled = detail.songs.isNotEmpty()) {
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
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlaylistAdd,
                                contentDescription = "Save album as playlist",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            itemsIndexed(
                items = detail.songs,
                key = { index, song -> "${song.videoId}_$index" }
            ) { index, song ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${index + 1}",
                        color = if (currentSong?.videoId == song.videoId) {
                            theme.accent
                        } else {
                            Color.White.copy(alpha = 0.50f)
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(26.dp),
                        textAlign = TextAlign.Center
                    )

                    Box(modifier = Modifier.weight(1f)) {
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

@Composable
private fun SectionHeading(title: String) {
    Text(
        text = title,
        color = Color.White,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

@Composable
private fun ArtistAlbumCard(
    album: AlbumResult,
    surfaceColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(148.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(surfaceColor.copy(alpha = 0.55f))
            .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            if (!album.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = album.thumbnailUrl,
                    contentDescription = album.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Album,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = album.title,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = album.artistName.ifBlank { "Album" },
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}