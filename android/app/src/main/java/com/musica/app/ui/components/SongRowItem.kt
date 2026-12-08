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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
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
    val isLiked by libraryViewModel.isLiked(song.videoId).collectAsState()
    var showMenu by remember { mutableStateOf(false) }

    val highResThumb = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 360)
    }
    var thumbModel by remember(highResThumb) { mutableStateOf<Any?>(highResThumb) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (isCurrentSong) Color(0xFF181818) else Color.Transparent
            )
            .clickable { playbackViewModel.playSong(song) }
            .padding(vertical = 7.dp, horizontal = 4.dp),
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
                .size(62.dp)
                .clip(RoundedCornerShape(8.dp)),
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
                text = buildString {
                    append(song.artists.joinToString(", "))
                    if (!song.album.isNullOrBlank()) {
                        append(" • ")
                        append(song.album)
                    }
                },
                color = Color.Gray,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!song.duration.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = song.duration,
                    color = Color.DarkGray,
                    fontSize = 12.sp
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

        IconButton(
            onClick = {
                if (isLiked) {
                    libraryViewModel.unlikeSong(song.videoId)
                } else {
                    libraryViewModel.likeSong(song)
                }
            }
        ) {
            Icon(
                imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = if (isLiked) "Unlike" else "Like",
                tint = Color.White
            )
        }

        Box {
            IconButton(onClick = { showMenu = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More options",
                    tint = Color.LightGray
                )
            }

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
                            text = if (isLiked) "Unlike" else "Like",
                            color = Color.White
                        )
                    },
                    onClick = {
                        if (isLiked) {
                            libraryViewModel.unlikeSong(song.videoId)
                        } else {
                            libraryViewModel.likeSong(song)
                        }
                        showMenu = false
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            tint = Color.White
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