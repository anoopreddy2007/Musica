package com.musica.app.data.repository

import com.musica.app.data.local.HistoryDao
import com.musica.app.data.local.PlaylistDao
import com.musica.app.data.local.PlaylistEntity
import com.musica.app.data.local.PlaylistSongDao
import com.musica.app.data.local.PlaylistSongEntity
import com.musica.app.data.model.TopSong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class StatsPeriod(val label: String, val days: Int?) {
    ALL_TIME("All Time", null),
    LAST_30_DAYS("30 Days", 30),
    LAST_7_DAYS("7 Days", 7)
}

class StatsRepository(
    private val historyDao: HistoryDao,
    private val playlistDao: PlaylistDao? = null,
    private val playlistSongDao: PlaylistSongDao? = null
) {

    fun getTop50Songs(period: StatsPeriod = StatsPeriod.ALL_TIME): Flow<List<TopSong>> {
        val days = period.days
        val flow = if (days == null) {
            historyDao.getTop50Songs()
        } else {
            val since = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
            historyDao.getTop50SongsSince(since)
        }
        return flow.catch { emit(emptyList()) }
    }

    suspend fun syncTop50Playlist(): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val pDao = playlistDao ?: return@withContext null
            val psDao = playlistSongDao ?: return@withContext null

            val topSongs = historyDao.getTop50Songs()
                .first()
                .filter { it.videoId.isNotBlank() }
                .distinctBy { it.videoId }
                .take(50)

            if (topSongs.isEmpty()) return@withContext null

            val existing = pDao.getByName("My Top 50 Songs")
            val playlistId = existing?.id ?: pDao.insert(PlaylistEntity(name = "My Top 50 Songs"))

            psDao.deleteAllFromPlaylist(playlistId)
            topSongs.forEach { top ->
                psDao.insert(
                    PlaylistSongEntity(
                        playlistId = playlistId,
                        videoId = top.videoId,
                        title = top.title,
                        artists = top.artists,
                        album = top.album,
                        duration = top.duration,
                        thumbnail = top.thumbnail
                    )
                )
            }
            playlistId
        }.getOrNull()
    }
}