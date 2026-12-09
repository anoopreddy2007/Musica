package com.musica.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.musica.app.data.model.Song
import com.musica.app.util.ThumbnailUtils

@Composable
fun PlaylistCoverImage(
    firstSong: Song?,
    contentDescription: String,
    size: Dp,
    cornerRadius: Dp = 10.dp,
    iconSize: Dp = 28.dp
) {
    val highResThumb = remember(firstSong?.videoId, firstSong?.thumbnail) {
        firstSong?.let {
            ThumbnailUtils.toHighRes(it.thumbnail, it.videoId, targetSizePx = 540)
                ?: it.thumbnail
        }
    }

    var thumbModel by remember(highResThumb) { mutableStateOf<Any?>(highResThumb) }
    var failedCompletely by remember(highResThumb) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFF202020)),
        contentAlignment = Alignment.Center
    ) {
        if (firstSong != null && thumbModel != null && !failedCompletely) {
            AsyncImage(
                model = thumbModel,
                contentDescription = contentDescription,
                onError = {
                    val fallback = ThumbnailUtils.fallbackUrl(firstSong.videoId)
                    if (thumbModel != fallback) {
                        thumbModel = fallback
                    } else {
                        failedCompletely = true
                    }
                },
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = Icons.Default.LibraryMusic,
                contentDescription = contentDescription,
                tint = Color.LightGray,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}