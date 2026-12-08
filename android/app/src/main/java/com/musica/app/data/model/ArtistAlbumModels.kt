package com.musica.app.data.model

data class ArtistResult(
    val channelId: String,
    val name: String,
    val avatarUrl: String?,
    val subscriberText: String? = null
)

data class AlbumResult(
    val playlistId: String,
    val url: String,
    val title: String,
    val artistName: String,
    val thumbnailUrl: String?,
    val trackCount: Long = 0L
)

data class ArtistProfile(
    val channelId: String,
    val name: String,
    val avatarUrl: String?,
    val topSongs: List<Song>,
    val allSongs: List<Song>,
    val albums: List<AlbumResult>
)

data class AlbumDetail(
    val playlistId: String,
    val title: String,
    val artistName: String,
    val thumbnailUrl: String?,
    val songs: List<Song>
)