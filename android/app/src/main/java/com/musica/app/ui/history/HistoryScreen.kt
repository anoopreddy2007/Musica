package com.musica.app.ui.history

import android.text.format.DateUtils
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.musica.app.data.local.HistoryEntity
import com.musica.app.data.local.toSong
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.player.PlaybackViewModel
import com.musica.app.util.ThumbnailUtils
import java.util.Calendar

private enum class HistoryBucket(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    EARLIER("Earlier")
}

@Composable
fun HistoryScreen(
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController
) {
    val history by libraryViewModel.history.collectAsState()
    var showClearConfirm by remember { mutableStateOf(false) }

    val uniqueSongs = remember(history) {
        history.map { it.toSong() }.distinctBy { it.videoId }
    }

    val groupedHistory = remember(history) {
        val nowCal = Calendar.getInstance()
        val todayYear = nowCal.get(Calendar.YEAR)
        val todayDay = nowCal.get(Calendar.DAY_OF_YEAR)

        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayYear = yesterdayCal.get(Calendar.YEAR)
        val yesterdayDay = yesterdayCal.get(Calendar.DAY_OF_YEAR)

        history.groupBy { item ->
            val cal = Calendar.getInstance().apply { timeInMillis = item.playedAt }
            val y = cal.get(Calendar.YEAR)
            val d = cal.get(Calendar.DAY_OF_YEAR)
            when {
                y == todayYear && d == todayDay -> HistoryBucket.TODAY
                y == yesterdayYear && d == yesterdayDay -> HistoryBucket.YESTERDAY
                else -> HistoryBucket.EARLIER
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 165.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ==========================================
            // TOP HEADER
            // ==========================================
            item {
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
                            text = "History",
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (history.isNotEmpty()) {
                            Text(
                                text = if (history.size == 1) "1 play recorded" else "${history.size} plays recorded",
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 12.sp
                            )
                        }
                    }

                    if (history.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    CircleShape
                                )
                                .clickable { showClearConfirm = true }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "Clear history",
                                    tint = Color(0xFFFF8A80),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Clear all",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (history.isEmpty()) {
                // ==========================================
                // EMPTY STATE
                // ==========================================
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "No listening history yet",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Songs you play will appear here chronologically.",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                // ==========================================
                // PLAY ALL / SHUFFLE PILLS
                // ==========================================
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .clickable {
                                    if (uniqueSongs.isNotEmpty()) {
                                        playbackViewModel.playSongs(
                                            songs = uniqueSongs,
                                            shuffle = false
                                        )
                                        navController.navigate("now_playing")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play all",
                                    tint = Color.Black,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Play all",
                                    color = Color.Black,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                    CircleShape
                                )
                                .clickable {
                                    if (uniqueSongs.isNotEmpty()) {
                                        playbackViewModel.playSongs(
                                            songs = uniqueSongs,
                                            shuffle = true
                                        )
                                        navController.navigate("now_playing")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Shuffle,
                                    contentDescription = "Shuffle",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Shuffle",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // ==========================================
                // GROUPED HISTORY SECTIONS
                // ==========================================
                HistoryBucket.entries.forEach { bucket ->
                    val bucketItems = groupedHistory[bucket].orEmpty()
                    if (bucketItems.isNotEmpty()) {
                        item(key = "header_${bucket.name}") {
                            Text(
                                text = bucket.label.uppercase(),
                                color = Color.White.copy(alpha = 0.58f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }

                        items(
                            items = bucketItems,
                            key = { "hist_${it.id}" }
                        ) { historyItem ->
                            HistoryCardRow(
                                historyItem = historyItem,
                                onClick = {
                                    playbackViewModel.playSong(historyItem.toSong())
                                    navController.navigate("now_playing")
                                },
                                onDelete = {
                                    libraryViewModel.deleteHistoryItem(historyItem.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear listening history?") },
            text = { Text("All listening history will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        libraryViewModel.clearHistory()
                        showClearConfirm = false
                    }
                ) {
                    Text("Clear", color = Color(0xFFFF6B6B))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HistoryCardRow(
    historyItem: HistoryEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val highResThumb = remember(historyItem.videoId, historyItem.thumbnail) {
        ThumbnailUtils.toHighRes(historyItem.thumbnail, historyItem.videoId, targetSizePx = 300)
    }
    var thumbModel by remember(highResThumb) { mutableStateOf<Any?>(highResThumb) }

    val relativeTime = remember(historyItem.playedAt) {
        DateUtils.getRelativeTimeSpanString(
            historyItem.playedAt,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        ).toString()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(
                BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = thumbModel,
            contentDescription = historyItem.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(historyItem.videoId)
                if (thumbModel != fallback) thumbModel = fallback
            },
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(9.dp)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = historyItem.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = buildString {
                    append(historyItem.artists)
                    append(" • ")
                    append(relativeTime)
                },
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove from history",
                tint = Color.White.copy(alpha = 0.52f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}