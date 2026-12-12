package com.musica.app.ui.components

import android.content.Intent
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
import com.musica.app.data.model.Song
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.player.PlaybackViewModel
import com.musica.app.util.ThumbnailUtils

@Composable
fun SongRowItem(
    song: Song,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    isCurrentSong: Boolean,
    isPlaying: Boolean,
    isPlaybackLoading: Boolean,
    onAddToPlaylist: (Song) -> Unit
) {
    val context = LocalContext.current
    val thumbPx = with(LocalDensity.current) { 58.dp.roundToPx() }

    val likedFlow = remember(song.videoId) { libraryViewModel.isLiked(song.videoId) }
    val dbIsLiked by likedFlow.collectAsState()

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
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isCurrentSong) Color.White.copy(alpha = 0.12f) else Color.Transparent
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