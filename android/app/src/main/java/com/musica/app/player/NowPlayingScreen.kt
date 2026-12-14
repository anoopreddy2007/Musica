package com.musica.app.ui.player

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.musica.app.data.local.DownloadTaskState
import com.musica.app.data.local.SongDownloadManager
import com.musica.app.data.model.Song
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.theme.DynamicAlbumColors
import com.musica.app.ui.theme.rememberDynamicAlbumColors
import com.musica.app.util.ThumbnailUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    playbackViewModel: PlaybackViewModel,
    libraryViewModel: LibraryViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val song by playbackViewModel.currentSong.collectAsState()
    val currentSong = song
    val isPlaying by playbackViewModel.isPlaying.collectAsState()
    val isLoading by playbackViewModel.isLoading.collectAsState()
    val queue by playbackViewModel.queue.collectAsState()
    val currentQueueIndex by playbackViewModel.currentQueueIndex.collectAsState()
    val shuffleEnabled by playbackViewModel.shuffleEnabled.collectAsState()
    val repeatMode by playbackViewModel.repeatMode.collectAsState()
    val volume by playbackViewModel.volume.collectAsState()
    val playbackError by playbackViewModel.error.collectAsState()

    val highResThumb = remember(currentSong?.videoId, currentSong?.thumbnail) {
        currentSong?.let {
            ThumbnailUtils.toHighRes(it.thumbnail, it.videoId, targetSizePx = 720)
        }
    }

    var activeArtUrl by remember(highResThumb) { mutableStateOf(highResThumb) }

    val rawAlbumColors = rememberDynamicAlbumColors(
        imageUrl = activeArtUrl ?: currentSong?.thumbnail,
        fallbackUrl = currentSong?.videoId?.let { ThumbnailUtils.fallbackUrl(it) }
    )
    val animSpec = tween<Color>(durationMillis = 500)
    val albumTheme = DynamicAlbumColors(
        seed = animateColorAsState(rawAlbumColors.seed, animSpec, label = "np_seed").value,
        gradientTop = animateColorAsState(rawAlbumColors.gradientTop, animSpec, label = "np_top").value,
        gradientMid = animateColorAsState(rawAlbumColors.gradientMid, animSpec, label = "np_mid").value,
        gradientBottom = animateColorAsState(rawAlbumColors.gradientBottom, animSpec, label = "np_bottom").value,
        surfaceContainer = animateColorAsState(rawAlbumColors.surfaceContainer, animSpec, label = "np_surf").value,
        surfaceElevated = animateColorAsState(rawAlbumColors.surfaceElevated, animSpec, label = "np_elev").value,
        accent = animateColorAsState(rawAlbumColors.accent, animSpec, label = "np_acc").value,
        onAccent = animateColorAsState(rawAlbumColors.onAccent, animSpec, label = "np_onAcc").value
    )

    val backgroundBrush = remember(
        albumTheme.gradientTop,
        albumTheme.gradientMid,
        albumTheme.gradientBottom
    ) {
        Brush.verticalGradient(
            0.0f to albumTheme.gradientTop,
            0.55f to albumTheme.gradientMid,
            1.0f to albumTheme.gradientBottom
        )
    }

    val currentSongId = currentSong?.videoId
    val likedFlow = remember(currentSongId) {
        if (currentSongId != null) libraryViewModel.isLiked(currentSongId) else null
    }
    val dbIsLiked = likedFlow?.collectAsState()?.value ?: false

    var optimisticLiked by remember(currentSongId) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(dbIsLiked) {
        if (optimisticLiked == dbIsLiked) {
            optimisticLiked = null
        }
    }
    val effectiveLiked = optimisticLiked ?: dbIsLiked
    val heartScale by animateFloatAsState(
        targetValue = if (effectiveLiked) 1.15f else 1.0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "np_heart_scale"
    )

    val downloadManager = remember(context) { SongDownloadManager.getInstance(context) }
    val activeDownloads by downloadManager.activeStates.collectAsState()
    val downloadState = currentSongId?.let { activeDownloads[it] }
    val downloadedFlow = remember(currentSongId) {
        if (currentSongId != null) libraryViewModel.isDownloaded(currentSongId) else null
    }
    val isDownloaded = downloadedFlow?.collectAsState()?.value ?: false

    var showQueue by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }

    val queueListState = rememberLazyListState()
    val queueScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val localQueue = remember { mutableStateListOf<Song>() }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var draggedOffset by remember { mutableFloatStateOf(0f) }
    var overscrollSpeed by remember { mutableFloatStateOf(0f) }

    fun checkAndSwapDraggedItem() {
        val currentIdx = draggedIndex ?: return
        val layoutInfo = queueListState.layoutInfo
        val draggedItem = layoutInfo.visibleItemsInfo
            .firstOrNull { it.index == currentIdx }
            ?: return

        val draggedCenter = draggedItem.offset + draggedItem.size / 2f + draggedOffset

        val targetItem = layoutInfo.visibleItemsInfo
            .filter { it.index != currentIdx }
            .minByOrNull {
                abs((it.offset + it.size / 2f) - draggedCenter)
            }

        if (targetItem != null) {
            val targetCenter = targetItem.offset + targetItem.size / 2f
            if (abs(targetCenter - draggedCenter) < targetItem.size / 2f) {
                val targetIndex = targetItem.index
                if (currentIdx in localQueue.indices && targetIndex in localQueue.indices) {
                    val moved = localQueue.removeAt(currentIdx)
                    localQueue.add(targetIndex, moved)
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                    draggedIndex = targetIndex

                    val newTargetItem = queueListState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == targetIndex }

                    draggedOffset = if (newTargetItem != null) {
                        draggedCenter - (newTargetItem.offset + newTargetItem.size / 2f)
                    } else {
                        0f
                    }
                }
            }
        }
    }

    LaunchedEffect(queue, draggedIndex) {
        if (draggedIndex == null) {
            localQueue.clear()
            localQueue.addAll(queue)
        }
    }

    LaunchedEffect(overscrollSpeed, draggedIndex) {
        if (draggedIndex != null && overscrollSpeed != 0f) {
            while (true) {
                val consumed = queueListState.scrollBy(overscrollSpeed)
                if (consumed == 0f) break
                draggedOffset += consumed
                checkAndSwapDraggedItem()
                delay(16L)
            }
        }
    }

    if (currentSong == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            Text(
                text = "Nothing playing",
                color = Color.LightGray,
                fontSize = 18.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar ("Now Playing" + subtitle + Queue button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (showLyrics) "Lyrics" else "Now Playing",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = currentSong.artists.firstOrNull() ?: currentSong.title,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = { showQueue = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = "Queue",
                        tint = if (showQueue) albumTheme.accent else Color.White
                    )
                }
            }

            // Center Stage: Full-sized square album artwork
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (showLyrics) {
                    LyricsCenterStage(
                        song = currentSong,
                        isPlaying = isPlaying,
                        playbackViewModel = playbackViewModel,
                        albumTheme = albumTheme
                    )
                } else {
                    val artPx = with(LocalDensity.current) { 350.dp.roundToPx() }

                    val artRequest = remember(activeArtUrl, artPx) {
                        ImageRequest.Builder(context)
                            .data(activeArtUrl)
                            .size(artPx, artPx)
                            .crossfade(false)
                            .allowHardware(true)
                            .build()
                    }

                    AsyncImage(
                        model = artRequest,
                        contentDescription = currentSong.title,
                        onError = {
                            val fallback = ThumbnailUtils.fallbackUrl(currentSong.videoId)
                            if (activeArtUrl != fallback) {
                                activeArtUrl = fallback
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth(0.95f)
                            .heightIn(max = 350.dp)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(20.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            // Bottom Controls Section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSong.title,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        Text(
                            text = currentSong.artists.joinToString(", "),
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!currentSong.album.isNullOrBlank()) {
                            Text(
                                text = currentSong.album ?: "",
                                color = Color.White.copy(alpha = 0.50f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Offline Download Button right next to Like
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(albumTheme.surfaceElevated)
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable(enabled = downloadState !is DownloadTaskState.Downloading) {
                                if (!isDownloaded) {
                                    Toast.makeText(
                                        context,
                                        "Downloading ${currentSong.title}...",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    downloadManager.downloadSong(currentSong) { result ->
                                        Handler(Looper.getMainLooper()).post {
                                            result.fold(
                                                onSuccess = {
                                                    Toast.makeText(
                                                        context,
                                                        "Downloaded for offline play",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                onFailure = { err ->
                                                    Toast.makeText(
                                                        context,
                                                        "Download failed: ${err.message}",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    Toast.makeText(
                                        context,
                                        "Already downloaded",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when (downloadState) {
                            is DownloadTaskState.Downloading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = if (isDownloaded) {
                                        Icons.Default.DownloadDone
                                    } else {
                                        Icons.Default.Download
                                    },
                                    contentDescription = if (isDownloaded) "Downloaded" else "Download",
                                    tint = if (isDownloaded) albumTheme.accent else Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Like Button
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .clickable {
                                val next = !effectiveLiked
                                optimisticLiked = next
                                if (next) {
                                    libraryViewModel.likeSong(currentSong)
                                } else {
                                    libraryViewModel.unlikeSong(currentSong.videoId)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (effectiveLiked) {
                                Icons.Default.Favorite
                            } else {
                                Icons.Default.FavoriteBorder
                            },
                            contentDescription = if (effectiveLiked) "Unlike" else "Like",
                            tint = if (effectiveLiked) Color(0xFFE53935) else Color.Black,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = heartScale
                                    scaleY = heartScale
                                }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                PlaybackProgressSection(
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    playbackViewModel = playbackViewModel
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Primary Transport Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(albumTheme.surfaceElevated)
                            .clickable { playbackViewModel.previousSong() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = "Previous",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White)
                            .clickable { playbackViewModel.togglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                color = Color.Black
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) {
                                    Icons.Default.Pause
                                } else {
                                    Icons.Default.PlayArrow
                                },
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(albumTheme.surfaceElevated)
                            .clickable { playbackViewModel.nextSong() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = "Next",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Secondary Action Pills Row (Lyrics, Queue, Shuffle, Repeat, Volume)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (showLyrics) albumTheme.accent else albumTheme.surfaceContainer
                            )
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { showLyrics = !showLyrics },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lyrics,
                            contentDescription = "Lyrics",
                            tint = if (showLyrics) albumTheme.onAccent else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(albumTheme.surfaceContainer)
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { showQueue = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = "Queue",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (shuffleEnabled) albumTheme.accent else albumTheme.surfaceContainer
                            )
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { playbackViewModel.toggleShuffle() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (shuffleEnabled) albumTheme.onAccent else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (repeatMode != Player.REPEAT_MODE_OFF) {
                                    albumTheme.accent
                                } else {
                                    albumTheme.surfaceContainer
                                }
                            )
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { playbackViewModel.cycleRepeatMode() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Repeat,
                            contentDescription = "Repeat",
                            tint = if (repeatMode != Player.REPEAT_MODE_OFF) {
                                albumTheme.onAccent
                            } else {
                                Color.White
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Inline Volume slider pill
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(albumTheme.surfaceContainer)
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (volume <= 0.01f) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = "Volume",
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Slider(
                            value = volume,
                            onValueChange = { playbackViewModel.setVolume(it) },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (repeatMode != Player.REPEAT_MODE_OFF) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (repeatMode == Player.REPEAT_MODE_ONE) "Repeat one" else "Repeat queue",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 11.sp,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }

                if (!playbackError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1F1616), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = playbackError ?: "",
                            color = Color(0xFFFFB4AB),
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { playbackViewModel.retryCurrentSong() }) {
                                Text("Retry")
                            }
                            OutlinedButton(onClick = { playbackViewModel.skipToNext() }) {
                                Text("Skip", color = Color.White)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQueue) {
        ModalBottomSheet(
            onDismissRequest = { showQueue = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            sheetGesturesEnabled = draggedIndex == null,
            containerColor = albumTheme.gradientMid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Queue",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "${localQueue.size} songs",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 13.sp
                        )
                    }

                    if (localQueue.size > 1) {
                        OutlinedButton(
                            enabled = draggedIndex == null,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                playbackViewModel.shuffleQueueKeepingCurrent()
                                queueScope.launch {
                                    queueListState.scrollToItem(0)
                                }
                            },
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = "Shuffle queue",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Shuffle",
                                color = Color.White,
                                fontSize = 13.sp
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            playbackViewModel.clearQueue()
                            showQueue = false
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear queue",
                            tint = Color.White.copy(alpha = 0.65f)
                        )
                    }
                }

                if (localQueue.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Your queue is empty",
                            color = Color.Gray,
                            fontSize = 15.sp
                        )
                    }
                } else {
                    LazyColumn(
                        state = queueListState,
                        userScrollEnabled = draggedIndex == null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .pointerInput(Unit) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { offset ->
                                        val hitItem = queueListState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { item ->
                                                offset.y.toInt() in item.offset..(item.offset + item.size)
                                            }
                                        if (hitItem != null && hitItem.index in localQueue.indices) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragStartIndex = hitItem.index
                                            draggedIndex = hitItem.index
                                            draggedOffset = 0f
                                            overscrollSpeed = 0f
                                        }
                                    },
                                    onDrag = { change, dragAmount ->
                                        val currentIdx = draggedIndex ?: return@detectDragGesturesAfterLongPress
                                        change.consume()
                                        draggedOffset += dragAmount.y

                                        val layoutInfo = queueListState.layoutInfo
                                        val draggedItem = layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.index == currentIdx }
                                            ?: return@detectDragGesturesAfterLongPress

                                        val draggedCenter =
                                            draggedItem.offset + draggedItem.size / 2f + draggedOffset

                                        val viewportTop = layoutInfo.viewportStartOffset.toFloat()
                                        val viewportBottom = layoutInfo.viewportEndOffset.toFloat()
                                        val edgeThreshold = 96f

                                        overscrollSpeed = when {
                                            draggedCenter < viewportTop + edgeThreshold -> -22f
                                            draggedCenter > viewportBottom - edgeThreshold -> 22f
                                            else -> 0f
                                        }

                                        checkAndSwapDraggedItem()
                                    },
                                    onDragEnd = {
                                        val from = dragStartIndex
                                        val to = draggedIndex
                                        dragStartIndex = -1
                                        draggedIndex = null
                                        draggedOffset = 0f
                                        overscrollSpeed = 0f

                                        if (from >= 0 && to != null && from != to) {
                                            playbackViewModel.moveQueueItem(from, to)
                                        }
                                    },
                                    onDragCancel = {
                                        dragStartIndex = -1
                                        draggedIndex = null
                                        draggedOffset = 0f
                                        overscrollSpeed = 0f
                                        localQueue.clear()
                                        localQueue.addAll(queue)
                                    }
                                )
                            },
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(
                            items = localQueue,
                            key = { index, songItem -> "${songItem.videoId}_$index" },
                            contentType = { _, _ -> "queue_row" }
                        ) { index, queueSong ->
                            val isDragging = draggedIndex == index

                            QueueSongRow(
                                modifier = Modifier
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .then(if (!isDragging) Modifier.animateItem() else Modifier),
                                song = queueSong,
                                albumTheme = albumTheme,
                                isCurrent = index == currentQueueIndex && draggedIndex == null,
                                isDragging = isDragging,
                                dragOffset = if (isDragging) draggedOffset else 0f,
                                onClick = {
                                    playbackViewModel.playQueueItem(index)
                                    showQueue = false
                                },
                                onRemove = {
                                    playbackViewModel.removeFromQueue(index)
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PlaybackProgressSection(
    currentSong: Song,
    isPlaying: Boolean,
    isLoading: Boolean,
    playbackViewModel: PlaybackViewModel
) {
    var position by remember(currentSong.videoId) { mutableLongStateOf(0L) }
    var duration by remember(currentSong.videoId) { mutableLongStateOf(0L) }

    LaunchedEffect(currentSong.videoId, isPlaying, isLoading) {
        while (true) {
            position = playbackViewModel.currentPosition()
            duration = playbackViewModel.duration()
            delay(500L)
        }
    }

    val safeDuration = duration.coerceAtLeast(1L)

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = position
                .toFloat()
                .coerceIn(0f, safeDuration.toFloat()),
            onValueChange = { position = it.toLong() },
            onValueChangeFinished = { playbackViewModel.seekTo(position) },
            valueRange = 0f..safeDuration.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatTime(position),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 12.sp
            )

            Text(
                text = formatTime(duration),
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun LyricsCenterStage(
    song: Song,
    isPlaying: Boolean,
    playbackViewModel: PlaybackViewModel,
    albumTheme: DynamicAlbumColors
) {
    var position by remember(song.videoId) { mutableLongStateOf(0L) }
    var duration by remember(song.videoId) { mutableLongStateOf(0L) }

    LaunchedEffect(song.videoId, isPlaying) {
        val pollInterval = if (isPlaying) 120L else 500L
        while (true) {
            position = playbackViewModel.currentPosition()
            duration = playbackViewModel.duration()
            delay(pollInterval)
        }
    }

    SyncedLyricsView(
        song = song,
        currentPositionMs = position,
        durationMs = duration,
        albumTheme = albumTheme,
        onSeekTo = { targetMs ->
            position = targetMs
            playbackViewModel.seekTo(targetMs)
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun QueueSongRow(
    modifier: Modifier = Modifier,
    song: Song,
    albumTheme: DynamicAlbumColors,
    isCurrent: Boolean,
    isDragging: Boolean,
    dragOffset: Float,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val thumbPx = with(LocalDensity.current) { 52.dp.roundToPx() }
    val thumbUrl = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 240) ?: song.thumbnail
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
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = if (isDragging) dragOffset else 0f
                scaleX = if (isDragging) 1.02f else 1f
                scaleY = if (isDragging) 1.02f else 1f
                alpha = if (isDragging) 0.92f else 1f
            }
            .shadow(
                elevation = if (isDragging) 8.dp else 0.dp,
                shape = RoundedCornerShape(10.dp)
            )
            .background(
                color = when {
                    isDragging -> albumTheme.surfaceElevated
                    isCurrent -> albumTheme.surfaceElevated.copy(alpha = 0.88f)
                    else -> albumTheme.surfaceContainer
                },
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = !isDragging) { onClick() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = "Reorder",
            tint = Color.White.copy(alpha = 0.55f),
            modifier = Modifier
                .padding(end = 8.dp)
                .size(20.dp)
        )

        AsyncImage(
            model = imageRequest,
            contentDescription = song.title,
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = song.artists.joinToString(", "),
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (isCurrent) {
                Text(
                    text = "Now playing",
                    color = albumTheme.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove",
                tint = Color.White.copy(alpha = 0.55f)
            )
        }
    }
}

private fun formatTime(milliseconds: Long): String {
    if (milliseconds <= 0L) return "0:00"
    val totalSeconds = milliseconds / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}