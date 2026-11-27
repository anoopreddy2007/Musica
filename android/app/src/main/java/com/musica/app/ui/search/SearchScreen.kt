package com.musica.app.ui.search

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.musica.app.data.local.SongCache
import com.musica.app.data.model.Song
import com.musica.app.data.remote.MusicaApiClient
import com.musica.app.data.repository.SearchRepository
import com.musica.app.ui.components.PlaylistPickerDialog
import com.musica.app.ui.components.SongRowItem
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.player.PlaybackViewModel

@Composable
fun SearchScreen(
    navController: NavController,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val searchViewModel: SearchViewModel = viewModel(
        factory = SearchViewModelFactory(
            repository = SearchRepository(MusicaApiClient.api),
            songCache = SongCache(context)
        )
    )

    val query by searchViewModel.query.collectAsState()
    val songs by searchViewModel.songs.collectAsState()
    val isLoading by searchViewModel.isLoading.collectAsState()
    val isLoadingMore by searchViewModel.isLoadingMore.collectAsState()
    val isOfflineCache by searchViewModel.isOfflineCache.collectAsState()
    val error by searchViewModel.error.collectAsState()
    val recentSearches by searchViewModel.recentSearches.collectAsState()

    val currentSong by playbackViewModel.currentSong.collectAsState()
    val isPlaying by playbackViewModel.isPlaying.collectAsState()
    val isPlaybackLoading by playbackViewModel.isLoading.collectAsState()
    val playbackError by playbackViewModel.error.collectAsState()

    var playlistPickerSong by remember { mutableStateOf<Song?>(null) }
    val listState = rememberLazyListState()

    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 4
        }
    }

    LaunchedEffect(shouldLoadMore, songs.size) {
        if (shouldLoadMore && songs.isNotEmpty()) {
            searchViewModel.loadMore()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Search",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(14.dp))

                SearchBar(
                    query = query,
                    onQueryChange = { searchViewModel.updateQuery(it) },
                    onSearchSubmit = {
                        focusManager.clearFocus()
                        searchViewModel.search()
                    },
                    onClear = { searchViewModel.clearSearch() }
                )
            }

            if (query.isBlank()) {
                item {
                    Text(
                        text = "Recent searches",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(recentSearches) { text ->
                    RecentSearch(
                        text = text,
                        onClick = {
                            focusManager.clearFocus()
                            searchViewModel.selectRecentSearch(text)
                        }
                    )
                }
            } else {
                if (isLoading && songs.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 30.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                color = Color.White
                            )
                        }
                    }
                }

                if (isOfflineCache) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1E1E1E))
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
                                text = "Offline — showing cached search results",
                                color = Color.LightGray,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                if (!error.isNullOrBlank()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF181818))
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "Search failed",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = error ?: "Unable to search right now",
                                color = Color.Gray,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { searchViewModel.search() }) {
                                Text("Retry")
                            }
                        }
                    }
                }

                if (!playbackError.isNullOrBlank()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF181818))
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "Playback failed",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = playbackError ?: "Unable to play this song",
                                color = Color.Gray,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                if (!isLoading && error == null && songs.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Songs",
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${songs.size} results",
                                color = Color.Gray,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                items(
                    items = songs,
                    key = { it.videoId }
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

                if (isLoadingMore) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        }
                    }
                }

                if (!isLoading && error == null && songs.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 30.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No songs found",
                                color = Color.Gray,
                                fontSize = 15.sp
                            )
                        }
                    }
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
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onClear: () -> Unit
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        placeholder = {
            Text(
                text = "What do you want to listen to?",
                color = Color.Gray
            )
        },
        leadingIcon = {
            IconButton(onClick = onSearchSubmit) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = Color.LightGray
                )
            }
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear search",
                        tint = Color.LightGray
                    )
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
        shape = RoundedCornerShape(15.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color(0xFF181818),
            unfocusedContainerColor = Color(0xFF181818),
            disabledContainerColor = Color(0xFF181818),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            cursorColor = Color.White,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun RecentSearch(
    text: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(0xFF202020)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = Color.LightGray,
                modifier = Modifier.size(19.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = text,
            color = Color.White,
            fontSize = 15.sp
        )
    }
}
