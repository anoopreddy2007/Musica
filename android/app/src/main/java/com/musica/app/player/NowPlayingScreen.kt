package com.musica.app.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.musica.app.data.model.Song
import com.musica.app.ui.library.LibraryViewModel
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

    val currentSongId = currentSong?.videoId
    val isLiked by if (currentSongId != null) {
        libraryViewModel
            .isLiked(currentSongId)
            .collectAsState()
    } else {
        remember {
            mutableStateOf(false)
        }
    }

    var showQueue by remember {
        mutableStateOf(false)
    }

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

    var position by remember {
        mutableLongStateOf(0L)
    }

    var duration by remember {
        mutableLongStateOf(0L)
    }

    LaunchedEffect(
        currentSong,
        isPlaying,
        isLoading
    ) {
        while (true) {
            position = playbackViewModel.currentPosition()
            duration = playbackViewModel.duration()
            delay(500)
        }
    }

    if (currentSong == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            Text(
                text = "Nothing playing",
                color = Color.Gray,
                fontSize = 18.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }

                Spacer(
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = {
                        showQueue = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.QueueMusic,
                        contentDescription = "Queue",
                        tint = Color.White
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(24.dp)
            )

            AsyncImage(
                model = currentSong.thumbnail,
                contentDescription = currentSong.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp),
                contentScale = ContentScale.Crop
            )

            Spacer(
                modifier = Modifier.height(28.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = currentSong.title,
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(
                        modifier = Modifier.height(5.dp)
                    )

                    Text(
                        text = currentSong.artists.joinToString(", "),
                        color = Color.Gray,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!currentSong.album.isNullOrBlank()) {
                        Text(
                            text = currentSong.album ?: "",
                            color = Color.DarkGray,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (isLiked) {
                            libraryViewModel.unlikeSong(currentSong.videoId)
                        } else {
                            libraryViewModel.likeSong(currentSong)
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (isLiked) {
                            Icons.Default.Favorite
                        } else {
                            Icons.Default.FavoriteBorder
                        },
                        contentDescription = if (isLiked) {
                            "Unlike"
                        } else {
                            "Like"
                        },
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(24.dp)
            )

            val safeDuration = duration.coerceAtLeast(1L)

            Slider(
                value = position
                    .toFloat()
                    .coerceIn(0f, safeDuration.toFloat()),
                onValueChange = {
                    position = it.toLong()
                },
                onValueChangeFinished = {
                    playbackViewModel.seekTo(position)
                },
                valueRange = 0f..safeDuration.toFloat(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatTime(position),
                    color = Color.Gray,
                    fontSize = 12.sp
                )

                Text(
                    text = formatTime(duration),
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            }

            Spacer(
                modifier = Modifier.height(16.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        playbackViewModel.toggleShuffle()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (shuffleEnabled) Color.White else Color.Gray,
                        modifier = Modifier.size(25.dp)
                    )
                }

                IconButton(
                    onClick = {
                        playbackViewModel.previousSong()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(Color.White, CircleShape)
                        .clickable {
                            playbackViewModel.togglePlayPause()
                        },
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

                IconButton(
                    onClick = {
                        playbackViewModel.nextSong()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(
                    onClick = {
                        playbackViewModel.cycleRepeatMode()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Repeat,
                        contentDescription = "Repeat",
                        tint = if (repeatMode != Player.REPEAT_MODE_OFF) {
                            Color.White
                        } else {
                            Color.Gray
                        },
                        modifier = Modifier.size(25.dp)
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(12.dp)
            )

            Text(
                text = when (repeatMode) {
                    Player.REPEAT_MODE_ONE -> "Repeat one"
                    Player.REPEAT_MODE_ALL -> "Repeat queue"
                    else -> ""
                },
                color = Color.Gray,
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (volume <= 0.01f) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = "Volume",
                    tint = Color.Gray,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Slider(
                    value = volume,
                    onValueChange = { playbackViewModel.setVolume(it) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (!playbackError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1F1616), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = playbackError ?: "",
                        color = Color(0xFFFFB4AB),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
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

    if (showQueue) {
        ModalBottomSheet(
            onDismissRequest = {
                showQueue = false
            },
            sheetState = rememberModalBottomSheetState(
                skipPartiallyExpanded = true
            ),
            sheetGesturesEnabled = draggedIndex == null,
            containerColor = Color(0xFF101010)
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
                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Queue",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "${localQueue.size} songs",
                            color = Color.Gray,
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
                            tint = Color.Gray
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
                            key = { index, songItem -> "${songItem.videoId}_$index" }
                        ) { index, queueSong ->

                            val isDragging = draggedIndex == index

                            QueueSongRow(
                                modifier = Modifier
                                    .zIndex(if (isDragging) 1f else 0f)
                                    .then(if (!isDragging) Modifier.animateItem() else Modifier),
                                song = queueSong,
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

                Spacer(
                    modifier = Modifier.height(24.dp)
                )
            }
        }
    }
}

@Composable
private fun QueueSongRow(
    modifier: Modifier = Modifier,
    song: Song,
    isCurrent: Boolean,
    isDragging: Boolean,
    dragOffset: Float,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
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
                    isDragging -> Color(0xFF2E2E2E)
                    isCurrent -> Color(0xFF252525)
                    else -> Color(0xFF171717)
                },
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(enabled = !isDragging) {
                onClick()
            }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.DragHandle,
            contentDescription = "Reorder",
            tint = Color.Gray,
            modifier = Modifier
                .padding(end = 8.dp)
                .size(20.dp)
        )

        AsyncImage(
            model = song.thumbnail,
            contentDescription = song.title,
            modifier = Modifier.size(52.dp),
            contentScale = ContentScale.Crop
        )

        Spacer(
            modifier = Modifier.width(12.dp)
        )

        Column(
            modifier = Modifier.weight(1f)
        ) {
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
                color = Color.Gray,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (isCurrent) {
                Text(
                    text = "Now playing",
                    color = Color.LightGray,
                    fontSize = 11.sp
                )
            }
        }

        IconButton(
            onClick = onRemove
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove",
                tint = Color.Gray
            )
        }
    }
}

private fun formatTime(
    milliseconds: Long
): String {
    if (milliseconds <= 0L) {
        return "0:00"
    }

    val totalSeconds = milliseconds / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L

    return "%d:%02d".format(
        minutes,
        seconds
    )
}