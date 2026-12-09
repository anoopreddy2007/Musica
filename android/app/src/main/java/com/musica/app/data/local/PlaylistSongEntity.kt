package com.musica.app.data.local

import androidx.room.Entity
import com.musica.app.data.model.Song

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "videoId"]
)
data class PlaylistSongEntity(
    val playlistId: Long,
    val videoId: String,
    val title: String,
    val artists: String,
    val album: String?,
    val duration: String?,
    val thumbnail: String?,
    val addedAt: Long = System.currentTimeMillis()
)

fun PlaylistSongEntity.toSong(): Song {
    return Song(
        videoId = videoId,
        title = title,
        artists = if (artists.isBlank()) {
            emptyList()
        } else {
            artists.split(",").map { it.trim() }.filter { it.isNotBlank() }
        },
        album = album,
        duration = duration,
        thumbnail = thumbnail
    )
}