package com.musica.app.data.repository

import com.musica.app.data.local.DownloadedSongDao
import com.musica.app.data.local.DownloadedSongEntity
import com.musica.app.data.local.HistoryDao
import com.musica.app.data.local.HistoryEntity
import com.musica.app.data.local.LikedSongDao
import com.musica.app.data.local.LikedSongEntity
import com.musica.app.data.local.PlaylistDao
import com.musica.app.data.local.PlaylistEntity
import com.musica.app.data.local.PlaylistSongDao
import com.musica.app.data.local.PlaylistSongEntity
import com.musica.app.data.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class LibraryRepository(
    private val likedSongDao: LikedSongDao,
    private val historyDao: HistoryDao,
    private val playlistDao: PlaylistDao,
    private val playlistSongDao: PlaylistSongDao,
    private val downloadedSongDao: DownloadedSongDao? = null
) {

    // ==========================================
    // LIKED SONGS
    // ==========================================

    fun getLikedSongs(): Flow<List<LikedSongEntity>> {
        return likedSongDao.getAll()
    }

    fun isLiked(videoId: String): Flow<Boolean> {
        return likedSongDao.isLiked(videoId)
    }

    suspend fun likeSong(song: Song) {
        likedSongDao.insert(
            LikedSongEntity(
                videoId = song.videoId,
                title = song.title,
                artists = song.artists.joinToString(", "),
                album = song.album,
                duration = song.duration,
                thumbnail = song.thumbnail
            )
        )
    }

    suspend fun unlikeSong(videoId: String) {
        likedSongDao.deleteByVideoId(videoId)
    }

    suspend fun clearLikedSongs() {
        likedSongDao.deleteAll()
    }

    // ==========================================
    // HISTORY
    // ==========================================

    fun getHistory(): Flow<List<HistoryEntity>> {
        return historyDao.getAll()
    }

    suspend fun addToHistory(song: Song) {
        historyDao.insert(
            HistoryEntity(
                videoId = song.videoId,
                title = song.title,
                artists = song.artists.joinToString(", "),
                album = song.album,
                duration = song.duration,
                thumbnail = song.thumbnail
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearHistory() {
        historyDao.deleteAll()
    }

    // ==========================================
    // PLAYLISTS
    // ==========================================

    fun getPlaylists(): Flow<List<PlaylistEntity>> {
        return playlistDao.getAll()
    }

    suspend fun createPlaylist(name: String): Long {
        val count = playlistDao.count()
        if (count >= 100) {
            throw IllegalStateException("Maximum of 100 playlists reached")
        }
        val clean = name.trim().take(80)
        return playlistDao.insert(
            PlaylistEntity(name = clean)
        )
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim().take(80)
        if (clean.isNotEmpty()) {
            playlistDao.rename(playlistId, clean)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.delete(playlistId)
    }

    suspend fun addSongToPlaylist(
        playlistId: Long,
        song: Song
    ): Boolean {
        val currentCount = playlistSongDao.countInPlaylist(playlistId)
        if (currentCount >= 500) {
            return false
        }
        val existingIds = playlistSongDao.getVideoIds(playlistId).toSet()
        if (song.videoId in existingIds) {
            return false
        }
        playlistSongDao.insert(
            PlaylistSongEntity(
                playlistId = playlistId,
                videoId = song.videoId,
                title = song.title,
                artists = song.artists.joinToString(", "),
                album = song.album,
                duration = song.duration,
                thumbnail = song.thumbnail
            )
        )
        return true
    }

    suspend fun addSongsToPlaylistWithStats(
        playlistId: Long,
        songs: List<Song>,
        failedRows: Int
    ): com.musica.app.data.local.CsvImportSummary {
        var added = 0
        var skipped = 0
        val existingIds = playlistSongDao.getVideoIds(playlistId).toMutableSet()
        var currentCount = existingIds.size

        for (song in songs) {
            if (currentCount >= 500 || song.videoId in existingIds) {
                skipped++
                continue
            }
            playlistSongDao.insert(
                PlaylistSongEntity(
                    playlistId = playlistId,
                    videoId = song.videoId,
                    title = song.title,
                    artists = song.artists.joinToString(", "),
                    album = song.album,
                    duration = song.duration,
                    thumbnail = song.thumbnail
                )
            )
            existingIds.add(song.videoId)
            currentCount++
            added++
        }

        return com.musica.app.data.local.CsvImportSummary(
            added = added,
            skipped = skipped,
            failed = failedRows
        )
    }

    fun getPlaylistSongs(
        playlistId: Long
    ): Flow<List<PlaylistSongEntity>> {
        return playlistSongDao.getSongs(playlistId)
    }

    suspend fun removeSongFromPlaylist(
        playlistId: Long,
        videoId: String
    ) {
        playlistSongDao.delete(
            playlistId = playlistId,
            videoId = videoId
        )
    }

    suspend fun clearPlaylist(
        playlistId: Long
    ) {
        playlistSongDao.deleteAllFromPlaylist(playlistId)
    }

    // ==========================================
    // DOWNLOADED SONGS (OFFLINE)
    // ==========================================

    fun getDownloadedSongs(): Flow<List<DownloadedSongEntity>> {
        return downloadedSongDao?.getAll() ?: flowOf(emptyList())
    }

    fun isDownloaded(videoId: String): Flow<Boolean> {
        return downloadedSongDao?.isDownloaded(videoId) ?: flowOf(false)
    }
}