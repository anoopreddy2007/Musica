package com.musica.app.ui.components

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.musica.app.data.local.DownloadTaskState
import com.musica.app.data.local.SongDownloadManager
import com.musica.app.data.model.Song
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.player.PlaybackViewModel
import com.musica.app.util.ThumbnailUtils
import kotlinx.coroutines.launch

@Composable
fun SongRowItem(
    song: Song,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    isPlaybackLoading: Boolean,
    onAddToPlaylist: (Song) -> Unit,
    isLikedOverride: Boolean? = null,
    isDownloadedOverride: Boolean? = null,
    downloadTaskStateOverride: DownloadTaskState? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val thumbPx = with(LocalDensity.current) { 58.dp.roundToPx() }

    val dbIsLiked = if (isLikedOverride != null) {
        isLikedOverride
    } else {
        val likedFlow = remember(song.videoId) { libraryViewModel.isLiked(song.videoId) }
        likedFlow.collectAsState().value
    }

    val downloadManager = remember { SongDownloadManager.getInstance(context) }
    val taskState = if (isDownloadedOverride != null || downloadTaskStateOverride != null) {
        downloadTaskStateOverride
    } else {
        val downloadStates by downloadManager.activeStates.collectAsState()
        downloadStates[song.videoId]
    }

    val isDownloadedDb = if (isDownloadedOverride != null) {
        isDownloadedOverride
    } else {
        val downloadedFlow = remember(song.videoId) { libraryViewModel.isDownloaded(song.videoId) }
        downloadedFlow.collectAsState().value
    }
    val isOfflineAvailable = isDownloadedDb || taskState is DownloadTaskState.Completed

    var optimisticLiked by remember(song.videoId) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(dbIsLiked) {
        if (optimisticLiked == dbIsLiked) {
            optimisticLiked = null
        }
    }
    val effectiveLiked = optimisticLiked ?: dbIsLiked

    var showMenu by remember { mutableStateOf(false) }

    val primaryThumbUrl = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 240)
    }
    var activeUrl by remember(primaryThumbUrl) { mutableStateOf(primaryThumbUrl) }

    val imageRequest = remember(activeUrl, thumbPx) {
        ImageRequest.Builder(context)
            .data(activeUrl)
            .size(thumbPx, thumbPx)
            .crossfade(false)
            .allowHardware(true)
            .build()
    }

    val subtitleText = remember(song.artists, song.album) {
        buildString {
            append(song.artists.joinToString(", "))
            if (!song.album.isNullOrBlank()) {
                append(" • ")
                append(song.album)
            }
        }
    }

    fun toggleLike() {
        val next = !effectiveLiked
        optimisticLiked = next
        if (next) {
            libraryViewModel.likeSong(song)
        } else {
            libraryViewModel.unlikeSong(song.videoId)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = if (isCurrentSong) Color.White.copy(alpha = 0.12f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { playbackViewModel.playSong(song) }
            .padding(vertical = 7.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = song.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(song.videoId)
                if (activeUrl != fallback) {
                    activeUrl = fallback
                }
            },
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Color.White.copy(alpha = 0.06f)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(13.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = subtitleText,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!song.duration.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = song.duration,
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 11.sp
                )
            }
        }

        when (taskState) {
            is DownloadTaskState.Downloading -> {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (taskState.progress >= 0f) {
                        CircularProgressIndicator(
                            progress = { taskState.progress },
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF4ADE80),
                            strokeWidth = 2.dp
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF4ADE80),
                            strokeWidth = 2.dp
                        )
                    }
                }
            }
            else -> {
                if (isOfflineAvailable) {
                    Icon(
                        imageVector = Icons.Default.DownloadDone,
                        contentDescription = "Downloaded offline",
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(18.dp)
                    )
                }
            }
        }

        if (isCurrentSong) {
            if (isPlaybackLoading) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(22.dp)
                        .padding(2.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
            } else {
                IconButton(onClick = { playbackViewModel.togglePlayPause() }) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White
                    )
                }
            }
        }

        IconButton(onClick = { toggleLike() }) {
            Icon(
                imageVector = if (effectiveLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (effectiveLiked) "Unlike" else "Like",
                tint = if (effectiveLiked) Color(0xFFFF6B81) else Color.White.copy(alpha = 0.85f)
            )
        }

        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More options",
                    tint = Color.White.copy(alpha = 0.75f)
                )
            }

            if (showMenu) {
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = Color(0xFF202020)
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isOfflineAvailable) "Remove download" else "Download offline",
                                color = Color.White
                            )
                        },
                        onClick = {
                            showMenu = false
                            if (isOfflineAvailable) {
                                scope.launch {
                                    downloadManager.removeDownload(song.videoId)
                                }
                            } else {
                                Toast.makeText(
                                    context,
                                    "Downloading \"${song.title}\"...",
                                    Toast.LENGTH_SHORT
                                ).show()
                                downloadManager.downloadSong(song) { result ->
                                    Handler(Looper.getMainLooper()).post {
                                        result.fold(
                                            onSuccess = {
                                                Toast.makeText(
                                                    context,
                                                    "Saved \"${song.title}\" offline",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            onFailure = { err ->
                                                Toast.makeText(
                                                    context,
                                                    "Download failed: ${err.message ?: "Error"}",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        )
                                    }
                                }
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (isOfflineAvailable) Icons.Default.DeleteOutline else Icons.Default.Download,
                                contentDescription = null,
                                tint = if (isOfflineAvailable) Color(0xFFFF6B6B) else Color(0xFF4ADE80)
                            )
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Play next", color = Color.White) },
                        onClick = {
                            playbackViewModel.playNext(song)
                            showMenu = false
                        },
                        leadingIcon = {
                            Icon(Icons.Default.SkipNext, contentDescription = null, tint = Color.White)
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Add to queue", color = Color.White) },
                        onClick = {
                            playbackViewModel.addToQueue(song)
                            showMenu = false
                        },
                        leadingIcon = {
                            Icon(Icons.Default.QueueMusic, contentDescription = null, tint = Color.White)
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Add to playlist", color = Color.White) },
                        onClick = {
                            showMenu = false
                            onAddToPlaylist(song)
                        },
                        leadingIcon = {
                            Icon(Icons.Default.PlaylistAdd, contentDescription = null, tint = Color.White)
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (effectiveLiked) "Unlike" else "Like",
                                color = Color.White
                            )
                        },
                        onClick = {
                            toggleLike()
                            showMenu = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (effectiveLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = null,
                                tint = if (effectiveLiked) Color(0xFFFF6B81) else Color.White
                            )
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("Share", color = Color.White) },
                        onClick = {
                            showMenu = false
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "https://music.youtube.com/watch?v=${song.videoId}"
                                )
                            }
                            context.startActivity(
                                Intent.createChooser(shareIntent, "Share song")
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Share, contentDescription = null, tint = Color.White)
                        }
                    )
                }
            }
        }
    }
}
