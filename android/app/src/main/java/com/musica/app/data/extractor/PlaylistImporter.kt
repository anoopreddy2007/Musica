package com.musica.app.data.extractor

import com.musica.app.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

data class PlaylistImportResult(
    val source: String,
    val detectedPlaylistName: String,
    val songs: List<Song>,
    val failedTracks: Int
)

private data class SpotifyTrackStub(
    val title: String,
    val artist: String,
    val durationSec: Long
)

object PlaylistImporter {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val MAX_PLAYLIST_TRACKS = 500

    init {
        NewPipeExtractorInitializer.initialize(AndroidDownloader())
    }

    suspend fun importFromUrl(
        rawUrl: String,
        onProgress: (status: String) -> Unit = {}
    ): Result<PlaylistImportResult> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (url.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please paste a playlist link."))
        }

        try {
            when {
                isSpotifyPlaylistUrl(url) -> importSpotifyPlaylist(url, onProgress)
                isYouTubePlaylistUrl(url) -> importYouTubePlaylist(url, onProgress)
                else -> Result.failure(
                    IllegalArgumentException(
                        "Unsupported link. Paste a YouTube, YouTube Music, or Spotify playlist URL."
                    )
                )
            }
        } catch (t: Throwable) {
            Result.failure(
                Exception(t.message ?: "Failed to import playlist from link.")
            )
        }
    }

    // =========================================================
    // URL DETECTION
    // =========================================================

    private fun isYouTubePlaylistUrl(url: String): Boolean {
        val lower = url.lowercase()
        val isYtHost = "youtube.com" in lower || "youtu.be" in lower
        return isYtHost && "list=" in lower
    }

    private fun isSpotifyPlaylistUrl(url: String): Boolean {
        val lower = url.lowercase()
        return ("open.spotify.com/" in lower && "/playlist/" in lower) ||
            lower.startsWith("spotify:playlist:")
    }

    private fun extractYouTubePlaylistId(rawUrl: String): String? {
        val listRegex = Regex("[?&]list=([A-Za-z0-9_-]+)")
        return listRegex.find(rawUrl)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
    }

    private fun extractSpotifyPlaylistId(rawUrl: String): String? {
        if (rawUrl.startsWith("spotify:playlist:", ignoreCase = true)) {
            return rawUrl.substringAfter("spotify:playlist:").substringBefore("?").trim()
                .takeIf { it.isNotBlank() }
        }
        val regex = Regex("open\\.spotify\\.com/(?:intl-[a-z-]+/)?playlist/([A-Za-z0-9]+)")
        return regex.find(rawUrl)?.groupValues?.getOrNull(1)
    }

    // =========================================================
    // YOUTUBE / YOUTUBE MUSIC PLAYLIST IMPORT
    // =========================================================

    private fun importYouTubePlaylist(
        rawUrl: String,
        onProgress: (String) -> Unit
    ): Result<PlaylistImportResult> {
        val playlistId = extractYouTubePlaylistId(rawUrl)
            ?: return Result.failure(IllegalArgumentException("Could not find playlist ID in YouTube link."))

        if (playlistId.equals("LM", ignoreCase = true)) {
            return Result.failure(
                IllegalArgumentException(
                    "YouTube Music 'Liked Music' (list=LM) is private to your account and cannot be imported via link."
                )
            )
        }

        val sourceLabel = if (rawUrl.contains("music.youtube.com", ignoreCase = true)) {
            "YouTube Music"
        } else {
            "YouTube"
        }

        // 1. Try NewPipeExtractor first (works across Android 8–16 with desugar_jdk_libs_nio)
        val newPipeResult = runCatching {
            importViaNewPipe(playlistId, sourceLabel, onProgress)
        }.getOrNull()

        if (newPipeResult != null && newPipeResult.isSuccess) {
            return newPipeResult
        }

        // 2. Fallback to direct ytInitialData HTML scraping (handles mixes & fallback layouts)
        return importViaYtInitialData(playlistId, sourceLabel, onProgress)
    }

    private fun importViaNewPipe(
        playlistId: String,
        sourceLabel: String,
        onProgress: (String) -> Unit
    ): Result<PlaylistImportResult> {
        onProgress("Fetching $sourceLabel playlist...")
        val canonicalUrl = "https://www.youtube.com/playlist?list=$playlistId"
        val extractor = ServiceList.YouTube.getPlaylistExtractor(canonicalUrl)
        extractor.fetchPage()

        val playlistTitle = extractor.name?.takeIf { it.isNotBlank() } ?: "$sourceLabel Playlist"
        val songs = mutableListOf<Song>()
        val seenIds = mutableSetOf<String>()
        var failedCount = 0

        fun collectItems(items: List<StreamInfoItem>) {
            for (item in items) {
                if (songs.size >= MAX_PLAYLIST_TRACKS) break
                val videoId = extractVideoIdFromUrl(item.url)
                if (videoId.isNullOrBlank()) {
                    failedCount++
                    continue
                }
                if (!seenIds.add(videoId)) continue

                val thumb = item.thumbnails.maxByOrNull { it.width }?.url
                    ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                val artistList = item.uploaderName
                    ?.takeIf { it.isNotBlank() }
                    ?.let { listOf(it.removeSuffix(" - Topic").trim()) }
                    ?: emptyList()

                songs.add(
                    Song(
                        videoId = videoId,
                        title = item.name ?: "Unknown Title",
                        artists = artistList,
                        album = null,
                        duration = formatDuration(item.duration),
                        thumbnail = thumb
                    )
                )
            }
        }

        var page = extractor.initialPage
        collectItems(page.items)
        onProgress("Fetched ${songs.size} tracks...")

        while (page.hasNextPage() && songs.size < MAX_PLAYLIST_TRACKS) {
            page = extractor.getPage(page.nextPage)
            collectItems(page.items)
            onProgress("Fetched ${songs.size} tracks...")
        }

        if (songs.isEmpty()) {
            return Result.failure(Exception("No playable songs found in this $sourceLabel playlist."))
        }

        return Result.success(
            PlaylistImportResult(
                source = sourceLabel,
                detectedPlaylistName = playlistTitle.take(80),
                songs = songs,
                failedTracks = failedCount
            )
        )
    }

    private fun importViaYtInitialData(
        playlistId: String,
        sourceLabel: String,
        onProgress: (String) -> Unit
    ): Result<PlaylistImportResult> {
        onProgress("Reading $sourceLabel page...")
        val pageUrl = if (playlistId.startsWith("RD")) {
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=$playlistId&hl=en"
        } else {
            "https://www.youtube.com/playlist?list=$playlistId&hl=en"
        }

        val request = Request.Builder()
            .url(pageUrl)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
            )
            .header("Accept-Language", "en-US,en;q=0.9")
            .build()

        val html = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw Exception("Could not load playlist (HTTP ${response.code}). Make sure it is Public or Unlisted.")
            }
            response.body?.string().orEmpty()
        }

        val initialDataJson = extractYtInitialData(html)
            ?: throw Exception("Could not read playlist metadata. Ensure the playlist is Public or Unlisted.")

        val root = JSONObject(initialDataJson)
        val playlistTitle = root
            .optJSONObject("metadata")
            ?.optJSONObject("playlistMetadataRenderer")
            ?.optString("title")
            ?.takeIf { it.isNotBlank() }
            ?: "$sourceLabel Playlist"

        val songs = mutableListOf<Song>()
        val seenIds = mutableSetOf<String>()

        // Standard playlist contents
        val standardContents = root
            .optJSONObject("contents")
            ?.optJSONObject("twoColumnBrowseResultsRenderer")
            ?.optJSONArray("tabs")
            ?.optJSONObject(0)
            ?.optJSONObject("tabRenderer")
            ?.optJSONObject("content")
            ?.optJSONObject("sectionListRenderer")
            ?.optJSONArray("contents")
            ?.optJSONObject(0)
            ?.optJSONObject("itemSectionRenderer")
            ?.optJSONArray("contents")
            ?.optJSONObject(0)
            ?.optJSONObject("playlistVideoListRenderer")
            ?.optJSONArray("contents")

        if (standardContents != null) {
            for (i in 0 until standardContents.length()) {
                if (songs.size >= MAX_PLAYLIST_TRACKS) break
                val renderer = standardContents.optJSONObject(i)
                    ?.optJSONObject("playlistVideoRenderer")
                    ?: continue
                parseVideoRenderer(renderer, seenIds)?.let { songs.add(it) }
            }
        }

        // Mix / Radio panel contents (for RD... / RDCLAK5uy_... YouTube Music playlists)
        if (songs.isEmpty()) {
            val panelContents = root
                .optJSONObject("contents")
                ?.optJSONObject("twoColumnWatchNextResults")
                ?.optJSONObject("playlist")
                ?.optJSONObject("playlist")
                ?.optJSONArray("contents")

            if (panelContents != null) {
                for (i in 0 until panelContents.length()) {
                    if (songs.size >= MAX_PLAYLIST_TRACKS) break
                    val renderer = panelContents.optJSONObject(i)
                        ?.optJSONObject("playlistPanelVideoRenderer")
                        ?: continue
                    parseVideoRenderer(renderer, seenIds)?.let { songs.add(it) }
                }
            }
        }

        onProgress("Fetched ${songs.size} tracks...")

        if (songs.isEmpty()) {
            return Result.failure(
                Exception("No playable songs found. Make sure the playlist is set to Public or Unlisted.")
            )
        }

        return Result.success(
            PlaylistImportResult(
                source = sourceLabel,
                detectedPlaylistName = playlistTitle.take(80),
                songs = songs,
                failedTracks = 0
            )
        )
    }

    private fun parseVideoRenderer(renderer: JSONObject, seenIds: MutableSet<String>): Song? {
        val videoId = renderer.optString("videoId").trim()
        if (videoId.isBlank() || !seenIds.add(videoId)) return null

        val title = extractRunsText(renderer.optJSONObject("title")).ifBlank { "Unknown Title" }
        val channel = extractRunsText(renderer.optJSONObject("shortBylineText"))
            .ifBlank { extractRunsText(renderer.optJSONObject("longBylineText")) }
            .removeSuffix(" - Topic")
            .trim()
        val durationText = extractRunsText(renderer.optJSONObject("lengthText"))
            .takeIf { it.isNotBlank() }
            ?: parseLengthSeconds(renderer.optString("lengthSeconds"))

        val thumbs = renderer.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        val bestThumb = thumbs
            ?.optJSONObject((thumbs.length() - 1).coerceAtLeast(0))
            ?.optString("url")
            ?.takeIf { it.isNotBlank() }
            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        return Song(
            videoId = videoId,
            title = title,
            artists = if (channel.isNotBlank()) listOf(channel) else emptyList(),
            album = null,
            duration = durationText,
            thumbnail = bestThumb
        )
    }

    private fun extractYtInitialData(html: String): String? {
        val marker = "var ytInitialData = "
        val startIdx = html.indexOf(marker).takeIf { it >= 0 }?.plus(marker.length)
            ?: html.indexOf("ytInitialData\" : ").takeIf { it >= 0 }?.plus("ytInitialData\" : ".length)
            ?: return null

        var depth = 0
        var inString = false
        var escape = false
        for (i in startIdx until html.length) {
            val c = html[i]
            if (escape) {
                escape = false
                continue
            }
            if (c == '\\' && inString) {
                escape = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        return html.substring(startIdx, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun extractRunsText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple.trim()
        val runs = obj.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }.trim()
    }

    private fun parseLengthSeconds(raw: String): String? {
        val sec = raw.toLongOrNull() ?: return null
        return formatDuration(sec)
    }

    // =========================================================
    // SPOTIFY PUBLIC PLAYLIST IMPORT (NO LOGIN / NO API KEY)
    // =========================================================

    private suspend fun importSpotifyPlaylist(
        rawUrl: String,
        onProgress: (String) -> Unit
    ): Result<PlaylistImportResult> {
        val playlistId = extractSpotifyPlaylistId(rawUrl)
            ?: return Result.failure(IllegalArgumentException("Invalid Spotify playlist link."))

        onProgress("Reading Spotify playlist...")
        val embedUrl = "https://open.spotify.com/embed/playlist/$playlistId"
        val request = Request.Builder()
            .url(embedUrl)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"
            )
            .build()

        val html = httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw Exception("Could not load Spotify playlist (HTTP ${response.code}). Make sure the playlist is public.")
            }
            response.body?.string().orEmpty()
        }

        val (playlistTitle, stubs) = parseSpotifyEmbedHtml(html)
        if (stubs.isEmpty()) {
            return Result.failure(
                Exception("No tracks found. Make sure the Spotify playlist is set to Public.")
            )
        }

        val cappedStubs = stubs.take(MAX_PLAYLIST_TRACKS)
        val total = cappedStubs.size
        val completed = AtomicInteger(0)
        val failed = AtomicInteger(0)
        val semaphore = Semaphore(4)

        onProgress("Matching 0 / $total songs on YouTube Music...")

        val matchedSongs = coroutineScope {
            cappedStubs.map { stub ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val match = searchYouTubeMusicMatch(stub)
                        val done = completed.incrementAndGet()
                        onProgress("Matching $done / $total songs...")
                        if (match == null) {
                            failed.incrementAndGet()
                        }
                        match
                    }
                }
            }.awaitAll().filterNotNull()
        }

        if (matchedSongs.isEmpty()) {
            return Result.failure(Exception("Could not match any Spotify tracks on YouTube Music."))
        }

        return Result.success(
            PlaylistImportResult(
                source = "Spotify",
                detectedPlaylistName = playlistTitle.take(80),
                songs = matchedSongs,
                failedTracks = failed.get()
            )
        )
    }

    private fun parseSpotifyEmbedHtml(html: String): Pair<String, List<SpotifyTrackStub>> {
        val nextDataRegex = Regex(
            "<script id=\"__NEXT_DATA__\"[^>]*>(.*?)</script>",
            setOf(RegexOption.DOT_MATCHES_ALL)
        )
        val jsonText = nextDataRegex.find(html)?.groupValues?.getOrNull(1)
            ?: throw Exception("Unable to parse Spotify playlist metadata.")

        val root = JSONObject(jsonText)
        val entity = root
            .optJSONObject("props")
            ?.optJSONObject("pageProps")
            ?.optJSONObject("state")
            ?.optJSONObject("data")
            ?.optJSONObject("entity")
            ?: throw Exception("Spotify playlist data unavailable. Ensure the playlist is public.")

        val title = entity.optString("name").ifBlank {
            entity.optString("title").ifBlank { "Spotify Playlist" }
        }

        val trackList: JSONArray = entity.optJSONArray("trackList") ?: JSONArray()
        val stubs = mutableListOf<SpotifyTrackStub>()

        for (i in 0 until trackList.length()) {
            val item = trackList.optJSONObject(i) ?: continue
            val trackTitle = item.optString("title").trim()
            val artistSubtitle = item.optString("subtitle").trim()
            val durationMs = item.optLong("duration", 0L)
            if (trackTitle.isNotBlank()) {
                stubs.add(
                    SpotifyTrackStub(
                        title = trackTitle,
                        artist = artistSubtitle,
                        durationSec = durationMs / 1000L
                    )
                )
            }
        }

        return title to stubs
    }

    private fun searchYouTubeMusicMatch(stub: SpotifyTrackStub): Song? {
        return try {
            val query = if (stub.artist.isNotBlank()) {
                "${stub.title} ${stub.artist}"
            } else {
                stub.title
            }

            val searchExtractor = ServiceList.YouTube.getSearchExtractor(
                query,
                listOf("music_songs"),
                ""
            )
            searchExtractor.fetchPage()

            val candidates = searchExtractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .take(5)

            val fallbackCandidates = if (candidates.isEmpty()) {
                val generalSearch = ServiceList.YouTube.getSearchExtractor(query)
                generalSearch.fetchPage()
                generalSearch.initialPage.items.filterIsInstance<StreamInfoItem>().take(5)
            } else {
                candidates
            }

            if (fallbackCandidates.isEmpty()) return null

            val best = if (stub.durationSec > 0L) {
                fallbackCandidates.minByOrNull { candidate ->
                    if (candidate.duration > 0L) abs(candidate.duration - stub.durationSec) else 999L
                } ?: fallbackCandidates.first()
            } else {
                fallbackCandidates.first()
            }

            val videoId = extractVideoIdFromUrl(best.url) ?: return null
            val thumb = best.thumbnails.maxByOrNull { it.width }?.url
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
            val artists = stub.artist
                .split(",")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .ifEmpty {
                    listOfNotNull(best.uploaderName?.removeSuffix(" - Topic")?.trim())
                }

            Song(
                videoId = videoId,
                title = stub.title,
                artists = artists,
                album = null,
                duration = formatDuration(best.duration.takeIf { it > 0L } ?: stub.durationSec),
                thumbnail = thumb
            )
        } catch (_: Throwable) {
            null
        }
    }

    // =========================================================
    // HELPERS
    // =========================================================

    private fun extractVideoIdFromUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return try {
            val uri = URI(url)
            val query = uri.query.orEmpty()
            val vParam = query.split("&")
                .firstOrNull { it.startsWith("v=") }
                ?.substringAfter("v=")
            if (!vParam.isNullOrBlank()) {
                vParam
            } else if (uri.host?.contains("youtu.be") == true) {
                uri.path.trimStart('/').takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (_: Exception) {
            Regex("(?:v=|youtu\\.be/)([A-Za-z0-9_-]{11})")
                .find(url)
                ?.groupValues
                ?.getOrNull(1)
        }
    }

    private fun formatDuration(seconds: Long): String? {
        if (seconds <= 0L) return null
        val mins = seconds / 60L
        val secs = seconds % 60L
        return "%d:%02d".format(mins, secs)
    }
}