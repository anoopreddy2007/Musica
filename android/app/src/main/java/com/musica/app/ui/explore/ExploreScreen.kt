package com.musica.app.ui.explore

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.musica.app.data.local.SongCache
import com.musica.app.data.model.Song
import com.musica.app.data.remote.MusicaApiClient
import com.musica.app.data.repository.SearchRepository
import com.musica.app.navigation.Screen
import com.musica.app.ui.components.PlaylistPickerDialog
import com.musica.app.ui.components.SongRowItem
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.player.PlaybackViewModel
import kotlinx.coroutines.launch

private val moodsAndMoments = listOf(
    "Chill",
    "Commute",
    "Energize",
    "Feel-good",
    "Focus",
    "Gaming",
    "Party",
    "Sad"
)

private val exploreTopTabs = listOf("Explore", "Suggestions", "Album")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    navController: NavController,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val searchRepository = remember { SearchRepository(MusicaApiClient.api) }
    val exploreViewModel: ExploreViewModel = viewModel(
        factory = ExploreViewModelFactory(
            repository = searchRepository,
            songCache = SongCache(context)
        )
    )

    val selectedCategory by exploreViewModel.selectedCategory.collectAsState()
    val categorySongs by exploreViewModel.songs.collectAsState()
    val isCategoryLoading by exploreViewModel.isLoading.collectAsState()
    val isRefreshing by exploreViewModel.isRefreshing.collectAsState()
    val isOfflineCache by exploreViewModel.isOfflineCache.collectAsState()
    val categoryError by exploreViewModel.error.collectAsState()

    val currentSong by playbackViewModel.currentSong.collectAsState()
    val isPlaying by playbackViewModel.isPlaying.collectAsState()
    val isPlaybackLoading by playbackViewModel.isLoading.collectAsState()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var selectedMoodLabel by remember { mutableStateOf<String?>(null) }
    var moodSongs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var isMoodLoading by remember { mutableStateOf(false) }
    var moodError by remember { mutableStateOf<String?>(null) }
    var moodFetchTrigger by remember { mutableIntStateOf(0) }

    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }

    val activeSongs = if (selectedMoodLabel != null) moodSongs else categorySongs
    val activeLoading = if (selectedMoodLabel != null) isMoodLoading else isCategoryLoading
    val activeError = if (selectedMoodLabel != null) moodError else categoryError
    val activeTitle = selectedMoodLabel ?: selectedCategory.label

    // Fetch songs directly whenever a Moods & Moments tile (e.g., Gaming) is selected
    LaunchedEffect(selectedMoodLabel, moodFetchTrigger) {
        val mood = selectedMoodLabel ?: return@LaunchedEffect
        isMoodLoading = true
        moodError = null
        try {
            val query = when (mood.lowercase()) {
                "gaming" -> "gaming music playlist"
                "focus" -> "focus study lofi music"
                "commute" -> "commute drive hits music"
                "energize" -> "workout energize upbeat music"
                "feel-good" -> "feel good happy hits music"
                "party" -> "party dance hits music"
                "sad" -> "sad emotional songs"
                "chill" -> "chill vibes music"
                else -> "$mood music"
            }
            val result = searchRepository.searchSongs(query)
            moodSongs = result.getOrElse { emptyList() }
            if (moodSongs.isEmpty() && result.isFailure) {
                moodError = result.exceptionOrNull()?.message ?: "Unable to load $mood songs"
            }
        } catch (e: Exception) {
            moodError = e.message ?: "Unable to load $mood songs"
        } finally {
            isMoodLoading = false
        }
    }

    // Index of the results header item in LazyColumn:
    // 0 = SearchBar, 1 = TopTabs, 2 = ForYou, 3 = MoodsAndMoments, 4 = ResultsHeader / Loader
    val resultsSectionIndex = 4

    fun scrollToResults() {
        scope.launch {
            listState.animateScrollToItem(index = resultsSectionIndex)
        }
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing || isMoodLoading,
        onRefresh = {
            if (selectedMoodLabel != null) {
                moodFetchTrigger++
            } else {
                exploreViewModel.refresh()
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .statusBarsPadding()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 165.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Item 0: PILL SEARCH BAR ("Search YouTube Music...")
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(
                            BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            CircleShape
                        )
                        .clickable { navController.navigate(Screen.Search.route) }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(21.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = "Search YouTube Music...",
                        color = Color.White.copy(alpha = 0.58f),
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Icon(
                        imageVector = Icons.Default.Public,
                        contentDescription = "Explore",
                        tint = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Item 1: TOP UNDERLINE TABS (Explore / Suggestions / Album)
            item {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        exploreTopTabs.forEachIndexed { index, tab ->
                            val isSelected = selectedTabIndex == index
                            Column(
                                modifier = Modifier
                                    .clickable {
                                        selectedTabIndex = index
                                        if (index == 2) {
                                            navController.navigate(Screen.Search.route)
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = tab,
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.62f),
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .width(34.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) Color.White else Color.Transparent
                                        )
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.10f))
                    )
                }
            }

            // Item 2: "FOR YOU" 2-COLUMN TILE GRID
            item {
                Text(
                    text = "For you",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                val categoryPairs = exploreViewModel.categories.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    categoryPairs.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { category ->
                                val isSelected =
                                    selectedMoodLabel == null && category.id == selectedCategory.id
                                ExploreGridTile(
                                    label = category.label,
                                    selected = isSelected,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        selectedMoodLabel = null
                                        exploreViewModel.selectCategory(category)
                                        scrollToResults()
                                    }
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Item 3: "MOODS AND MOMENTS" 2-COLUMN TILE GRID
            item {
                Text(
                    text = "Moods and moments",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                val moodPairs = moodsAndMoments.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    moodPairs.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { mood ->
                                val isSelected = selectedMoodLabel == mood
                                ExploreGridTile(
                                    label = mood,
                                    selected = isSelected,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val matched = exploreViewModel.categories.firstOrNull {
                                            it.label.equals(mood, ignoreCase = true)
                                        }
                                        if (matched != null) {
                                            selectedMoodLabel = null
                                            exploreViewModel.selectCategory(matched)
                                        } else {
                                            if (selectedMoodLabel == mood) {
                                                moodFetchTrigger++
                                            } else {
                                                moodSongs = emptyList()
                                                selectedMoodLabel = mood
                                            }
                                        }
                                        scrollToResults()
                                    }
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Item 4+: RESULTS HEADER & TRACKS
            item(key = "results_header") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (selectedMoodLabel == null && isOfflineCache) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = Color.LightGray,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Offline — showing cached ${selectedCategory.label} songs",
                                color = Color.LightGray,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeTitle,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (activeSongs.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .clickable {
                                            playbackViewModel.playSongs(activeSongs, shuffle = false)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.Black,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Play all",
                                            color = Color.Black,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .border(
                                            BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                            CircleShape
                                        )
                                        .clickable {
                                            playbackViewModel.playSongs(activeSongs, shuffle = true)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Shuffle,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Shuffle",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (activeLoading && activeSongs.isEmpty()) {
                item(key = "results_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
            } else if (!activeError.isNullOrBlank() && activeSongs.isEmpty()) {
                item(key = "results_error") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = activeError,
                            color = Color.LightGray,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                if (selectedMoodLabel != null) {
                                    moodFetchTrigger++
                                } else {
                                    exploreViewModel.refresh()
                                }
                            }
                        ) {
                            Text("Retry")
                        }
                    }
                }
            } else {
                items(
                    items = activeSongs,
                    key = { "${activeTitle}_${it.videoId}" }
                ) { song ->
                    SongRowItem(
                        song = song,
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel,
                        isCurrentSong = currentSong?.videoId == song.videoId,
                        isPlaying = isPlaying,
                        isPlaybackLoading = isPlaybackLoading,
                        onAddToPlaylist = { playlistPickerSong = it }
                    )
                }
            }
        }
    }

    playlistPickerSong?.let { songToAdd ->
        PlaylistPickerDialog(
            song = songToAdd,
            libraryViewModel = libraryViewModel,
            onDismiss = { playlistPickerSong = null }
        )
    }
}

@Composable
private fun ExploreGridTile(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) {
                    Color.White.copy(alpha = 0.22f)
                } else {
                    Color.White.copy(alpha = 0.08f)
                }
            )
            .border(
                BorderStroke(
                    1.dp,
                    if (selected) Color.White.copy(alpha = 0.35f)
                    else Color.White.copy(alpha = 0.08f)
                ),
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}