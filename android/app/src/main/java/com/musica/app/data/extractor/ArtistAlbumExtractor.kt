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
                    AlbumResult(
                        playlistId = id,
                        url = url,
                        title = item.name ?: "Unknown Album",
                        artistName = item.uploaderName?.removeSuffix(" - Topic")?.trim().orEmpty(),
                        thumbnailUrl = item.thumbnails.maxByOrNull { it.width }?.url,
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
        try {
            val channelUrl = "https://www.youtube.com/channel/$channelId"
            val channelExtractor = ServiceList.YouTube.getChannelExtractor(channelUrl)
            channelExtractor.fetchPage()

            val artistName = channelExtractor.name?.takeIf { it.isNotBlank() }
                ?: fallbackName.ifBlank { "Artist" }
            val avatarUrl = channelExtractor.avatars.maxByOrNull { it.width }?.url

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
                    Song(
                        videoId = videoId,
                        title = item.name ?: "Unknown Title",
                        artists = artistList,
                        album = null,
                        duration = formatDuration(item.duration),
                        thumbnail = item.thumbnails.maxByOrNull { it.width }?.url
                            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                    )
                }
                .distinctBy { it.videoId }

            val albums = searchAlbums(artistName)

            ArtistProfile(
                channelId = channelId,
                name = artistName,
                avatarUrl = avatarUrl,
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
        try {
            val playlistUrl = "https://www.youtube.com/playlist?list=$playlistId"
            val extractor = ServiceList.YouTube.getPlaylistExtractor(playlistUrl)
            extractor.fetchPage()

            val title = extractor.name?.takeIf { it.isNotBlank() }
                ?: fallbackTitle.ifBlank { "Album" }
            val uploader = extractor.uploaderName?.removeSuffix(" - Topic")?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: fallbackArtist

            val songs = mutableListOf<Song>()
            fun collect(items: List<StreamInfoItem>) {
                for (item in items) {
                    val videoId = extractVideoId(item.url) ?: continue
                    val trackArtists = item.uploaderName
                        ?.removeSuffix(" - Topic")
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { listOf(it) }
                        ?: if (uploader.isNotBlank()) listOf(uploader) else emptyList()

                    songs.add(
                        Song(
                            videoId = videoId,
                            title = item.name ?: "Unknown Title",
                            artists = trackArtists,
                            album = title,
                            duration = formatDuration(item.duration),
                            thumbnail = item.thumbnails.maxByOrNull { it.width }?.url
                                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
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

            val resolvedThumb = extractor.thumbnails.maxByOrNull { it.width }?.url
                ?: fallbackThumb
                ?: songs.firstOrNull()?.thumbnail

            AlbumDetail(
                playlistId = playlistId,
                title = title,
                artistName = uploader,
                thumbnailUrl = resolvedThumb,
                songs = songs
            )
        } catch (_: Exception) {
            null
        }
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
        return Regex("[?&]list=([A-Za-z0-9_-]+)")
            .find(url)
            ?.groupValues
            ?.getOrNull(1)
    }

    private fun extractVideoId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return Regex("(?:v=|youtu\\.be/)([A-Za-z0-9_-]{11})")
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