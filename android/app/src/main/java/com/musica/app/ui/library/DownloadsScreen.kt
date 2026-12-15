package com.musica.app.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.musica.app.data.local.DownloadedSongEntity
import com.musica.app.data.model.Song
import com.musica.app.ui.components.SongRowItem
import com.musica.app.ui.player.PlaybackViewModel
import com.musica.app.ui.theme.DynamicAlbumColors
import com.musica.app.ui.theme.rememberDynamicAlbumColors
import com.musica.app.ui.theme.screenBackgroundBrush
import com.musica.app.util.ThumbnailUtils
import java.util.Locale

private fun DownloadedSongEntity.toSong(): Song {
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
fun DownloadsScreen(
    navController: NavController,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    onAddToPlaylist: (Song) -> Unit
) {
    val downloadedEntities by libraryViewModel.downloadedSongs.collectAsStateWithLifecycle()
    val currentSong by playbackViewModel.currentSong.collectAsStateWithLifecycle()
    val isPlaying by playbackViewModel.isPlaying.collectAsStateWithLifecycle()
    val isLoading by playbackViewModel.isLoading.collectAsStateWithLifecycle()

    val songs = remember(downloadedEntities) {
        downloadedEntities.map { it.toSong() }
    }

    val totalMb = remember(downloadedEntities) {
        val bytes = downloadedEntities.sumOf { it.fileSizeBytes }
        String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    // Extract color from currently playing song, or first downloaded song
    val themeTargetSong = currentSong ?: songs.firstOrNull()
    val themeImageUrl = remember(themeTargetSong?.videoId, themeTargetSong?.thumbnail) {
        themeTargetSong?.let {
            ThumbnailUtils.toHighRes(it.thumbnail, it.videoId, targetSizePx = 360) ?: it.thumbnail
        }
    }
    val rawAlbumColors = rememberDynamicAlbumColors(
        imageUrl = themeImageUrl,
        fallbackUrl = themeTargetSong?.videoId?.let { ThumbnailUtils.fallbackUrl(it) }
    )
    val animSpec = tween<Color>(durationMillis = 500)
    val albumTheme = DynamicAlbumColors(
        seed = animateColorAsState(rawAlbumColors.seed, animSpec, label = "dl_seed").value,
        gradientTop = animateColorAsState(rawAlbumColors.gradientTop, animSpec, label = "dl_top").value,
        gradientMid = animateColorAsState(rawAlbumColors.gradientMid, animSpec, label = "dl_mid").value,
        gradientBottom = animateColorAsState(rawAlbumColors.gradientBottom, animSpec, label = "dl_bot").value,
        surfaceContainer = animateColorAsState(rawAlbumColors.surfaceContainer, animSpec, label = "dl_surf").value,
        surfaceElevated = animateColorAsState(rawAlbumColors.surfaceElevated, animSpec, label = "dl_elev").value,
        accent = animateColorAsState(rawAlbumColors.accent, animSpec, label = "dl_acc").value,
        onAccent = animateColorAsState(rawAlbumColors.onAccent, animSpec, label = "dl_onAcc").value
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(albumTheme.screenBackgroundBrush())
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 165.dp
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "downloads_header") {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Downloads",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${songs.size} offline ${if (songs.size == 1) "song" else "songs"} • $totalMb",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 13.sp
                        )
                    }
                }

                if (songs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { playbackViewModel.playSongs(songs, shuffle = false) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = albumTheme.accent,
                                contentColor = albumTheme.onAccent
                            )
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play All", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { playbackViewModel.playSongs(songs, shuffle = true) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Shuffle", color = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        if (songs.isEmpty()) {
            item(key = "downloads_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.DownloadDone,
                        contentDescription = null,
                        tint = albumTheme.accent.copy(alpha = 0.7f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No downloaded songs yet",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap the three dots on any song and choose Download offline",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            items(
                items = songs,
                key = { it.videoId }
            ) { song ->
                SongRowItem(
                    song = song,
                    libraryViewModel = libraryViewModel,
                    playbackViewModel = playbackViewModel,
                    isCurrentSong = currentSong?.videoId == song.videoId,
                    isPlaying = isPlaying,
                    isPlaybackLoading = isLoading,
                    onAddToPlaylist = onAddToPlaylist
                )
            }
        }
    }
}
