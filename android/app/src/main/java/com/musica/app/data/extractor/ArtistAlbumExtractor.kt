package com.musica.app.data.extractor

import com.musica.app.data.model.AlbumDetail
import com.musica.app.data.model.AlbumResult
import com.musica.app.data.model.ArtistProfile
import com.musica.app.data.model.ArtistResult
import com.musica.app.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.net.URI

object ArtistAlbumExtractor {

    init {
        NewPipeExtractorInitializer.initialize(AndroidDownloader())
    }

    suspend fun searchArtists(query: String): List<ArtistResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        try {
            val extractor = ServiceList.YouTube.getSearchExtractor(
                query,
                listOf("music_artists"),
                ""
            )
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<ChannelInfoItem>()
                .mapNotNull { item ->
                    val url = item.url ?: return@mapNotNull null
                    val id = extractChannelId(url) ?: return@mapNotNull null
                    ArtistResult(
                        channelId = id,
                        name = item.name ?: "Unknown Artist",
                        avatarUrl = item.thumbnails.maxByOrNull { it.width }?.url
                    )
                }
                .distinctBy { it.channelId }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun searchAlbums(query: String): List<AlbumResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        try {
            val extractor = ServiceList.YouTube.getSearchExtractor(
                query,
                listOf("music_albums"),
                ""
            )
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<PlaylistInfoItem>()
                .mapNotNull { item ->
                    val url = item.url ?: return@mapNotNull null
                    val id = extractPlaylistId(url) ?: return@mapNotNull null
                    val thumb = runCatching {
                        item.thumbnails.maxByOrNull { it.width }?.url
                    }.getOrNull()
                    AlbumResult(
                        playlistId = id,
                        url = url,
                        title = item.name ?: "Unknown Album",
                        artistName = item.uploaderName?.removeSuffix(" - Topic")?.trim().orEmpty(),
                        thumbnailUrl = thumb,
                        trackCount = item.streamCount
                    )
                }
                .distinctBy { it.playlistId }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchArtistProfile(
        channelId: String,
        fallbackName: String = ""
    ): ArtistProfile? = withContext(Dispatchers.IO) {
        var artistName = fallbackName.ifBlank { "Artist" }
        var avatarUrl: String? = null

        try {
            val channelUrl = "https://www.youtube.com/channel/$channelId"
            val channelExtractor = ServiceList.YouTube.getChannelExtractor(channelUrl)
            channelExtractor.fetchPage()

            artistName = channelExtractor.name?.takeIf { it.isNotBlank() } ?: artistName
            avatarUrl = runCatching {
                channelExtractor.avatars.maxByOrNull { it.width }?.url
            }.getOrNull()
        } catch (_: Exception) {
            // Continue with fallbackName if channel page fails to parse
        }

        try {
            val songSearch = ServiceList.YouTube.getSearchExtractor(
                artistName,
                listOf("music_songs"),
                ""
            )
            songSearch.fetchPage()

            val songs = songSearch.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { item ->
                    val videoId = extractVideoId(item.url) ?: return@mapNotNull null
                    val uploader = item.uploaderName?.removeSuffix(" - Topic")?.trim()
                    val artistList = if (!uploader.isNullOrBlank()) {
                        listOf(uploader)
                    } else {
                        listOf(artistName)
                    }
                    val thumb = runCatching {
                        item.thumbnails.maxByOrNull { it.width }?.url
                    }.getOrNull() ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

                    Song(
                        videoId = videoId,
                        title = item.name ?: "Unknown Title",
                        artists = artistList,
                        album = null,
                        duration = formatDuration(item.duration),
                        thumbnail = thumb
                    )
                }
                .distinctBy { it.videoId }

            val albums = searchAlbums(artistName)
            val resolvedAvatar = avatarUrl ?: songs.firstOrNull()?.thumbnail

            if (songs.isEmpty() && albums.isEmpty() && fallbackName.isBlank()) {
                return@withContext null
            }

            ArtistProfile(
                channelId = channelId,
                name = artistName,
                avatarUrl = resolvedAvatar,
                topSongs = songs.take(5),
                allSongs = songs,
                albums = albums
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchAlbumDetail(
        playlistId: String,
        fallbackTitle: String = "",
        fallbackArtist: String = "",
        fallbackThumb: String? = null
    ): AlbumDetail? = withContext(Dispatchers.IO) {
        val cleanId = playlistId.trim()
        var title = fallbackTitle.ifBlank { "Album" }
        var uploader = fallbackArtist
        var resolvedThumb: String? = fallbackThumb
        val songs = mutableListOf<Song>()

        // 1. Primary path: YouTube Playlist / OLAK5uy_ Album Extractor
        try {
            val playlistUrl = if (cleanId.startsWith("http", ignoreCase = true)) {
                cleanId
            } else {
                "https://www.youtube.com/playlist?list=$cleanId"
            }
            val extractor = ServiceList.YouTube.getPlaylistExtractor(playlistUrl)
            extractor.fetchPage()

            title = runCatching { extractor.name }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: title

            uploader = runCatching { extractor.uploaderName }
                .getOrNull()
                ?.removeSuffix(" - Topic")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: uploader

            resolvedThumb = runCatching {
                extractor.thumbnails.maxByOrNull { it.width }?.url
            }.getOrNull() ?: resolvedThumb

            fun collect(items: List<*>) {
                for (raw in items) {
                    val item = raw as? StreamInfoItem ?: continue
                    val videoId = extractVideoId(item.url) ?: continue
                    val trackArtists = item.uploaderName
                        ?.removeSuffix(" - Topic")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { listOf(it) }
                        ?: if (uploader.isNotBlank()) listOf(uploader) else emptyList()

                    val itemThumb = runCatching {
                        item.thumbnails.maxByOrNull { it.width }?.url
                    }.getOrNull() ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

                    songs.add(
                        Song(
                            videoId = videoId,
                            title = item.name ?: "Unknown Title",
                            artists = trackArtists,
                            album = title,
                            duration = formatDuration(item.duration),
                            thumbnail = itemThumb
                        )
                    )
                }
            }

            var page = extractor.initialPage
            collect(page.items)
            while (page.hasNextPage() && songs.size < 200) {
                page = extractor.getPage(page.nextPage)
                collect(page.items)
            }
        } catch (_: Exception) {
            // Fall through to search-based album track recovery if NewPipe fails on OLAK5uy_ header
        }

        // 2. Fallback path: If playlist extractor failed or returned 0 songs, query YouTube Music songs for the album
        if (songs.isEmpty() && fallbackTitle.isNotBlank()) {
            try {
                val searchQuery = listOf(fallbackTitle, fallbackArtist)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                val songSearch = ServiceList.YouTube.getSearchExtractor(
                    searchQuery,
                    listOf("music_songs"),
                    ""
                )
                songSearch.fetchPage()

                songSearch.initialPage.items
                    .filterIsInstance<StreamInfoItem>()
                    .take(15)
                    .forEach { item ->
                        val videoId = extractVideoId(item.url) ?: return@forEach
                        val trackArtists = item.uploaderName
                            ?.removeSuffix(" - Topic")
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?.let { listOf(it) }
                            ?: if (uploader.isNotBlank()) listOf(uploader) else emptyList()

                        val itemThumb = runCatching {
                            item.thumbnails.maxByOrNull { it.width }?.url
                        }.getOrNull() ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

                        songs.add(
                            Song(
                                videoId = videoId,
                                title = item.name ?: "Unknown Title",
                                artists = trackArtists,
                                album = title,
                                duration = formatDuration(item.duration),
                                thumbnail = itemThumb
                            )
                        )
                    }
            } catch (_: Exception) {
                // Ignore secondary failure
            }
        }

        if (songs.isEmpty()) return@withContext null

        val finalThumb = resolvedThumb ?: songs.firstOrNull()?.thumbnail

        AlbumDetail(
            playlistId = cleanId,
            title = title,
            artistName = uploader,
            thumbnailUrl = finalThumb,
            songs = songs.distinctBy { it.videoId }
        )
    }

    private fun extractChannelId(url: String): String? {
        return try {
            val uri = URI(url)
            val segments = uri.path.split("/").filter { it.isNotBlank() }
            val channelIdx = segments.indexOf("channel")
            if (channelIdx != -1 && channelIdx + 1 < segments.size) {
                segments[channelIdx + 1]
            } else {
                segments.lastOrNull()
            }
        } catch (_: Exception) {
            url.substringAfterLast("/").substringBefore("?").takeIf { it.isNotBlank() }
        }
    }

    private fun extractPlaylistId(url: String): String? {
        val listParam = Regex("[?&]list=([A-Za-z0-9_-]+)")
            .find(url)
            ?.groupValues
            ?.getOrNull(1)
        if (!listParam.isNullOrBlank()) return listParam

        val browseId = Regex("/browse/([A-Za-z0-9_-]+)")
            .find(url)
            ?.groupValues
            ?.getOrNull(1)
        if (!browseId.isNullOrBlank()) return browseId

        return url.substringAfterLast("/")
            .substringBefore("?")
            .takeIf { it.startsWith("OLAK") || it.startsWith("PL") || it.startsWith("MPRE") }
    }

    private fun extractVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return Regex("(?:v=|youtu\\.be/|shorts/)([A-Za-z0-9_-]{11})")
            .find(url)
            ?.groupValues
            ?.getOrNull(1)
    }

    private fun formatDuration(seconds: Long): String? {
        if (seconds <= 0L) return null
        val mins = seconds / 60L
        val secs = seconds % 60L
        return "%d:%02d".format(mins, secs)
    }
}