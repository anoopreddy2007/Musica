package com.musica.app.ui.library

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArtTrack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.musica.app.data.local.CsvHelper
import com.musica.app.data.local.CsvImportSummary
import com.musica.app.data.local.CsvParseResult
import com.musica.app.data.local.PlaylistEntity
import com.musica.app.data.local.toSong
import com.musica.app.navigation.Screen
import com.musica.app.ui.components.PlaylistCoverImage
import kotlinx.coroutines.launch

private data class LibraryAction(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: String
)

private val actions = listOf(
    LibraryAction(
        title = "Liked Songs",
        subtitle = "Your favorite music",
        icon = Icons.Default.Favorite,
        route = "liked_songs"
    ),
    LibraryAction(
        title = "History",
        subtitle = "Recently played",
        icon = Icons.Default.History,
        route = "history"
    ),
    LibraryAction(
        title = "Stats",
        subtitle = "Your listening statistics",
        icon = Icons.Default.QueryStats,
        route = "stats"
    )
)

@Composable
fun LibraryScreen(
    navController: NavController,
    libraryViewModel: LibraryViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playlists by libraryViewModel.playlists.collectAsStateWithLifecycle()

    var showCreateDialog by remember { mutableStateOf(false) }
    var createName by remember { mutableStateOf("") }

    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    var deleteTarget by remember { mutableStateOf<PlaylistEntity?>(null) }

    var pendingCsvImport by remember { mutableStateOf<CsvParseResult?>(null) }
    var importPlaylistName by remember { mutableStateOf("") }
    var importSummary by remember { mutableStateOf<CsvImportSummary?>(null) }

    // URL Playlist Import state (YouTube & Spotify)
    var showUrlImportDialog by remember { mutableStateOf(false) }
    var playlistUrlInput by remember { mutableStateOf("") }
    var urlCustomNameInput by remember { mutableStateOf("") }
    var isImportingFromUrl by remember { mutableStateOf(false) }
    var urlImportProgress by remember { mutableStateOf("") }
    var urlImportSummary by remember { mutableStateOf<UrlPlaylistImportSummary?>(null) }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val parsed = CsvHelper.parsePlaylistCsv(context, uri)
            pendingCsvImport = parsed
            importPlaylistName = "Imported Playlist"
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Import failed: ${e.message ?: "Invalid CSV"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 145.dp
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // ==========================================
            // HEADER
            // ==========================================

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Library",
                        color = Color.White,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row {
                        IconButton(
                            onClick = {
                                playlistUrlInput = ""
                                urlCustomNameInput = ""
                                showUrlImportDialog = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = "Import playlist from YouTube or Spotify link",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = {
                                csvImportLauncher.launch(
                                    arrayOf(
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "application/csv",
                                        "text/plain"
                                    )
                                )
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = "Import CSV playlist",
                                tint = Color.White
                            )
                        }

                        IconButton(
                            onClick = { navController.navigate(Screen.Settings.route) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // ==========================================
            // QUICK ACTIONS
            // ==========================================

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(actions) { action ->
                        LibraryActionCard(
                            action = action,
                            onClick = {
                                navController.navigate(action.route)
                            }
                        )
                    }
                }
            }

            // ==========================================
            // FILTER TABS
            // ==========================================

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    LibraryTab(text = "Playlists", selected = true)
                    LibraryTab(text = "Songs", selected = false)
                    LibraryTab(text = "Albums", selected = false)
                    LibraryTab(text = "Artists", selected = false)
                    LibraryTab(text = "Local", selected = false)
                }
            }

            // ==========================================
            // PLAYLIST HEADER
            // ==========================================

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Playlists",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )

                    IconButton(
                        onClick = {
                            createName = ""
                            showCreateDialog = true
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Create playlist",
                            tint = Color.White
                        )
                    }
                }
            }

            // ==========================================
            // REAL ROOM PLAYLISTS
            // ==========================================

            if (playlists.isEmpty()) {
                item {
                    EmptyPlaylistCard(
                        onClick = {
                            createName = ""
                            showCreateDialog = true
                        }
                    )
                }
            } else {
                items(
                    items = playlists,
                    key = { playlist -> playlist.id }
                ) { playlist ->
                    val playlistSongs by remember(playlist.id) {
                        libraryViewModel.getPlaylistSongs(playlist.id)
                    }.collectAsStateWithLifecycle(initialValue = emptyList())

                    val firstSong = remember(playlistSongs) {
                        playlistSongs.firstOrNull()?.toSong()
                    }

                    PlaylistRow(
                        playlistName = playlist.name,
                        songCount = playlistSongs.size,
                        firstSong = firstSong,
                        onClick = {
                            navController.navigate("playlist/${playlist.id}")
                        },
                        onRename = {
                            renameTarget = playlist
                            renameText = playlist.name
                        },
                        onDelete = {
                            deleteTarget = playlist
                        }
                    )
                }
            }

            // ==========================================
            // YOUR MUSIC
            // ==========================================

            item {
                Text(
                    text = "Your music",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                MusicCategoryGrid(
                    onSongsClick = { },
                    onAlbumsClick = { },
                    onArtistsClick = { },
                    onLocalClick = { }
                )
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create playlist") },
            text = {
                OutlinedTextField(
                    value = createName,
                    onValueChange = { if (it.length <= 80) createName = it },
                    label = { Text("Playlist name (1–80 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = createName.trim().isNotEmpty(),
                    onClick = {
                        libraryViewModel.createPlaylist(createName.trim())
                        showCreateDialog = false
                    }
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // ==========================================
    // IMPORT FROM YOUTUBE / SPOTIFY LINK DIALOG
    // ==========================================

    if (showUrlImportDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isImportingFromUrl) {
                    showUrlImportDialog = false
                }
            },
            title = { Text("Import from Playlist Link") },
            text = {
                Column {
                    Text(
                        text = "Paste a public YouTube, YouTube Music, or Spotify playlist URL.",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = playlistUrlInput,
                        onValueChange = { playlistUrlInput = it },
                        label = { Text("Playlist URL") },
                        placeholder = { Text("https://open.spotify.com/playlist/...") },
                        singleLine = true,
                        enabled = !isImportingFromUrl,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = urlCustomNameInput,
                        onValueChange = { if (it.length <= 80) urlCustomNameInput = it },
                        label = { Text("Custom name (optional)") },
                        singleLine = true,
                        enabled = !isImportingFromUrl,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isImportingFromUrl) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                            Text(
                                text = urlImportProgress.ifBlank { "Importing..." },
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = playlistUrlInput.trim().isNotEmpty() && !isImportingFromUrl,
                    onClick = {
                        val url = playlistUrlInput.trim()
                        val customName = urlCustomNameInput.trim().takeIf { it.isNotEmpty() }
                        isImportingFromUrl = true
                        urlImportProgress = "Connecting..."
                        scope.launch {
                            val result = libraryViewModel.importPlaylistFromUrl(
                                url = url,
                                customPlaylistName = customName,
                                onProgress = { status -> urlImportProgress = status }
                            )
                            isImportingFromUrl = false
                            showUrlImportDialog = false
                            result.fold(
                                onSuccess = { summary ->
                                    urlImportSummary = summary
                                },
                                onFailure = { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Playlist import failed",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            )
                        }
                    }
                ) {
                    Text(if (isImportingFromUrl) "Importing..." else "Import")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isImportingFromUrl,
                    onClick = { showUrlImportDialog = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    urlImportSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = { urlImportSummary = null },
            title = { Text("${summary.source} Import Complete") },
            text = {
                Text(
                    "Created \"${summary.playlistName}\"\n\nAdded: ${summary.added}\nSkipped (duplicates/limit): ${summary.skipped}\nUnmatched/Failed: ${summary.failed}"
                )
            },
            confirmButton = {
                Button(onClick = { urlImportSummary = null }) {
                    Text("OK")
                }
            }
        )
    }

    renameTarget?.let { playlist ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename playlist") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { if (it.length <= 80) renameText = it },
                    label = { Text("Playlist name (1–80 chars)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = renameText.trim().isNotEmpty(),
                    onClick = {
                        libraryViewModel.renamePlaylist(playlist.id, renameText.trim())
                        renameTarget = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    deleteTarget?.let { playlist ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete playlist?") },
            text = { Text("\"${playlist.name}\" will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        libraryViewModel.deletePlaylist(playlist.id)
                        deleteTarget = null
                    }
                ) {
                    Text("Delete", color = Color(0xFFFF6B6B))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingCsvImport?.let { parsed ->
        AlertDialog(
            onDismissRequest = { pendingCsvImport = null },
            title = { Text("Import CSV as playlist") },
            text = {
                Column {
                    Text("Found ${parsed.songs.size} valid songs (${parsed.failedRows} invalid rows).")
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = importPlaylistName,
                        onValueChange = { if (it.length <= 80) importPlaylistName = it },
                        label = { Text("Playlist name (1–80 chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = importPlaylistName.trim().isNotEmpty(),
                    onClick = {
                        val name = importPlaylistName.trim()
                        pendingCsvImport = null
                        scope.launch {
                            try {
                                val summary = libraryViewModel.importCsvAsNewPlaylist(
                                    playlistName = name,
                                    songs = parsed.songs,
                                    failedRows = parsed.failedRows
                                )
                                importSummary = summary
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    e.message ?: "Import failed",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                ) {
                    Text("Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCsvImport = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    importSummary?.let { summary ->
        AlertDialog(
            onDismissRequest = { importSummary = null },
            title = { Text("CSV Import Complete") },
            text = {
                Text(
                    "Added: ${summary.added}\nSkipped (duplicates/limit): ${summary.skipped}\nFailed (missing videoId): ${summary.failed}"
                )
            },
            confirmButton = {
                Button(onClick = { importSummary = null }) {
                    Text("OK")
                }
            }
        )
    }
}

// =====================================================
// ACTION CARD
// =====================================================

@Composable
private fun LibraryActionCard(
    action: LibraryAction,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(155.dp)
            .height(100.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF181818))
            .clickable { onClick() }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(
            imageVector = action.icon,
            contentDescription = action.title,
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )

        Column {
            Text(
                text = action.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = action.subtitle,
                color = Color.Gray,
                fontSize = 11.sp
            )
        }
    }
}

// =====================================================
// TAB
// =====================================================

@Composable
private fun LibraryTab(
    text: String,
    selected: Boolean
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (selected) Color.White else Color(0xFF181818)
            )
            .clickable { }
            .padding(horizontal = 17.dp, vertical = 9.dp)
    ) {
        Text(
            text = text,
            color = if (selected) Color.Black else Color.LightGray,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

// =====================================================
// PLAYLIST ROW (FIRST SONG ARTWORK AS COVER)
// =====================================================

@Composable
private fun PlaylistRow(
    playlistName: String,
    songCount: Int,
    firstSong: com.musica.app.data.model.Song?,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlaylistCoverImage(
            firstSong = firstSong,
            contentDescription = playlistName,
            size = 64.dp,
            cornerRadius = 9.dp,
            iconSize = 28.dp
        )

        Spacer(modifier = Modifier.width(13.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = playlistName,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = if (songCount == 1) "1 song" else "$songCount songs",
                color = Color.Gray,
                fontSize = 13.sp
            )
        }

        Box {
            IconButton(
                onClick = { showMenu = true }
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Playlist options",
                    tint = Color.LightGray
                )
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Rename") },
                    onClick = {
                        showMenu = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = Color(0xFFFF6B6B)) },
                    onClick = {
                        showMenu = false
                        onDelete()
                    }
                )
            }
        }
    }
}

// =====================================================
// EMPTY PLAYLIST
// =====================================================

@Composable
private fun EmptyPlaylistCard(
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF181818))
            .clickable { onClick() }
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.LibraryMusic,
            contentDescription = null,
            tint = Color.LightGray,
            modifier = Modifier.size(34.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "No playlists yet",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = "Tap here to create your first playlist",
            color = Color.Gray,
            fontSize = 13.sp
        )
    }
}

// =====================================================
// MUSIC CATEGORY GRID
// =====================================================

@Composable
private fun MusicCategoryGrid(
    onSongsClick: () -> Unit,
    onAlbumsClick: () -> Unit,
    onArtistsClick: () -> Unit,
    onLocalClick: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MusicCategory(
                title = "Songs",
                icon = Icons.Default.MusicNote,
                modifier = Modifier.weight(1f),
                onClick = onSongsClick
            )

            MusicCategory(
                title = "Albums",
                icon = Icons.Default.Album,
                modifier = Modifier.weight(1f),
                onClick = onAlbumsClick
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MusicCategory(
                title = "Artists",
                icon = Icons.Default.Person,
                modifier = Modifier.weight(1f),
                onClick = onArtistsClick
            )

            MusicCategory(
                title = "Local",
                icon = Icons.Default.ArtTrack,
                modifier = Modifier.weight(1f),
                onClick = onLocalClick
            )
        }
    }
}

// =====================================================
// MUSIC CATEGORY
// =====================================================

@Composable
private fun MusicCategory(
    title: String,
    icon: ImageVector,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(72.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0xFF181818))
            .clickable { onClick() }
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = Color.LightGray,
            modifier = Modifier.size(25.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

// =====================================================
// MINI PLAYER
// =====================================================

@Composable
private fun LibraryMiniPlayer(
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF181818))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF292929)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color.LightGray
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = "Nothing playing",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = "Choose a song to start listening",
                color = Color.Gray,
                fontSize = 11.sp
            )
        }

        IconButton(
            onClick = { }
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Play",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}