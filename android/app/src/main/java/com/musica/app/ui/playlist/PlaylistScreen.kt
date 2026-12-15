package com.musica.app.ui.playlist

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.musica.app.data.local.DownloadTaskState
import com.musica.app.data.local.SongDownloadManager
import com.musica.app.data.model.Song
import com.musica.app.navigation.Screen
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.player.PlaybackViewModel
import com.musica.app.ui.theme.DynamicAlbumColors
import com.musica.app.ui.theme.rememberDynamicAlbumColors
import com.musica.app.ui.theme.screenBackgroundBrush
import com.musica.app.util.ThumbnailUtils
import java.io.BufferedReader
import java.io.InputStreamReader

@Composable
fun PlaylistScreen(
    playlistId: Long,
    navController: NavController,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel
) {
    val context = LocalContext.current
    val thumbPx = with(LocalDensity.current) { 52.dp.roundToPx() }

    val downloadManager = remember(context) { SongDownloadManager.getInstance(context) }
    val activeDownloads by downloadManager.activeStates.collectAsState()
    val downloadedSongs by libraryViewModel.downloadedSongs.collectAsState()
    val currentSong by playbackViewModel.currentSong.collectAsState()
    val downloadedIds = remember(downloadedSongs) {
        downloadedSongs.map { it.videoId }.toSet()
    }

    val playlists by libraryViewModel.playlists.collectAsState()
    val playlist = playlists.firstOrNull { it.id == playlistId }

    val songs by libraryViewModel
        .getPlaylistSongs(playlistId)
        .collectAsState(initial = emptyList())

    val playableSongs = remember(songs) {
        songs.map { s ->
            Song(
                videoId = s.videoId,
                title = s.title,
                artists = s.artists.split(",").map { it.trim() }.filter { it.isNotBlank() },
                album = s.album,
                duration = s.duration,
                thumbnail = s.thumbnail
            )
        }
    }

    val coverUrls = remember(songs) {
        songs.mapNotNull { s ->
            ThumbnailUtils.toHighRes(s.thumbnail, s.videoId, targetSizePx = 360) ?: s.thumbnail
        }.distinct().take(4)
    }

    // Extract color from currently playing song, or first song in the playlist
    val themeTargetSong = currentSong ?: playableSongs.firstOrNull()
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
        seed = animateColorAsState(rawAlbumColors.seed, animSpec, label = "pl_seed").value,
        gradientTop = animateColorAsState(rawAlbumColors.gradientTop, animSpec, label = "pl_top").value,
        gradientMid = animateColorAsState(rawAlbumColors.gradientMid, animSpec, label = "pl_mid").value,
        gradientBottom = animateColorAsState(rawAlbumColors.gradientBottom, animSpec, label = "pl_bot").value,
        surfaceContainer = animateColorAsState(rawAlbumColors.surfaceContainer, animSpec, label = "pl_surf").value,
        surfaceElevated = animateColorAsState(rawAlbumColors.surfaceElevated, animSpec, label = "pl_elev").value,
        accent = animateColorAsState(rawAlbumColors.accent, animSpec, label = "pl_acc").value,
        onAccent = animateColorAsState(rawAlbumColors.onAccent, animSpec, label = "pl_onAcc").value
    )

    val downloadedCount = remember(songs, downloadedIds, activeDownloads) {
        songs.count { s ->
            s.videoId in downloadedIds || activeDownloads[s.videoId] is DownloadTaskState.Completed
        }
    }
    val downloadingCount = remember(songs, activeDownloads) {
        songs.count { s -> activeDownloads[s.videoId] is DownloadTaskState.Downloading }
    }
    val allDownloaded = songs.isNotEmpty() && downloadedCount == songs.size

    var showDeleteDialog by remember { mutableStateOf(false) }
    var importStatus by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val csv = buildPlaylistCsv(playableSongs)
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                writer.write(csv)
            }
            Toast.makeText(context, "Playlist exported successfully", Toast.LENGTH_SHORT).show()
        } catch (exception: Exception) {
            Toast.makeText(
                context,
                "Export failed: ${exception.message ?: "Unknown error"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val result = importPlaylistCsv(context = context, uri = uri)
            result.songs.forEach { song ->
                libraryViewModel.addSongToPlaylist(playlistId = playlistId, song = song)
            }
            val message = if (result.songs.isEmpty()) {
                "No valid songs found"
            } else {
                "Imported ${result.songs.size} songs" +
                    if (result.skipped > 0) ", skipped ${result.skipped}" else ""
            }
            importStatus = message
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        } catch (exception: Exception) {
            val message = "Import failed: ${exception.message ?: "Invalid CSV"}"
            importStatus = message
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    if (playlist == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(albumTheme.screenBackgroundBrush()),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.LibraryMusic,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = "Playlist not found", color = Color.White, fontSize = 18.sp)
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(onClick = { navController.popBackStack() }) {
                    Text(text = "Go back")
                }
            }
        }
        return
    }

    val totalDurationLabel = remember(songs) { formatTotalPlaylistDuration(songs.mapNotNull { it.duration }) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(albumTheme.screenBackgroundBrush())
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 155.dp)
        ) {
            item(key = "playlist_header") {
                PlaylistHeader(
                    playlistName = playlist.name,
                    songCount = songs.size,
                    totalDurationLabel = totalDurationLabel,
                    coverUrls = coverUrls,
                    albumTheme = albumTheme,
                    onBack = { navController.popBackStack() },
                    onDeletePlaylist = { showDeleteDialog = true }
                )
            }

            item(key = "playlist_actions") {
                PlaylistActions(
                    hasSongs = songs.isNotEmpty(),
                    allDownloaded = allDownloaded,
                    downloadedCount = downloadedCount,
                    totalCount = songs.size,
                    downloadingCount = downloadingCount,
                    albumTheme = albumTheme,
                    onPlayAll = {
                        playbackViewModel.playSongs(playableSongs, shuffle = false)
                        navController.navigate(Screen.NowPlaying.route)
                    },
                    onShuffle = {
                        playbackViewModel.playSongs(playableSongs, shuffle = true)
                        navController.navigate(Screen.NowPlaying.route)
                    },
                    onDownloadAll = {
                        val pending = playableSongs.filter { s ->
                            s.videoId !in downloadedIds &&
                                activeDownloads[s.videoId] !is DownloadTaskState.Downloading &&
                                activeDownloads[s.videoId] !is DownloadTaskState.Completed
                        }
                        if (pending.isEmpty()) {
                            Toast.makeText(context, "All songs are already downloaded", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(
                                context,
                                "Downloading ${pending.size} ${if (pending.size == 1) "song" else "songs"}...",
                                Toast.LENGTH_SHORT
                            ).show()
                            pending.forEach { songItem ->
                                downloadManager.downloadSong(songItem)
                            }
                        }
                    },
                    onExport = {
                        val filename = sanitizeFilename(playlist.name) + ".csv"
                        exportLauncher.launch(filename)
                    },
                    onImport = {
                        importLauncher.launch(
                            arrayOf(
                                "text/csv",
                                "text/comma-separated-values",
                                "application/csv",
                                "text/plain"
                            )
                        )
                    }
                )
            }

            if (!importStatus.isNullOrBlank()) {
                item(key = "import_status") {
                    Text(
                        text = importStatus!!,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 12.sp
                    )
                }
            }

            item(key = "tracks_heading") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tracks",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (songs.isNotEmpty() && downloadedCount > 0) {
                        Text(
                            text = "$downloadedCount/${songs.size} offline",
                            color = albumTheme.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (songs.isEmpty()) {
                item(key = "empty_playlist") {
                    EmptyPlaylist(
                        albumTheme = albumTheme,
                        onAddSongs = { navController.navigate(Screen.Search.route) }
                    )
                }
            } else {
                itemsIndexed(
                    items = songs,
                    key = { _, song -> song.videoId }
                ) { index, song ->
                    val playableSong = playableSongs[index]
                    val taskState = activeDownloads[song.videoId]
                    val isDownloaded = song.videoId in downloadedIds || taskState is DownloadTaskState.Completed
                    val isDownloading = taskState is DownloadTaskState.Downloading
                    val downloadProgress = (taskState as? DownloadTaskState.Downloading)?.progress ?: 0f
                    val failedMessage = (taskState as? DownloadTaskState.Failed)?.message

                    PlaylistSongRow(
                        index = index + 1,
                        videoId = song.videoId,
                        title = song.title,
                        artists = song.artists,
                        album = song.album,
                        duration = song.duration,
                        thumbnail = song.thumbnail,
                        isCurrent = currentSong?.videoId == song.videoId,
                        albumTheme = albumTheme,
                        isDownloaded = isDownloaded,
                        isDownloading = isDownloading,
                        downloadProgress = downloadProgress,
                        failedMessage = failedMessage,
                        context = context,
                        thumbPx = thumbPx,
                        onPlay = {
                            val orderedQueue = playableSongs.drop(index) + playableSongs.take(index)
                            playbackViewModel.playSongs(orderedQueue, shuffle = false)
                            navController.navigate(Screen.NowPlaying.route)
                        },
                        onPlayNext = {
                            playbackViewModel.playNext(playableSong)
                            Toast.makeText(context, "Playing next", Toast.LENGTH_SHORT).show()
                        },
                        onAddToQueue = {
                            playbackViewModel.addToQueue(playableSong)
                            Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                        },
                        onDownload = {
                            val toastText = if (!failedMessage.isNullOrBlank()) {
                                "Retrying ${song.title} ($failedMessage)..."
                            } else {
                                "Downloading ${song.title}..."
                            }
                            Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
                            downloadManager.downloadSong(playableSong) { result ->
                                Handler(Looper.getMainLooper()).post {
                                    result.fold(
                                        onSuccess = {
                                            Toast.makeText(context, "Downloaded for offline play", Toast.LENGTH_SHORT).show()
                                        },
                                        onFailure = { err ->
                                            Toast.makeText(context, "Download failed: ${err.message}", Toast.LENGTH_LONG).show()
                                        }
                                    )
                                }
                            }
                        },
                        onRemove = {
                            libraryViewModel.removeSongFromPlaylist(
                                playlistId = playlistId,
                                videoId = song.videoId
                            )
                            Toast.makeText(context, "Removed from playlist", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                item(key = "add_more_songs") {
                    AddSongsRow(
                        albumTheme = albumTheme,
                        onClick = { navController.navigate(Screen.Search.route) }
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(text = "Delete playlist?") },
            text = { Text(text = "\"${playlist.name}\" will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        libraryViewModel.deletePlaylist(playlistId)
                        showDeleteDialog = false
                        navController.popBackStack()
                    }
                ) {
                    Text(text = "Delete", color = Color(0xFFFF6B6B))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(text = "Cancel")
                }
            }
        )
    }
}

@Composable
private fun PlaylistHeader(
    playlistName: String,
    songCount: Int,
    totalDurationLabel: String,
    coverUrls: List<String>,
    albumTheme: DynamicAlbumColors,
    onBack: () -> Unit,
    onDeletePlaylist: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            IconButton(onClick = onDeletePlaylist) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete playlist",
                    tint = Color.White.copy(alpha = 0.78f)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .size(180.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(albumTheme.surfaceElevated)
                .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            when {
                coverUrls.size >= 4 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(modifier = Modifier.weight(1f)) {
                            AsyncImage(
                                model = coverUrls[0],
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            )
                            AsyncImage(
                                model = coverUrls[1],
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            )
                        }
                        Row(modifier = Modifier.weight(1f)) {
                            AsyncImage(
                                model = coverUrls[2],
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            )
                            AsyncImage(
                                model = coverUrls[3],
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            )
                        }
                    }
                }
                coverUrls.isNotEmpty() -> {
                    AsyncImage(
                        model = coverUrls.first(),
                        contentDescription = playlistName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Default.LibraryMusic,
                        contentDescription = null,
                        tint = albumTheme.accent.copy(alpha = 0.75f),
                        modifier = Modifier.size(72.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = playlistName,
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(4.dp))

        val subtitle = buildString {
            append("$songCount ${if (songCount == 1) "song" else "songs"}")
            if (totalDurationLabel.isNotBlank()) {
                append(" • $totalDurationLabel")
            }
        }
        Text(
            text = subtitle,
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PlaylistActions(
    hasSongs: Boolean,
    allDownloaded: Boolean,
    downloadedCount: Int,
    totalCount: Int,
    downloadingCount: Int,
    albumTheme: DynamicAlbumColors,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownloadAll: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (hasSongs) albumTheme.accent else Color.White.copy(alpha = 0.14f))
                    .clickable(enabled = hasSongs) { onPlayAll() },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play all",
                    tint = if (hasSongs) albumTheme.onAccent else Color.White.copy(alpha = 0.4f),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Play All",
                    color = if (hasSongs) albumTheme.onAccent else Color.White.copy(alpha = 0.4f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(albumTheme.surfaceElevated)
                    .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)), RoundedCornerShape(14.dp))
                    .clickable(enabled = hasSongs) { onShuffle() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (hasSongs) Color.White else Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(22.dp)
                )
            }

            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (allDownloaded) albumTheme.accent.copy(alpha = 0.24f)
                        else albumTheme.surfaceElevated
                    )
                    .border(
                        BorderStroke(
                            1.dp,
                            if (allDownloaded) albumTheme.accent.copy(alpha = 0.6f)
                            else Color.White.copy(alpha = 0.14f)
                        ),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable(enabled = hasSongs && !allDownloaded && downloadingCount == 0) {
                        onDownloadAll()
                    }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (downloadingCount > 0) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = albumTheme.accent,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "$downloadedCount/$totalCount",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Icon(
                        imageVector = if (allDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                        contentDescription = "Download playlist",
                        tint = if (allDownloaded) albumTheme.accent else if (hasSongs) Color.White else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (allDownloaded) "Offline" else "Download",
                        color = if (allDownloaded) albumTheme.accent else if (hasSongs) Color.White else Color.White.copy(alpha = 0.35f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (downloadingCount > 0 && totalCount > 0) {
            LinearProgressIndicator(
                progress = { (downloadedCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = albumTheme.accent,
                trackColor = Color.White.copy(alpha = 0.15f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .background(albumTheme.surfaceContainer, RoundedCornerShape(10.dp))
                    .clickable(enabled = hasSongs) { onExport() }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FileUpload,
                    contentDescription = null,
                    tint = if (hasSongs) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.3f),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Export CSV",
                    color = if (hasSongs) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.3f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier
                    .background(albumTheme.surfaceContainer, RoundedCornerShape(10.dp))
                    .clickable { onImport() }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FileDownload,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Import CSV",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun EmptyPlaylist(
    albumTheme: DynamicAlbumColors,
    onAddSongs: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 30.dp, vertical = 42.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(albumTheme.surfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = albumTheme.accent,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "No tracks yet",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Search and add songs to build this playlist.",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(albumTheme.accent)
                .clickable { onAddSongs() }
                .padding(horizontal = 20.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Add songs", tint = albumTheme.onAccent)
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = "Add songs", color = albumTheme.onAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PlaylistSongRow(
    index: Int,
    videoId: String,
    title: String,
    artists: String,
    album: String?,
    duration: String?,
    thumbnail: String?,
    isCurrent: Boolean,
    albumTheme: DynamicAlbumColors,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float,
    failedMessage: String?,
    context: android.content.Context,
    thumbPx: Int,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownload: () -> Unit,
    onRemove: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val thumbUrl = remember(videoId, thumbnail) {
        ThumbnailUtils.toHighRes(thumbnail, videoId, targetSizePx = 240) ?: thumbnail
    }
    val imageRequest = remember(thumbUrl, thumbPx) {
        ImageRequest.Builder(context)
            .data(thumbUrl)
            .size(thumbPx, thumbPx)
            .crossfade(false)
            .allowHardware(true)
            .build()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .background(
                color = if (isCurrent) albumTheme.surfaceElevated.copy(alpha = 0.9f) else albumTheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable { onPlay() }
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = index.toString(),
            color = if (isCurrent) albumTheme.accent else Color.White.copy(alpha = 0.5f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(22.dp)
        )

        AsyncImage(
            model = imageRequest,
            contentDescription = title,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isCurrent) albumTheme.accent else Color.White,
                fontSize = 15.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = if (album.isNullOrBlank()) artists else "$artists • $album",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isDownloading) {
            if (downloadProgress > 0f) {
                CircularProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(16.dp),
                    color = albumTheme.accent,
                    strokeWidth = 2.dp
                )
            } else {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(16.dp),
                    color = albumTheme.accent,
                    strokeWidth = 2.dp
                )
            }
        } else if (isDownloaded) {
            Icon(
                imageVector = Icons.Default.DownloadDone,
                contentDescription = "Downloaded",
                tint = albumTheme.accent,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(17.dp)
            )
        } else if (!failedMessage.isNullOrBlank()) {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = "Retry download",
                tint = Color(0xFFFF6B6B),
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .size(18.dp)
                    .clickable { onDownload() }
            )
        }

        if (!duration.isNullOrBlank()) {
            Text(
                text = duration,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Song options",
                    tint = Color.White.copy(alpha = 0.72f)
                )
            }

            if (menuExpanded) {
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(albumTheme.surfaceElevated)
                ) {
                    DropdownMenuItem(
                        text = { Text(text = "Play now", color = Color.White) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                        },
                        onClick = {
                            menuExpanded = false
                            onPlay()
                        }
                    )

                    DropdownMenuItem(
                        text = { Text(text = "Play next", color = Color.White) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.PlaylistPlay, contentDescription = null, tint = Color.White)
                        },
                        onClick = {
                            menuExpanded = false
                            onPlayNext()
                        }
                    )

                    DropdownMenuItem(
                        text = { Text(text = "Add to queue", color = Color.White) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.QueueMusic, contentDescription = null, tint = Color.White)
                        },
                        onClick = {
                            menuExpanded = false
                            onAddToQueue()
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = when {
                                    isDownloading -> "Downloading..."
                                    isDownloaded -> "Downloaded"
                                    !failedMessage.isNullOrBlank() -> "Retry download"
                                    else -> "Download offline"
                                },
                                color = when {
                                    isDownloaded -> albumTheme.accent
                                    !failedMessage.isNullOrBlank() -> Color(0xFFFF6B6B)
                                    else -> Color.White
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                                contentDescription = null,
                                tint = when {
                                    isDownloaded -> albumTheme.accent
                                    !failedMessage.isNullOrBlank() -> Color(0xFFFF6B6B)
                                    else -> Color.White
                                }
                            )
                        },
                        enabled = !isDownloading && !isDownloaded,
                        onClick = {
                            menuExpanded = false
                            onDownload()
                        }
                    )

                    DropdownMenuItem(
                        text = { Text(text = "Remove from playlist", color = Color(0xFFFF6B6B)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.RemoveCircleOutline,
                                contentDescription = null,
                                tint = Color(0xFFFF6B6B)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRemove()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddSongsRow(
    albumTheme: DynamicAlbumColors,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .background(albumTheme.surfaceContainer, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(albumTheme.accent.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Add songs", tint = albumTheme.accent)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "Add more songs",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun formatTotalPlaylistDuration(durations: List<String>): String {
    var totalSeconds = 0L
    for (raw in durations) {
        val parts = raw.trim().split(":").mapNotNull { it.toLongOrNull() }
        totalSeconds += when (parts.size) {
            2 -> parts[0] * 60L + parts[1]
            3 -> parts[0] * 3600L + parts[1] * 60L + parts[2]
            else -> 0L
        }
    }
    if (totalSeconds <= 0L) return ""
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    return if (hours > 0L) "${hours}h ${minutes}m" else "${minutes} min"
}

private fun buildPlaylistCsv(songs: List<Song>): String {
    val builder = StringBuilder()
    builder.append("title,artists,album,duration,videoId,thumbnail\n")
    songs.forEach { song ->
        builder.append(csvEscape(song.title)).append(',')
        builder.append(csvEscape(song.artists.joinToString(", "))).append(',')
        builder.append(csvEscape(song.album ?: "")).append(',')
        builder.append(csvEscape(song.duration ?: "")).append(',')
        builder.append(csvEscape(song.videoId)).append(',')
        builder.append(csvEscape(song.thumbnail ?: "")).append('\n')
    }
    return builder.toString()
}

private fun csvEscape(value: String): String {
    val escaped = value.replace("\"", "\"\"")
    return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n') || escaped.contains('\r')) {
        "\"$escaped\""
    } else {
        escaped
    }
}

private data class CsvImportResult(val songs: List<Song>, val skipped: Int)

private fun importPlaylistCsv(context: android.content.Context, uri: Uri): CsvImportResult {
    val lines = context.contentResolver.openInputStream(uri)?.use { inputStream ->
        BufferedReader(InputStreamReader(inputStream)).readLines()
    } ?: throw Exception("Unable to read CSV file")

    if (lines.isEmpty()) throw Exception("CSV file is empty")

    val header = parseCsvLine(lines.first()).map { it.trim() }
    val videoIdIndex = findColumn(header, "videoId")
    if (videoIdIndex == -1) throw Exception("Required videoId column is missing")

    val titleIndex = findColumn(header, "title")
    val artistsIndex = findColumn(header, "artists")
    val albumIndex = findColumn(header, "album")
    val durationIndex = findColumn(header, "duration")
    val thumbnailIndex = findColumn(header, "thumbnail")

    val importedSongs = mutableListOf<Song>()
    var skipped = 0

    lines.drop(1).forEach { line ->
        if (line.isBlank()) return@forEach
        try {
            val columns = parseCsvLine(line)
            val videoId = getColumn(columns, videoIdIndex)?.trim().orEmpty()
            if (videoId.isBlank()) {
                skipped++
                return@forEach
            }
            val title = getColumn(columns, titleIndex)?.trim()?.takeIf { it.isNotBlank() } ?: "Unknown title"
            val artistsText = getColumn(columns, artistsIndex)?.trim().orEmpty()
            val artists = if (artistsText.isBlank()) emptyList() else {
                artistsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
            }
            val album = getColumn(columns, albumIndex)?.trim()?.takeIf { it.isNotBlank() }
            val duration = getColumn(columns, durationIndex)?.trim()?.takeIf { it.isNotBlank() }
            val thumbnail = getColumn(columns, thumbnailIndex)?.trim()?.takeIf { it.isNotBlank() }

            importedSongs.add(
                Song(
                    videoId = videoId,
                    title = title,
                    artists = artists,
                    album = album,
                    duration = duration,
                    thumbnail = thumbnail
                )
            )
        } catch (_: Exception) {
            skipped++
        }
    }

    return CsvImportResult(songs = importedSongs, skipped = skipped)
}

private fun findColumn(header: List<String>, name: String): Int =
    header.indexOfFirst { it.equals(name, ignoreCase = true) }

private fun getColumn(columns: List<String>, index: Int): String? =
    if (index < 0 || index >= columns.size) null else columns[index]

private fun parseCsvLine(line: String): List<String> {
    val result = mutableListOf<String>()
    val current = StringBuilder()
    var insideQuotes = false
    var index = 0

    while (index < line.length) {
        val character = line[index]
        when {
            character == '"' -> {
                if (insideQuotes && index + 1 < line.length && line[index + 1] == '"') {
                    current.append('"')
                    index++
                } else {
                    insideQuotes = !insideQuotes
                }
            }
            character == ',' && !insideQuotes -> {
                result.add(current.toString())
                current.clear()
            }
            else -> current.append(character)
        }
        index++
    }
    result.add(current.toString())
    return result
}

private fun sanitizeFilename(name: String): String {
    val sanitized = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
    return if (sanitized.isBlank()) "playlist" else sanitized
}
