package com.musica.app.data.local

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class LibraryBackupData(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val likedSongs: List<LikedSongEntity> = emptyList(),
    val history: List<HistoryEntity> = emptyList(),
    val playlists: List<PlaylistEntity> = emptyList(),
    val playlistSongs: List<PlaylistSongEntity> = emptyList()
)

data class BackupImportSummary(
    val likedCount: Int,
    val historyCount: Int,
    val playlistCount: Int
)

object LibraryBackupHelper {

    private val gson = Gson()

    suspend fun exportJson(database: MusicaDatabase): String = withContext(Dispatchers.IO) {
        val liked = database.likedSongDao().getAll().first()
        val history = database.historyDao().getAll().first()
        val playlists = database.playlistDao().getAll().first()
        val allPlaylistSongs = playlists.flatMap { playlist ->
            database.playlistSongDao().getSongs(playlist.id).first()
        }

        val backup = LibraryBackupData(
            likedSongs = liked,
            history = history,
            playlists = playlists,
            playlistSongs = allPlaylistSongs
        )
        gson.toJson(backup)
    }

    suspend fun importJson(database: MusicaDatabase, json: String): BackupImportSummary =
        withContext(Dispatchers.IO) {
            val backup = gson.fromJson(json, LibraryBackupData::class.java)
                ?: throw Exception("Invalid backup file")

            backup.likedSongs.forEach { song ->
                database.likedSongDao().insert(song)
            }

            val existingHistory = database.historyDao().getAll().first()
            if (existingHistory.isEmpty()) {
                backup.history.forEach { item ->
                    database.historyDao().insert(item.copy(id = 0))
                }
            }

            val idMapping = mutableMapOf<Long, Long>()
            backup.playlists.forEach { oldPlaylist ->
                val newId = database.playlistDao().insert(
                    PlaylistEntity(
                        name = oldPlaylist.name,
                        createdAt = oldPlaylist.createdAt
                    )
                )
                idMapping[oldPlaylist.id] = newId
            }

            backup.playlistSongs.forEach { ps ->
                val targetPlaylistId = idMapping[ps.playlistId] ?: return@forEach
                database.playlistSongDao().insert(ps.copy(playlistId = targetPlaylistId))
            }

            BackupImportSummary(
                likedCount = backup.likedSongs.size,
                historyCount = backup.history.size,
                playlistCount = backup.playlists.size
            )
        }
}
