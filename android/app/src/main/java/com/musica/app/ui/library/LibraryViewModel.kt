package com.musica.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musica.app.data.extractor.PlaylistImporter
import com.musica.app.data.local.CsvImportSummary
import com.musica.app.data.model.Song
import com.musica.app.data.repository.LibraryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class UrlPlaylistImportSummary(
    val source: String,
    val playlistName: String,
    val added: Int,
    val skipped: Int,
    val failed: Int
)

class LibraryViewModel(
    private val repository: LibraryRepository
) : ViewModel() {

    // ==========================================
    // LIKED SONGS
    // ==========================================

    val likedSongs =
        repository.getLikedSongs()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                emptyList()
            )

    fun isLiked(videoId: String): StateFlow<Boolean> {
        return repository.isLiked(videoId)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                false
            )
    }

    fun likeSong(song: Song) {
        viewModelScope.launch {
            repository.likeSong(song)
        }
    }

    fun unlikeSong(videoId: String) {
        viewModelScope.launch {
            repository.unlikeSong(videoId)
        }
    }

    // ==========================================
    // DOWNLOADED SONGS (OFFLINE)
    // ==========================================

    val downloadedSongs =
        repository.getDownloadedSongs()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                emptyList()
            )

    fun isDownloaded(videoId: String): StateFlow<Boolean> {
        return repository.isDownloaded(videoId)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                false
            )
    }

    // ==========================================
    // HISTORY
    // ==========================================

    val history =
        repository.getHistory()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                emptyList()
            )

    fun addToHistory(song: Song) {
        viewModelScope.launch {
            repository.addToHistory(song)
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    // ==========================================
    // PLAYLISTS
    // ==========================================

    val playlists =
        repository.getPlaylists()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                emptyList()
            )

    fun createPlaylist(name: String) {
        val trimmedName = name.trim().take(80)
        if (trimmedName.isEmpty()) return

        viewModelScope.launch {
            runCatching {
                repository.createPlaylist(trimmedName)
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val trimmed = newName.trim().take(80)
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun createPlaylistAndAddSong(name: String, song: Song) {
        val trimmedName = name.trim().take(80)
        if (trimmedName.isEmpty()) return
        val playlistId = repository.createPlaylist(trimmedName)
        repository.addSongToPlaylist(playlistId, song)
    }

    suspend fun importCsvAsNewPlaylist(
        playlistName: String,
        songs: List<Song>,
        failedRows: Int
    ): CsvImportSummary {
        val playlistId = repository.createPlaylist(playlistName)
        return repository.addSongsToPlaylistWithStats(playlistId, songs, failedRows)
    }

    suspend fun importCsvIntoPlaylist(
        playlistId: Long,
        songs: List<Song>,
        failedRows: Int
    ): CsvImportSummary {
        return repository.addSongsToPlaylistWithStats(playlistId, songs, failedRows)
    }

    suspend fun importPlaylistFromUrl(
        url: String,
        customPlaylistName: String? = null,
        onProgress: (String) -> Unit = {}
    ): Result<UrlPlaylistImportSummary> {
        val extracted = PlaylistImporter.importFromUrl(url, onProgress)
        return extracted.mapCatching { result ->
            val finalName = customPlaylistName
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?.take(80)
                ?: result.detectedPlaylistName

            val playlistId = repository.createPlaylist(finalName)
            val stats = repository.addSongsToPlaylistWithStats(
                playlistId = playlistId,
                songs = result.songs,
                failedRows = result.failedTracks
            )

            UrlPlaylistImportSummary(
                source = result.source,
                playlistName = finalName,
                added = stats.added,
                skipped = stats.skipped,
                failed = stats.failed
            )
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
        }
    }

    // ==========================================
    // PLAYLIST SONGS
    // ==========================================

    fun getPlaylistSongs(playlistId: Long) =
        repository.getPlaylistSongs(playlistId)

    fun addSongToPlaylist(
        playlistId: Long,
        song: Song
    ) {
        viewModelScope.launch {
            repository.addSongToPlaylist(
                playlistId = playlistId,
                song = song
            )
        }
    }

    fun removeSongFromPlaylist(
        playlistId: Long,
        videoId: String
    ) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(
                playlistId = playlistId,
                videoId = videoId
            )
        }
    }

    fun clearPlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.clearPlaylist(
                playlistId
            )
        }
    }
}

// =====================================================
// VIEWMODEL FACTORY
// =====================================================

class LibraryViewModelFactory(
    private val repository: LibraryRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(
        modelClass: Class<T>
    ): T {
        if (
            modelClass.isAssignableFrom(
                LibraryViewModel::class.java
            )
        ) {
            return LibraryViewModel(
                repository
            ) as T
        }

        throw IllegalArgumentException(
            "Unknown ViewModel class"
        )
    }
}