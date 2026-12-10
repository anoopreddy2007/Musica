package com.musica.app.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.musica.app.data.model.Song
import com.musica.app.data.repository.LyricsRepository
import com.musica.app.data.repository.SongLyrics
import com.musica.app.ui.theme.DynamicAlbumColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SyncedLyricsView(
    song: Song,
    currentPositionMs: Long,
    durationMs: Long,
    albumTheme: DynamicAlbumColors,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    var lyrics by remember(song.videoId) { mutableStateOf<SongLyrics?>(null) }
    var isLoading by remember(song.videoId) { mutableStateOf(true) }
    var syncOffsetMs by remember(song.videoId) { mutableLongStateOf(0L) }
    var lastAutoAlignedKey by remember(song.videoId) { mutableStateOf("") }

    // Re-fetch once real ExoPlayer durationMs is available so studio vs music-video LRCs match accurately
    LaunchedEffect(song.videoId, durationMs > 0L) {
        isLoading = lyrics == null
        val fetched = LyricsRepository.getLyrics(song, durationMs)
        lyrics = fetched
        isLoading = false
    }

    val activeCandidate = lyrics?.candidates?.firstOrNull()
    val activeSyncedLines = activeCandidate?.syncedLines ?: lyrics?.syncedLines.orEmpty()

    // Automatically compensate for music video intro/outro duration differences (3s to 35s)
    LaunchedEffect(activeCandidate?.id, durationMs) {
        val candDurSec = activeCandidate?.durationSec ?: 0
        val alignKey = "${activeCandidate?.id}_${durationMs / 1000L}"
        if (candDurSec > 0 && durationMs > 0L && lastAutoAlignedKey != alignKey) {
            lastAutoAlignedKey = alignKey
            val lrcDurMs = candDurSec * 1000L
            val diffMs = lrcDurMs - durationMs
            syncOffsetMs = if (diffMs in -35_000L..-3_000L || diffMs in 3_000L..35_000L) {
                diffMs
            } else {
                0L
            }
        }
    }

    val activeIndex = remember(activeSyncedLines, currentPositionMs, syncOffsetMs) {
        if (activeSyncedLines.isEmpty()) return@remember -1

        // 80ms lookahead compensates for Compose frame rendering latency
        val adjustedPos = currentPositionMs + syncOffsetMs + 80L
        var low = 0
        var high = activeSyncedLines.lastIndex
        var result = -1

        while (low <= high) {
            val mid = (low + high) ushr 1
            if (activeSyncedLines[mid].timestampMs <= adjustedPos) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        result
    }

    // Center the active lyric line vertically inside the lyrics card
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0 && !listState.isScrollInProgress) {
            val viewportHeight = listState.layoutInfo.viewportSize.height
            val visibleItem = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == activeIndex }
            val itemHeight = visibleItem?.size ?: 64
            val centerOffset = -((viewportHeight - itemHeight) / 2).coerceAtLeast(0)

            listState.animateScrollToItem(
                index = activeIndex,
                scrollOffset = centerOffset
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(albumTheme.surfaceContainer.copy(alpha = 0.85f))
            .border(
                BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val isCompact = maxHeight < 240.dp

        when {
            isLoading -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Loading lyrics...",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp
                    )
                }
            }

            lyrics == null || lyrics?.isEmpty == true -> {
                Text(
                    text = "No lyrics available for this song",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }

            activeSyncedLines.isNotEmpty() -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Subtle timing offset nudge bar (-0.5s / +0.5s)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hold line to sync",
                            color = Color.White.copy(alpha = 0.42f),
                            fontSize = 10.sp
                        )

                        val offsetLabel = when {
                            syncOffsetMs == 0L -> "Sync"
                            syncOffsetMs > 0L -> "+${"%.1f".format(syncOffsetMs / 1000f)}s"
                            else -> "${"%.1f".format(syncOffsetMs / 1000f)}s"
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.35f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "-0.5s",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        syncOffsetMs -= 500L
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            Text(
                                text = offsetLabel,
                                color = if (syncOffsetMs != 0L) albumTheme.accent else Color.White.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clickable { syncOffsetMs = 0L }
                                    .padding(horizontal = 2.dp, vertical = 2.dp)
                            )
                            Text(
                                text = "+0.5s",
                                color = Color.White.copy(alpha = 0.75f),
                                fontSize = 11.sp,
                                modifier = Modifier
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        syncOffsetMs += 500L
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = if (isCompact) 14.dp else 36.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
                    ) {
                        itemsIndexed(
                            items = activeSyncedLines,
                            key = { index, line -> "${line.timestampMs}_$index" }
                        ) { index, line ->
                            val isActive = index == activeIndex
                            val isPast = activeIndex >= 0 && index < activeIndex

                            val textColor by animateColorAsState(
                                targetValue = when {
                                    isActive -> Color.White
                                    isPast -> Color.White.copy(alpha = 0.45f)
                                    else -> Color.White.copy(alpha = 0.35f)
                                },
                                animationSpec = tween(durationMillis = 160),
                                label = "lyric_line_color"
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isActive) {
                                            Color.White.copy(alpha = 0.14f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val seekTarget = (line.timestampMs - syncOffsetMs).coerceAtLeast(0L)
                                            onSeekTo(seekTarget)
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            syncOffsetMs = line.timestampMs - currentPositionMs
                                        }
                                    )
                                    .padding(
                                        horizontal = 10.dp,
                                        vertical = if (isCompact) 5.dp else 8.dp
                                    )
                            ) {
                                Text(
                                    text = line.text,
                                    color = textColor,
                                    fontSize = when {
                                        isActive && isCompact -> 17.sp
                                        isActive -> 20.sp
                                        isCompact -> 14.sp
                                        else -> 17.sp
                                    },
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                    lineHeight = when {
                                        isActive && isCompact -> 22.sp
                                        isActive -> 26.sp
                                        isCompact -> 19.sp
                                        else -> 23.sp
                                    }
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                val plainLines = lyrics!!.plainLines
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = if (isCompact) 10.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
                ) {
                    item {
                        Text(
                            text = "Plain lyrics (time-sync unavailable)",
                            color = albumTheme.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    itemsIndexed(plainLines) { _, line ->
                        Text(
                            text = line,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = if (isCompact) 14.sp else 16.sp,
                            lineHeight = if (isCompact) 20.sp else 22.sp
                        )
                    }
                }
            }
        }
    }
}