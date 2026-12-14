package com.musica.app.ui.library

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.musica.app.data.local.CsvHelper
import com.musica.app.data.local.CsvImportSummary
import com.musica.app.data.local.CsvParseResult
import com.musica.app.data.local.PlaylistEntity
import com.musica.app.data.local.toSong
import com.musica.app.data.model.Song
import com.musica.app.navigation.Screen
import com.musica.app.ui.components.PlaylistCoverImage
import kotlinx.coroutines.launch

private enum class PlaylistSortBy(val label: String) {
    DATE_ADDED("Date added"),
    NAME("Name")
}

@Composable
fun LibraryScreen(
    navController: NavController,
    libraryViewModel: LibraryViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playlists by libraryViewModel.playlists.collectAsStateWithLifecycle()
    val downloadedSongs by libraryViewModel.downloadedSongs.collectAsStateWithLifecycle()

    var sortBy by remember { mutableStateOf(PlaylistSortBy.DATE_ADDED) }
    var sortAscending by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var createName by remember { mutableStateOf("") }

    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    var deleteTarget by remember { mutableStateOf<PlaylistEntity?>(null) }

    var pendingCsvImport by remember { mutableStateOf<CsvParseResult?>(null) }
    var importPlaylistName by remember { mutableStateOf("") }
    var importSummary by remember { mutableStateOf<CsvImportSummary?>(null) }

    var showUrlImportDialog by remember { mutableStateOf(false) }
    var playlistUrlInput by remember { mutableStateOf("") }
    var urlCustomNameInput by remember { mutableStateOf("") }
    var isImportingFromUrl by remember { mutableStateOf(false) }
    var urlImportProgress by remember { mutableStateOf("") }
    var urlImportSummary by remember { mutableStateOf<UrlPlaylistImportSummary?>(null) }

    val sortedPlaylists = remember(playlists, sortBy, sortAscending) {
        when (sortBy) {
            PlaylistSortBy.DATE_ADDED -> {
                if (sortAscending) playlists.sortedBy { it.createdAt }
                else playlists.sortedByDescending { it.createdAt }
            }
            PlaylistSortBy.NAME -> {
                if (sortAscending) playlists.sortedBy { it.name.lowercase() }
                else playlists.sortedByDescending { it.name.lowercase() }
            }
        }
    }

    val playlistPairs = remember(sortedPlaylists) {
        sortedPlaylists.chunked(2)
    }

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
            .background(Color.Transparent)
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 165.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "library_header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Library",
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { navController.navigate(Screen.History.route) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "History",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }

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
                                tint = Color.White.copy(alpha = 0.85f)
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
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }

                        IconButton(
                            onClick = { navController.navigate(Screen.Settings.route) }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            item(key = "library_sort_row", contentType = "sort_row") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(
                                    BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { showSortMenu = true }
                                .padding(start = 14.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = sortBy.label,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Choose sort option",
                                tint = Color.White.copy(alpha = 0.75f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            PlaylistSortBy.entries.forEach { option ->
                                val isSelected = sortBy == option
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        if (sortBy != option) {
                                            sortBy = option
                                            sortAscending = (option == PlaylistSortBy.NAME)
                                        }
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable { sortAscending = !sortAscending },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (sortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = "Sort order",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            item(key = "library_quick_tiles_1", contentType = "quick_tiles") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LibraryQuickTile(
                        title = "Liked",
                        icon = Icons.Default.Favorite,
                        iconTint = Color(0xFFFF6B81),
                        modifier = Modifier.weight(1f),
                        onClick = { navController.navigate(Screen.LikedSongs.route) }
                    )
                    LibraryQuickTile(
                        title = if (downloadedSongs.isNotEmpty()) "Downloads (${downloadedSongs.size})" else "Downloads",
                        icon = Icons.Default.DownloadDone,
                        iconTint = Color(0xFF4ADE80),
                        modifier = Modifier.weight(1f),
                        onClick = { navController.navigate("downloads") }
                    )
                }
            }

            item(key = "library_quick_tiles_2", contentType = "quick_tiles") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LibraryQuickTile(
                        title = "My top 50",
                        icon = Icons.Default.QueryStats,
                        iconTint = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = { navController.navigate(Screen.Stats.route) }
                    )
                    LibraryQuickTile(
                        title = "New playlist",
                        icon = Icons.Default.Add,
                        iconTint = Color.White,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            createName = ""
                            showCreateDialog = true
                        }
                    )
                }
            }

            item(key = "playlists_header", contentType = "section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Playlists",
                        color = Color.White,
                        fontSize = 22.sp,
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

            if (playlistPairs.isEmpty()) {
                item(key = "playlists_empty", contentType = "empty") {
                    EmptyPlaylistCard(
                        onClick = {
                            createName = ""
                            showCreateDialog = true
                        }
                    )
                }
            } else {
                items(
                    items = playlistPairs,
                    key = { pair -> pair.joinToString("_") { it.id.toString() } },
                    contentType = { "playlist_row" }
                ) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        pair.forEach { playlist ->
                            val playlistSongs by remember(playlist.id) {
                                libraryViewModel.getPlaylistSongs(playlist.id)
                            }.collectAsStateWithLifecycle(initialValue = emptyList())

                            val firstSong = remember(playlistSongs) {
                                playlistSongs.firstOrNull()?.toSong()
                            }

                            CircularPlaylistItem(
                                playlistName = playlist.name,
                                songCount = playlistSongs.size,
                                firstSong = firstSong,
                                modifier = Modifier.weight(1f),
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

                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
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

@Composable
private fun LibraryQuickTile(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(
                BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CircularPlaylistItem(
    playlistName: String,
    songCount: Int,
    firstSong: Song?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            PlaylistCoverImage(
                firstSong = firstSong,
                contentDescription = playlistName,
                size = 152.dp,
                cornerRadius = 76.dp,
                iconSize = 44.dp
            )

            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Playlist options",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (showMenu) {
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

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = playlistName,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = if (songCount == 1) "1 song" else "$songCount songs",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EmptyPlaylistCard(
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.08f))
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
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 13.sp
        )
    }
}