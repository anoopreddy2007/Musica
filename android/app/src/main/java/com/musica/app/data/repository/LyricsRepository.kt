package com.musica.app.data.repository

import com.musica.app.data.model.Song
import com.musica.app.data.remote.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class SongLyrics(
    val syncedLines: List<LyricLine>,
    val plainLines: List<String>
) {
    val isSynced: Boolean get() = syncedLines.isNotEmpty()
    val isEmpty: Boolean get() = syncedLines.isEmpty() && plainLines.isEmpty()
}

object LyricsRepository {

    private val memoryCache = ConcurrentHashMap<String, SongLyrics>()
    private val timestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?]""")
    private val parenTagRegex = Regex(
        """\((?:Official|Lyric|Audio|Video|HD|4K|Visualizer|Full Song).*?\)""",
        RegexOption.IGNORE_CASE
    )
    private val bracketTagRegex = Regex(
        """\[(?:Official|Lyric|Audio|Video|HD|4K|Visualizer|Full Song).*?]""",
        RegexOption.IGNORE_CASE
    )

    suspend fun getLyrics(song: Song, durationMs: Long = 0L): SongLyrics = withContext(Dispatchers.IO) {
        memoryCache[song.videoId]?.let { return@withContext it }

        val cleanTitle = cleanTrackTitle(song.title)
        val primaryArtist = song.artists.firstOrNull()?.trim().orEmpty()
        val durationSec = parseDurationSeconds(song, durationMs)

        val fetched = fetchExactMatch(cleanTitle, primaryArtist, durationSec)
            ?: fetchSearchMatch(cleanTitle, primaryArtist, durationSec)
            ?: SongLyrics(emptyList(), emptyList())

        if (!fetched.isEmpty) {
            memoryCache[song.videoId] = fetched
        }
        fetched
    }

    private fun fetchExactMatch(title: String, artist: String, durationSec: Int?): SongLyrics? {
        if (title.isBlank()) return null
        return try {
            val urlBuilder = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title)
            if (artist.isNotBlank()) {
                urlBuilder.addQueryParameter("artist_name", artist)
            }
            if (durationSec != null && durationSec > 0) {
                urlBuilder.addQueryParameter("duration", durationSec.toString())
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", "MusicaAndroid/1.0")
                .build()

            NetworkClient.sharedOkHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return null
                parseLyricsJson(JSONObject(body))
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchSearchMatch(title: String, artist: String, durationSec: Int?): SongLyrics? {
        if (title.isBlank()) return null
        return try {
            val query = if (artist.isNotBlank()) "$title $artist" else title
            val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                .addQueryParameter("q", query)
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "MusicaAndroid/1.0")
                .build()

            NetworkClient.sharedOkHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return null

                val array = JSONArray(body)
                if (array.length() == 0) return null

                var bestSynced: Pair<Int, SongLyrics>? = null
                var fallbackPlain: SongLyrics? = null

                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val parsed = parseLyricsJson(obj)
                    if (parsed.isSynced) {
                        val candidateDur = obj.optDouble("duration", -1.0).toInt()
                        val diff = if (durationSec != null && durationSec > 0 && candidateDur > 0) {
                            abs(durationSec - candidateDur)
                        } else {
                            i * 5
                        }
                        if (bestSynced == null || diff < bestSynced.first) {
                            bestSynced = diff to parsed
                        }
                    } else if (fallbackPlain == null && !parsed.isEmpty) {
                        fallbackPlain = parsed
                    }
                }
                bestSynced?.second ?: fallbackPlain
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseDurationSeconds(song: Song, playerDurationMs: Long): Int? {
        if (playerDurationMs > 0L) {
            return (playerDurationMs / 1000L).toInt()
        }
        val text = song.duration?.trim().orEmpty()
        if (text.isBlank()) return null
        val parts = text.split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    }

    private fun parseLyricsJson(obj: JSONObject): SongLyrics {
        val syncedRaw = obj.optString("syncedLyrics", "").trim()
        val plainRaw = obj.optString("plainLyrics", "").trim()

        val syncedLines = if (syncedRaw.isNotBlank() && syncedRaw != "null") {
            parseLrc(syncedRaw)
        } else {
            emptyList()
        }

        val plainLines = if (plainRaw.isNotBlank() && plainRaw != "null") {
            plainRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            emptyList()
        }

        return SongLyrics(syncedLines = syncedLines, plainLines = plainLines)
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()

        for (rawLine in lrc.lines()) {
            val matches = timestampRegex.findAll(rawLine).toList()
            if (matches.isEmpty()) continue

            val lyricText = rawLine.replace(timestampRegex, "").trim()
            if (lyricText.isBlank()) continue

            for (match in matches) {
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fractionStr = match.groupValues[3]
                val millis = when (fractionStr.length) {
                    0 -> 0L
                    1 -> (fractionStr.toLongOrNull() ?: 0L) * 100L
                    2 -> (fractionStr.toLongOrNull() ?: 0L) * 10L
                    else -> fractionStr.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = (minutes * 60_000L) + (seconds * 1_000L) + millis
                result.add(LyricLine(timestampMs = totalMs, text = lyricText))
            }
        }

        return result.sortedBy { it.timestampMs }
    }

    private fun cleanTrackTitle(raw: String): String {
        return raw
            .replace(parenTagRegex, "")
            .replace(bracketTagRegex, "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}