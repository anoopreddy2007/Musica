package com.musica.app.ui.playlist

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.navigation.NavController

import coil.compose.AsyncImage

import com.musica.app.data.local.DownloadTaskState
import com.musica.app.data.local.SongDownloadManager
import com.musica.app.data.model.Song
import com.musica.app.navigation.Screen
import com.musica.app.ui.library.LibraryViewModel
import com.musica.app.ui.player.PlaybackViewModel

import java.io.BufferedReader
import java.io.InputStreamReader


// =====================================================
// PLAYLIST SCREEN
// =====================================================

@Composable
fun PlaylistScreen(
    playlistId: Long,
    navController: NavController,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel
) {

    val context = LocalContext.current

    val viewModel = libraryViewModel

    val downloadManager = remember(context) {
        SongDownloadManager.getInstance(context)
    }

    val activeDownloads by
        downloadManager.activeStates.collectAsState()

    val downloadedSongs by
        viewModel.downloadedSongs.collectAsState()

    val downloadedIds = remember(downloadedSongs) {
        downloadedSongs.map { it.videoId }.toSet()
    }

    // =====================================================
    // PLAYLISTS
    // =====================================================

    val playlists by
        viewModel.playlists.collectAsState()

    val playlist =
        playlists.firstOrNull {
            it.id == playlistId
        }

    // =====================================================
    // PLAYLIST SONGS
    // =====================================================

    val songs by
        viewModel
            .getPlaylistSongs(playlistId)
            .collectAsState(
                initial = emptyList()
            )

    // =====================================================
    // DELETE DIALOG
    // =====================================================

    var showDeleteDialog by remember {
        mutableStateOf(false)
    }

    // =====================================================
    // IMPORT STATUS
    // =====================================================

    var importStatus by remember {
        mutableStateOf<String?>(null)
    }

    // =====================================================
    // EXPORT CSV
    // =====================================================

    val exportLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts.CreateDocument(
                    "text/csv"
                )
        ) { uri: Uri? ->

            if (uri == null) {
                return@rememberLauncherForActivityResult
            }

            try {

                val csv = buildPlaylistCsv(
                    songs.map { playlistSong ->
                        Song(
                            videoId = playlistSong.videoId,
                            title = playlistSong.title,
                            artists = playlistSong.artists.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            album = playlistSong.album,
                            duration = playlistSong.duration,
                            thumbnail = playlistSong.thumbnail
                        )
                    }
                )

                context
                    .contentResolver
                    .openOutputStream(uri)
                    ?.bufferedWriter()
                    ?.use { writer ->

                        writer.write(csv)
                    }

                Toast.makeText(
                    context,
                    "Playlist exported successfully",
                    Toast.LENGTH_SHORT
                ).show()

            } catch (exception: Exception) {

                Toast.makeText(
                    context,
                    "Export failed: ${exception.message ?: "Unknown error"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    // =====================================================
    // IMPORT CSV
    // =====================================================

    val importLauncher =
        rememberLauncherForActivityResult(
            contract =
                ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->

            if (uri == null) {
                return@rememberLauncherForActivityResult
            }

            try {

                val result =
                    importPlaylistCsv(
                        context = context,
                        uri = uri
                    )

                result.songs.forEach { song ->

                    viewModel.addSongToPlaylist(
                        playlistId = playlistId,
                        song = song
                    )
                }

                val message =
                    if (result.songs.isEmpty()) {

                        "No valid songs found"

                    } else {

                        "Imported ${result.songs.size} songs" +
                            if (result.skipped > 0) {
                                ", skipped ${result.skipped}"
                            } else {
                                ""
                            }
                    }

                importStatus = message

                Toast.makeText(
                    context,
                    message,
                    Toast.LENGTH_LONG
                ).show()

            } catch (exception: Exception) {

                val message =
                    "Import failed: ${
                        exception.message
                            ?: "Invalid CSV"
                    }"

                importStatus = message

                Toast.makeText(
                    context,
                    message,
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    // =====================================================
    // PLAYLIST NOT FOUND
    // =====================================================

    if (playlist == null) {

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black),

            contentAlignment =
                Alignment.Center
        ) {

            Column(
                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {

                Icon(
                    imageVector =
                        Icons.Default.LibraryMusic,

                    contentDescription = null,

                    tint = Color.Gray,

                    modifier =
                        Modifier.size(48.dp)
                )

                Spacer(
                    modifier =
                        Modifier.height(12.dp)
                )

                Text(
                    text = "Playlist not found",

                    color = Color.White,

                    fontSize = 18.sp
                )

                Spacer(
                    modifier =
                        Modifier.height(12.dp)
                )

                TextButton(
                    onClick = {
                        navController.popBackStack()
                    }
                ) {

                    Text(
                        text = "Go back"
                    )
                }
            }
        }

        return
    }

    // =====================================================
    // MAIN SCREEN
    // =====================================================

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black)
    ) {

        LazyColumn(
            modifier =
                Modifier.fillMaxSize(),

            contentPadding =
                PaddingValues(
                    bottom = 145.dp
                )
        ) {

            // =================================================
            // HEADER
            // =================================================

            item {

                PlaylistHeader(
                    playlistName =
                        playlist.name,

                    songCount =
                        songs.size,

                    onBack = {
                        navController.popBackStack()
                    },

                    onDelete = {
                        showDeleteDialog = true
                    }
                )
            }

            // =================================================
            // ACTIONS
            // =================================================

            item {

                PlaylistActions(
                    hasSongs =
                        songs.isNotEmpty(),

                    onPlayAll = {
                        val playable = songs.map { playlistSong ->
                            Song(
                                videoId = playlistSong.videoId,
                                title = playlistSong.title,
                                artists = playlistSong.artists.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                album = playlistSong.album,
                                duration = playlistSong.duration,
                                thumbnail = playlistSong.thumbnail
                            )
                        }
                        playbackViewModel.playSongs(playable, shuffle = false)
                        navController.navigate(Screen.NowPlaying.route)
                    },

                    onShuffle = {
                        val playable = songs.map { playlistSong ->
                            Song(
                                videoId = playlistSong.videoId,
                                title = playlistSong.title,
                                artists = playlistSong.artists.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                album = playlistSong.album,
                                duration = playlistSong.duration,
                                thumbnail = playlistSong.thumbnail
                            )
                        }
                        playbackViewModel.playSongs(playable, shuffle = true)
                        navController.navigate(Screen.NowPlaying.route)
                    },

                    onExport = {

                        val filename =
                            sanitizeFilename(
                                playlist.name
                            ) + ".csv"

                        exportLauncher.launch(
                            filename
                        )
                    },

                    onImport = {

                        importLauncher.launch(
                            arrayOf(
                                "text/csv",
                                "text/comma-separated-values",
                                "application/csv",
                                "text/plain"
                            )
                        )
                    }
                )
            }

            // =================================================
            // IMPORT STATUS
            // =================================================

            if (!importStatus.isNullOrBlank()) {

                item {

                    Text(
                        text =
                            importStatus!!,

                        modifier =
                            Modifier.padding(
                                horizontal = 16.dp,
                                vertical = 4.dp
                            ),

                        color = Color.Gray,

                        fontSize = 12.sp
                    )
                }
            }

            // =================================================
            // SONG HEADER
            // =================================================

            item {

                Text(
                    text = "Songs",

                    modifier =
                        Modifier.padding(
                            start = 16.dp,
                            top = 10.dp,
                            bottom = 8.dp
                        ),

                    color = Color.White,

                    fontSize = 20.sp,

                    fontWeight =
                        FontWeight.Bold
                )
            }

            // =================================================
            // EMPTY PLAYLIST
            // =================================================

            if (songs.isEmpty()) {

                item {

                    EmptyPlaylist(
                        onAddSongs = {
                            navController.navigate(Screen.Search.route)
                        }
                    )
                }

            } else {

                // =================================================
                // SONGS
                // =================================================

                itemsIndexed(
                    items = songs,

                    key = { index, song ->
                        "${song.videoId}_$index"
                    }

                ) { index, song ->

                    val playableSong = remember(song) {
                        Song(
                            videoId = song.videoId,
                            title = song.title,
                            artists = song.artists.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            album = song.album,
                            duration = song.duration,
                            thumbnail = song.thumbnail
                        )
                    }

                    val taskState = activeDownloads[song.videoId]
                    val isDownloaded = song.videoId in downloadedIds || taskState is DownloadTaskState.Completed
                    val isDownloading = taskState is DownloadTaskState.Downloading

                    PlaylistSongRow(
                        index =
                            index + 1,

                        title =
                            song.title,

                        artists =
                            song.artists,

                        album =
                            song.album,

                        duration =
                            song.duration,

                        thumbnail =
                            song.thumbnail,

                        isDownloaded =
                            isDownloaded,

                        isDownloading =
                            isDownloading,

                        onPlay = {
                            val allPlayable = songs.map { s ->
                                Song(
                                    videoId = s.videoId,
                                    title = s.title,
                                    artists = s.artists.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                    album = s.album,
                                    duration = s.duration,
                                    thumbnail = s.thumbnail
                                )
                            }
                            val orderedQueue =
                                allPlayable.drop(index) + allPlayable.take(index)
                            playbackViewModel.playSongs(orderedQueue, shuffle = false)
                            navController.navigate(Screen.NowPlaying.route)
                        },

                        onPlayNext = {
                            playbackViewModel.playNext(playableSong)
                            Toast.makeText(
                                context,
                                "Playing next",
                                Toast.LENGTH_SHORT
                            ).show()
                        },

                        onAddToQueue = {
                            playbackViewModel.addToQueue(playableSong)
                            Toast.makeText(
                                context,
                                "Added to queue",
                                Toast.LENGTH_SHORT
                            ).show()
                        },

                        onDownload = {
                            Toast.makeText(
                                context,
                                "Downloading ${song.title}...",
                                Toast.LENGTH_SHORT
                            ).show()
                            downloadManager.downloadSong(playableSong) { result ->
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
                        },

                        onRemove = {

                            viewModel.removeSongFromPlaylist(
                                playlistId =
                                    playlistId,

                                videoId =
                                    song.videoId
                            )

                            Toast.makeText(
                                context,
                                "Removed from playlist",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }

                // =================================================
                // ADD SONG
                // =================================================

                item {

                    AddSongsRow(
                        onClick = {
                            navController.navigate(Screen.Search.route)
                        }
                    )
                }
            }
        }
    }

    // =====================================================
    // DELETE CONFIRMATION
    // =====================================================

    if (showDeleteDialog) {

        AlertDialog(

            onDismissRequest = {
                showDeleteDialog = false
            },

            title = {

                Text(
                    text = "Delete playlist?"
                )
            },

            text = {

                Text(
                    text =
                        "\"${playlist.name}\" will be permanently deleted."
                )
            },

            confirmButton = {

                TextButton(
                    onClick = {

                        viewModel.deletePlaylist(
                            playlistId
                        )

                        showDeleteDialog = false

                        navController.popBackStack()
                    }
                ) {

                    Text(
                        text = "Delete",

                        color =
                            Color(0xFFFF6B6B)
                    )
                }
            },

            dismissButton = {

                TextButton(
                    onClick = {
                        showDeleteDialog = false
                    }
                ) {

                    Text(
                        text = "Cancel"
                    )
                }
            }
        )
    }
}


// =====================================================
// CSV EXPORT
// =====================================================

private fun buildPlaylistCsv(
    songs: List<Song>
): String {

    val builder =
        StringBuilder()

    builder.append(
        "title,artists,album,duration,videoId,thumbnail"
    )

    builder.append('\n')

    songs.forEach { song ->

        builder.append(
            csvEscape(song.title)
        )

        builder.append(',')

        builder.append(
            csvEscape(
                song.artists.joinToString(", ")
            )
        )

        builder.append(',')

        builder.append(
            csvEscape(
                song.album ?: ""
            )
        )

        builder.append(',')

        builder.append(
            csvEscape(
                song.duration ?: ""
            )
        )

        builder.append(',')

        builder.append(
            csvEscape(
                song.videoId
            )
        )

        builder.append(',')

        builder.append(
            csvEscape(
                song.thumbnail ?: ""
            )
        )

        builder.append('\n')
    }

    return builder.toString()
}


// =====================================================
// CSV ESCAPE
// =====================================================

private fun csvEscape(
    value: String
): String {

    val escaped =
        value.replace(
            "\"",
            "\"\""
        )

    return if (
        escaped.contains(',') ||
        escaped.contains('"') ||
        escaped.contains('\n') ||
        escaped.contains('\r')
    ) {

        "\"$escaped\""

    } else {

        escaped
    }
}


// =====================================================
// CSV IMPORT RESULT
// =====================================================

private data class CsvImportResult(
    val songs: List<Song>,
    val skipped: Int
)


// =====================================================
// CSV IMPORT
// =====================================================

private fun importPlaylistCsv(
    context: android.content.Context,
    uri: Uri
): CsvImportResult {

    val lines =
        context
            .contentResolver
            .openInputStream(uri)
            ?.use { inputStream ->

                BufferedReader(
                    InputStreamReader(
                        inputStream
                    )
                ).readLines()

            }
            ?: throw Exception(
                "Unable to read CSV file"
            )

    if (lines.isEmpty()) {

        throw Exception(
            "CSV file is empty"
        )
    }

    val header =
        parseCsvLine(
            lines.first()
        ).map {
            it.trim()
        }

    val videoIdIndex =
        findColumn(
            header,
            "videoId"
        )

    if (videoIdIndex == -1) {

        throw Exception(
            "Required videoId column is missing"
        )
    }

    val titleIndex =
        findColumn(
            header,
            "title"
        )

    val artistsIndex =
        findColumn(
            header,
            "artists"
        )

    val albumIndex =
        findColumn(
            header,
            "album"
        )

    val durationIndex =
        findColumn(
            header,
            "duration"
        )

    val thumbnailIndex =
        findColumn(
            header,
            "thumbnail"
        )

    val importedSongs =
        mutableListOf<Song>()

    var skipped = 0

    lines
        .drop(1)
        .forEach { line ->

            if (line.isBlank()) {
                return@forEach
            }

            try {

                val columns =
                    parseCsvLine(line)

                val videoId =
                    getColumn(
                        columns,
                        videoIdIndex
                    )
                        ?.trim()
                        ?: ""

                if (videoId.isBlank()) {

                    skipped++

                    return@forEach
                }

                val title =
                    getColumn(
                        columns,
                        titleIndex
                    )
                        ?.trim()
                        ?.takeIf {
                            it.isNotBlank()
                        }
                        ?: "Unknown title"

                val artistsText =
                    getColumn(
                        columns,
                        artistsIndex
                    )
                        ?.trim()
                        ?: ""

                val artists =
                    if (artistsText.isBlank()) {

                        emptyList()

                    } else {

                        artistsText
                            .split(",")
                            .map {
                                it.trim()
                            }
                            .filter {
                                it.isNotBlank()
                            }
                    }

                val album =
                    getColumn(
                        columns,
                        albumIndex
                    )
                        ?.trim()
                        ?.takeIf {
                            it.isNotBlank()
                        }

                val duration =
                    getColumn(
                        columns,
                        durationIndex
                    )
                        ?.trim()
                        ?.takeIf {
                            it.isNotBlank()
                        }

                val thumbnail =
                    getColumn(
                        columns,
                        thumbnailIndex
                    )
                        ?.trim()
                        ?.takeIf {
                            it.isNotBlank()
                        }

                importedSongs.add(
                    Song(
                        videoId =
                            videoId,

                        title =
                            title,

                        artists =
                            artists,

                        album =
                            album,

                        duration =
                            duration,

                        thumbnail =
                            thumbnail
                    )
                )

            } catch (
                exception: Exception
            ) {

                skipped++
            }
        }

    return CsvImportResult(
        songs =
            importedSongs,

        skipped =
            skipped
    )
}


// =====================================================
// FIND CSV COLUMN
// =====================================================

private fun findColumn(
    header: List<String>,
    name: String
): Int {

    return header.indexOfFirst {
        it.equals(
            name,
            ignoreCase = true
        )
    }
}


// =====================================================
// GET CSV COLUMN
// =====================================================

private fun getColumn(
    columns: List<String>,
    index: Int
): String? {

    if (index < 0) {
        return null
    }

    if (index >= columns.size) {
        return null
    }

    return columns[index]
}


// =====================================================
// CSV PARSER
// =====================================================

private fun parseCsvLine(
    line: String
): List<String> {

    val result =
        mutableListOf<String>()

    val current =
        StringBuilder()

    var insideQuotes =
        false

    var index =
        0

    while (index < line.length) {

        val character =
            line[index]

        when {

            character == '"' -> {

                if (
                    insideQuotes &&
                    index + 1 < line.length &&
                    line[index + 1] == '"'
                ) {

                    current.append('"')

                    index++

                } else {

                    insideQuotes =
                        !insideQuotes
                }
            }

            character == ',' &&
                !insideQuotes -> {

                result.add(
                    current.toString()
                )

                current.clear()
            }

            else -> {

                current.append(
                    character
                )
            }
        }

        index++
    }

    result.add(
        current.toString()
    )

    return result
}


// =====================================================
// SAFE FILE NAME
// =====================================================

private fun sanitizeFilename(
    name: String
): String {

    val sanitized =
        name
            .replace(
                Regex("[\\\\/:*?\"<>|]"),
                "_"
            )
            .trim()

    return if (sanitized.isBlank()) {
        "playlist"
    } else {
        sanitized
    }
}


// =====================================================
// HEADER
// =====================================================

@Composable
private fun PlaylistHeader(
    playlistName: String,
    songCount: Int,
    onBack: () -> Unit,
    onDelete: () -> Unit
) {

    Column {

        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(300.dp)
        ) {

            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            Color(0xFF181818)
                        ),

                contentAlignment =
                    Alignment.Center
            ) {

                Icon(
                    imageVector =
                        Icons.Default.LibraryMusic,

                    contentDescription =
                        null,

                    tint =
                        Color.DarkGray,

                    modifier =
                        Modifier.size(90.dp)
                )
            }

            IconButton(
                onClick = onBack,

                modifier =
                    Modifier
                        .align(
                            Alignment.TopStart
                        )
                        .padding(10.dp)
            ) {

                Icon(
                    imageVector =
                        Icons.Default.ArrowBack,

                    contentDescription =
                        "Back",

                    tint =
                        Color.White,

                    modifier =
                        Modifier.size(28.dp)
                )
            }

            IconButton(
                onClick = onDelete,

                modifier =
                    Modifier
                        .align(
                            Alignment.TopEnd
                        )
                        .padding(10.dp)
            ) {

                Icon(
                    imageVector =
                        Icons.Default.Delete,

                    contentDescription =
                        "Delete playlist",

                    tint =
                        Color.White,

                    modifier =
                        Modifier.size(25.dp)
                )
            }

            Column(
                modifier =
                    Modifier
                        .align(
                            Alignment.BottomStart
                        )
                        .padding(20.dp)
            ) {

                Text(
                    text =
                        playlistName,

                    color =
                        Color.White,

                    fontSize =
                        30.sp,

                    fontWeight =
                        FontWeight.Bold
                )

                Spacer(
                    modifier =
                        Modifier.height(6.dp)
                )

                Text(
                    text =
                        "Your playlist",

                    color =
                        Color.LightGray,

                    fontSize =
                        14.sp
                )

                Spacer(
                    modifier =
                        Modifier.height(3.dp)
                )

                Text(
                    text =
                        "$songCount ${
                            if (songCount == 1)
                                "song"
                            else
                                "songs"
                        }",

                    color =
                        Color.Gray,

                    fontSize =
                        13.sp
                )
            }
        }
    }
}


// =====================================================
// ACTIONS
// =====================================================

@Composable
private fun PlaylistActions(
    hasSongs: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 16.dp,
                    vertical = 16.dp
                )
    ) {

        Row(
            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Row(
                modifier =
                    Modifier
                        .clip(
                            RoundedCornerShape(25.dp)
                        )
                        .background(
                            if (hasSongs)
                                Color.White
                            else
                                Color(0xFF303030)
                        )
                        .clickable(
                            enabled = hasSongs
                        ) {
                            onPlayAll()
                        }
                        .padding(
                            horizontal = 20.dp,
                            vertical = 11.dp
                        ),

                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(
                    imageVector =
                        Icons.Default.PlayArrow,

                    contentDescription =
                        "Play all",

                    tint =
                        if (hasSongs)
                            Color.Black
                        else
                            Color.Gray
                )

                Spacer(
                    modifier =
                        Modifier.width(7.dp)
                )

                Text(
                    text =
                        "Play all",

                    color =
                        if (hasSongs)
                            Color.Black
                        else
                            Color.Gray,

                    fontSize =
                        14.sp,

                    fontWeight =
                        FontWeight.Bold
                )
            }

            Spacer(
                modifier =
                    Modifier.width(10.dp)
            )

            IconButton(
                onClick = onShuffle,

                enabled =
                    hasSongs
            ) {

                Icon(
                    imageVector =
                        Icons.Default.Shuffle,

                    contentDescription =
                        "Shuffle",

                    tint =
                        if (hasSongs)
                            Color.White
                        else
                            Color.DarkGray,

                    modifier =
                        Modifier.size(27.dp)
                )
            }
        }

        Spacer(
            modifier =
                Modifier.height(4.dp)
        )

        Row(
            modifier =
                Modifier.fillMaxWidth(),

            horizontalArrangement =
                Arrangement.Start
        ) {

            TextButton(
                onClick =
                    onExport,

                enabled =
                    hasSongs
            ) {

                Text(
                    text =
                        "Export CSV",

                    color =
                        if (hasSongs)
                            Color.White
                        else
                            Color.DarkGray
                )
            }

            TextButton(
                onClick =
                    onImport
            ) {

                Text(
                    text =
                        "Import CSV",

                    color =
                        Color.White
                )
            }
        }
    }
}


// =====================================================
// EMPTY PLAYLIST
// =====================================================

@Composable
private fun EmptyPlaylist(
    onAddSongs: () -> Unit
) {

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 30.dp,
                    vertical = 45.dp
                ),

        horizontalAlignment =
            Alignment.CenterHorizontally
    ) {

        Icon(
            imageVector =
                Icons.Default.MusicNote,

            contentDescription =
                null,

            tint =
                Color.DarkGray,

            modifier =
                Modifier.size(55.dp)
        )

        Spacer(
            modifier =
                Modifier.height(14.dp)
        )

        Text(
            text =
                "No songs yet",

            color =
                Color.White,

            fontSize =
                18.sp,

            fontWeight =
                FontWeight.SemiBold
        )

        Spacer(
            modifier =
                Modifier.height(6.dp)
        )

        Text(
            text =
                "Add songs to start building this playlist.",

            color =
                Color.Gray,

            fontSize =
                13.sp
        )

        Spacer(
            modifier =
                Modifier.height(18.dp)
        )

        Row(
            modifier =
                Modifier
                    .clip(
                        RoundedCornerShape(22.dp)
                    )
                    .background(
                        Color.White
                    )
                    .clickable {
                        onAddSongs()
                    }
                    .padding(
                        horizontal = 18.dp,
                        vertical = 10.dp
                    ),

            verticalAlignment =
                Alignment.CenterVertically
        ) {

            Icon(
                imageVector =
                    Icons.Default.Add,

                contentDescription =
                    "Add songs",

                tint =
                    Color.Black
            )

            Spacer(
                modifier =
                    Modifier.width(7.dp)
            )

            Text(
                text =
                    "Add songs",

                color =
                    Color.Black,

                fontSize =
                    14.sp,

                fontWeight =
                    FontWeight.Bold
            )
        }
    }
}


// =====================================================
// SONG ROW
// =====================================================

@Composable
private fun PlaylistSongRow(
    index: Int,
    title: String,
    artists: String,
    album: String?,
    duration: String?,
    thumbnail: String?,
    isDownloaded: Boolean,
    isDownloading: Boolean,
    onPlay: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownload: () -> Unit,
    onRemove: () -> Unit
) {

    var menuExpanded by remember {
        mutableStateOf(false)
    }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable {
                    onPlay()
                }
                .padding(
                    horizontal = 16.dp,
                    vertical = 7.dp
                ),

        verticalAlignment =
            Alignment.CenterVertically
    ) {

        Text(
            text =
                index.toString(),

            color =
                Color.Gray,

            fontSize =
                13.sp,

            modifier =
                Modifier.width(24.dp)
        )

        AsyncImage(
            model =
                thumbnail,

            contentDescription =
                title,

            modifier =
                Modifier
                    .size(58.dp)
                    .clip(
                        RoundedCornerShape(7.dp)
                    ),

            contentScale =
                ContentScale.Crop
        )

        Spacer(
            modifier =
                Modifier.width(12.dp)
        )

        Column(
            modifier =
                Modifier.weight(1f)
        ) {

            Text(
                text =
                    title,

                color =
                    Color.White,

                fontSize =
                    15.sp,

                fontWeight =
                    FontWeight.SemiBold,

                maxLines =
                    1,

                overflow =
                    TextOverflow.Ellipsis
            )

            Spacer(
                modifier =
                    Modifier.height(3.dp)
            )

            Text(
                text =
                    if (album.isNullOrBlank())
                        artists
                    else
                        "$artists • $album",

                color =
                    Color.Gray,

                fontSize =
                    12.sp,

                maxLines =
                    1,

                overflow =
                    TextOverflow.Ellipsis
            )
        }

        if (isDownloaded) {
            Icon(
                imageVector = Icons.Default.DownloadDone,
                contentDescription = "Downloaded",
                tint = Color(0xFF4CAF50),
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(16.dp)
            )
        }

        if (!duration.isNullOrBlank()) {

            Text(
                text =
                    duration,

                color =
                    Color.Gray,

                fontSize =
                    12.sp
            )
        }

        Box {

            IconButton(
                onClick = {
                    menuExpanded = true
                }
            ) {

                Icon(
                    imageVector =
                        Icons.Default.MoreVert,

                    contentDescription =
                        "Song options",

                    tint =
                        Color.LightGray
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = {
                    menuExpanded = false
                },
                modifier =
                    Modifier.background(
                        Color(0xFF1E1E1E)
                    )
            ) {

                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Play now",
                            color = Color.White
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onPlay()
                    }
                )

                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Play next",
                            color = Color.White
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PlaylistPlay,
                            contentDescription = null,
                            tint = Color.White
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onPlayNext()
                    }
                )

                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Add to queue",
                            color = Color.White
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.QueueMusic,
                            contentDescription = null,
                            tint = Color.White
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onAddToQueue()
                    }
                )

                DropdownMenuItem(
                    text = {
                        Text(
                            text = when {
                                isDownloading -> "Downloading..."
                                isDownloaded -> "Downloaded"
                                else -> "Download offline"
                            },
                            color = if (isDownloaded) Color(0xFF4CAF50) else Color.White
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                            contentDescription = null,
                            tint = if (isDownloaded) Color(0xFF4CAF50) else Color.White
                        )
                    },
                    enabled = !isDownloading && !isDownloaded,
                    onClick = {
                        menuExpanded = false
                        onDownload()
                    }
                )

                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Remove from playlist",
                            color = Color(0xFFFF6B6B)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.RemoveCircleOutline,
                            contentDescription = null,
                            tint = Color(0xFFFF6B6B)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    }
                )
            }
        }
    }
}


// =====================================================
// ADD SONGS
// =====================================================

@Composable
private fun AddSongsRow(
    onClick: () -> Unit
) {

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable {
                    onClick()
                }
                .padding(
                    horizontal = 18.dp,
                    vertical = 18.dp
                ),

        verticalAlignment =
            Alignment.CenterVertically
    ) {

        Box(
            modifier =
                Modifier
                    .size(50.dp)
                    .clip(
                        RoundedCornerShape(10.dp)
                    )
                    .background(
                        Color(0xFF181818)
                    ),

            contentAlignment =
                Alignment.Center
        ) {

            Icon(
                imageVector =
                    Icons.Default.Add,

                contentDescription =
                    "Add songs",

                tint =
                    Color.White
            )
        }

        Spacer(
            modifier =
                Modifier.width(14.dp)
        )

        Text(
            text =
                "Add songs",

            color =
                Color.White,

            fontSize =
                15.sp,

            fontWeight =
                FontWeight.Medium
        )
    }
}


// =====================================================
// MINI PLAYER
// =====================================================

@Composable
private fun PlaylistMiniPlayer(
    modifier: Modifier = Modifier
) {

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(
                    RoundedCornerShape(12.dp)
                )
                .background(
                    Color(0xFF181818)
                )
                .padding(
                    horizontal = 10.dp
                ),

        verticalAlignment =
            Alignment.CenterVertically
    ) {

        Box(
            modifier =
                Modifier
                    .size(42.dp)
                    .clip(
                        RoundedCornerShape(7.dp)
                    )
                    .background(
                        Color(0xFF292929)
                    ),

            contentAlignment =
                Alignment.Center
        ) {

            Icon(
                imageVector =
                    Icons.Default.MusicNote,

                contentDescription =
                    null,

                tint =
                    Color.LightGray
            )
        }

        Spacer(
            modifier =
                Modifier.width(10.dp)
        )

        Column(
            modifier =
                Modifier.weight(1f)
        ) {

            Text(
                text =
                    "Nothing playing",

                color =
                    Color.White,

                fontSize =
                    14.sp,

                fontWeight =
                    FontWeight.SemiBold
            )

            Text(
                text =
                    "Choose a song to start listening",

                color =
                    Color.Gray,

                fontSize =
                    11.sp
            )
        }

        IconButton(
            onClick = { }
        ) {

            Icon(
                imageVector =
                    Icons.Default.PlayArrow,

                contentDescription =
                    "Play",

                tint =
                    Color.White,

                modifier =
                    Modifier.size(30.dp)
            )
        }
    }
}