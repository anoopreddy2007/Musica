package com.musica.app.ui.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Shuffle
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
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.musica.app.data.model.Song
import com.musica.app.data.model.TopSong
import com.musica.app.data.repository.StatsPeriod
import com.musica.app.ui.player.PlaybackViewModel
import com.musica.app.ui.theme.DynamicAlbumColors
import com.musica.app.ui.theme.LocalAlbumTheme
import com.musica.app.util.ThumbnailUtils

@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val thumbPx = with(LocalDensity.current) { 48.dp.roundToPx() }
    val albumTheme = LocalAlbumTheme.current

    val topSongs by viewModel.top50Songs.collectAsState()
    val selectedPeriod by viewModel.selectedPeriod.collectAsState()
    val top50PlaylistId by viewModel.top50PlaylistId.collectAsState()
    val currentSong by playbackViewModel.currentSong.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.syncTop50Playlist()
    }

    val songs = remember(topSongs) {
        topSongs.map { song ->
            Song(
                videoId = song.videoId,
                title = song.title,
                artists = song.artists.split(",").map { it.trim() }.filter { it.isNotBlank() },
                album = song.album,
                duration = song.duration,
                thumbnail = song.thumbnail
            )
        }
    }

    val totalPlays = remember(topSongs) { topSongs.sumOf { it.playCount } }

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
                top = 10.dp,
                bottom = 165.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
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

                    Text(
                        text = "Statistics",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )

                    top50PlaylistId?.let { playlistId ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(albumTheme.surfaceElevated)
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    CircleShape
                                )
                                .clickable { navController.navigate("playlist/$playlistId") }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Top 50 Playlist",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            item(key = "periods") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatsPeriod.entries.forEach { period ->
                        val selected = period == selectedPeriod
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) albumTheme.accent
                                    else albumTheme.surfaceContainer
                                )
                                .clickable { viewModel.setPeriod(period) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = period.label,
                                color = if (selected) albumTheme.onAccent else Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            if (topSongs.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(albumTheme.surfaceContainer, RoundedCornerShape(16.dp))
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.QueryStats,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No listening stats yet",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Play a few songs to build your personalized Top 50 chart.",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                item(key = "metrics") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMetricCard(
                            label = "TOTAL PLAYS",
                            value = "$totalPlays",
                            subtitle = "${topSongs.size} ranked tracks",
                            surfaceColor = albumTheme.surfaceContainer,
                            modifier = Modifier.weight(1f)
                        )
                        StatMetricCard(
                            label = "#1 MOST PLAYED",
                            value = topSongs.firstOrNull()?.title.orEmpty(),
                            subtitle = "${topSongs.firstOrNull()?.playCount ?: 0} plays",
                            surfaceColor = albumTheme.surfaceContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(albumTheme.accent)
                                .clickable {
                                    if (songs.isNotEmpty()) {
                                        playbackViewModel.playSongs(songs = songs, shuffle = false)
                                        navController.navigate("now_playing")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Play All",
                                    tint = albumTheme.onAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Play all",
                                    color = albumTheme.onAccent,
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
                                .background(albumTheme.surfaceElevated)
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    CircleShape
                                )
                                .clickable {
                                    if (songs.isNotEmpty()) {
                                        playbackViewModel.playSongs(songs = songs, shuffle = true)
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

                item(key = "heading") {
                    Text(
                        text = "Your Top 50 Songs",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                itemsIndexed(
                    items = topSongs,
                    key = { _, item -> item.videoId }
                ) { index, song ->
                    TopSongCardRow(
                        position = index + 1,
                        song = song,
                        isCurrent = currentSong?.videoId == song.videoId,
                        albumTheme = albumTheme,
                        context = context,
                        thumbPx = thumbPx,
                        onClick = {
                            val queueSlice = songs.drop(index)
                            if (queueSlice.isNotEmpty()) {
                                playbackViewModel.playSongs(
                                    songs = queueSlice,
                                    shuffle = false
                                )
                                navController.navigate("now_playing")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatMetricCard(
    label: String,
    value: String,
    subtitle: String,
    surfaceColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(surfaceColor, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TopSongCardRow(
    position: Int,
    song: TopSong,
    isCurrent: Boolean,
    albumTheme: DynamicAlbumColors,
    context: android.content.Context,
    thumbPx: Int,
    onClick: () -> Unit
) {
    val highResThumb = remember(song.videoId, song.thumbnail) {
        ThumbnailUtils.toHighRes(song.thumbnail, song.videoId, targetSizePx = 240)
    }
    var thumbUrl by remember(highResThumb) { mutableStateOf(highResThumb) }

    val imageRequest = remember(thumbUrl, thumbPx) {
        ImageRequest.Builder(context)
            .data(thumbUrl)
            .size(thumbPx, thumbPx)
            .crossfade(false)
            .allowHardware(true)
            .build()
    }

    val rankColor = when (position) {
        1 -> Color(0xFFFFD54F)
        2 -> Color(0xFFE0E0E0)
        3 -> Color(0xFFFFAB91)
        else -> Color.White.copy(alpha = 0.65f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = if (isCurrent) albumTheme.surfaceElevated.copy(alpha = 0.9f) else albumTheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "#$position",
            color = rankColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(34.dp)
        )

        AsyncImage(
            model = imageRequest,
            contentDescription = song.title,
            onError = {
                val fallback = ThumbnailUtils.fallbackUrl(song.videoId)
                if (thumbUrl != fallback) thumbUrl = fallback
            },
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = if (isCurrent) albumTheme.accent else Color.White,
                fontSize = 14.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = song.artists,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .background(albumTheme.surfaceElevated, CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = if (song.playCount == 1) "1 play" else "${song.playCount} plays",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
