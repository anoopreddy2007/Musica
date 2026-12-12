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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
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
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }

    val primaryUrl = remember(firstSong?.videoId, firstSong?.thumbnail, sizePx) {
        firstSong?.let {
            ThumbnailUtils.toHighRes(it.thumbnail, it.videoId, targetSizePx = sizePx.coerceAtLeast(240))
                ?: it.thumbnail
        }
    }

    var activeUrl by remember(primaryUrl) { mutableStateOf(primaryUrl) }
    var failedCompletely by remember(primaryUrl) { mutableStateOf(false) }

    val imageRequest = remember(activeUrl, sizePx) {
        activeUrl?.let { url ->
            ImageRequest.Builder(context)
                .data(url)
                .size(sizePx, sizePx)
                .crossfade(false)
                .allowHardware(true)
                .build()
        }
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(Color(0xFF202020)),
        contentAlignment = Alignment.Center
    ) {
        if (firstSong != null && imageRequest != null && !failedCompletely) {
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                onError = {
                    val fallback = ThumbnailUtils.fallbackUrl(firstSong.videoId)
                    if (activeUrl != fallback) {
                        activeUrl = fallback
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