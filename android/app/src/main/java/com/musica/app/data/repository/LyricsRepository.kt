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

data class LyricsCandidate(
    val id: Int,
    val trackName: String,
    val artistName: String,
    val albumName: String,
    val durationSec: Int,
    val syncedLines: List<LyricLine>
)

data class SongLyrics(
    val syncedLines: List<LyricLine>,
    val plainLines: List<String>,
    val candidates: List<LyricsCandidate> = emptyList(),
    val matchedDurationSec: Int = 0
) {
    val isSynced: Boolean get() = syncedLines.isNotEmpty()
    val isEmpty: Boolean get() = syncedLines.isEmpty() && plainLines.isEmpty()
}

object LyricsRepository {

    private val memoryCache = ConcurrentHashMap<String, SongLyrics>()
    private val timestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:\.(\d{1,3}))?]""")
    private val parenTagRegex = Regex(
        """\((?:Official|Lyric|Audio|Video|HD|4K|Visualizer|Full Song|Remaster|Explicit).*?\)""",
        RegexOption.IGNORE_CASE
    )
    private val bracketTagRegex = Regex(
        """\[(?:Official|Lyric|Audio|Video|HD|4K|Visualizer|Full Song|Remaster|Explicit).*?]""",
        RegexOption.IGNORE_CASE
    )
    private val featRegex = Regex("""\s*(?:\(|\[)?(?:feat\.?|ft\.?)\s+[^)\]]+(?:\)|\])?""", RegexOption.IGNORE_CASE)

    suspend fun getLyrics(song: Song, durationMs: Long = 0L): SongLyrics = withContext(Dispatchers.IO) {
        val durationSec = parseDurationSeconds(song, durationMs)
        val cacheKey = "${song.videoId}_${durationSec ?: 0}"
        memoryCache[cacheKey]?.let { return@withContext it }

        val rawArtist = cleanArtistName(song.artists.firstOrNull().orEmpty())
        val (cleanTitle, primaryArtist) = extractTitleAndArtist(song.title, rawArtist)

        // Fetch both exact /api/get and all /api/search candidates so we can rank by duration
        val exactMatch = fetchExactMatch(cleanTitle, primaryArtist, durationSec)
        val searchResult = fetchSearchCandidates(cleanTitle, primaryArtist, durationSec)

        val allCandidates = buildList {
            if (exactMatch != null && exactMatch.syncedLines.isNotEmpty()) {
                add(exactMatch)
            }
            searchResult.first.forEach { cand ->
                if (none { it.id == cand.id || it.syncedLines == cand.syncedLines }) {
                    add(cand)
                }
            }
        }.sortedBy { cand ->
            if (durationSec != null && durationSec > 0 && cand.durationSec > 0) {
                abs(durationSec - cand.durationSec)
            } else {
                0
            }
        }

        val bestCandidate = allCandidates.firstOrNull()
        val fetched = if (bestCandidate != null) {
            SongLyrics(
                syncedLines = bestCandidate.syncedLines,
                plainLines = searchResult.second,
                candidates = allCandidates,
                matchedDurationSec = bestCandidate.durationSec
            )
        } else {
            SongLyrics(
                syncedLines = emptyList(),
                plainLines = searchResult.second,
                candidates = emptyList(),
                matchedDurationSec = 0
            )
        }

        if (!fetched.isEmpty) {
            memoryCache[cacheKey] = fetched
        }
        fetched
    }

    private fun fetchExactMatch(title: String, artist: String, durationSec: Int?): LyricsCandidate? {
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
                parseCandidateJson(JSONObject(body))
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchSearchCandidates(
        title: String,
        artist: String,
        durationSec: Int?
    ): Pair<List<LyricsCandidate>, List<String>> {
        if (title.isBlank()) return emptyList<LyricsCandidate>() to emptyList()
        return try {
            val urlBuilder = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
                .addQueryParameter("track_name", title)
            if (artist.isNotBlank()) {
                urlBuilder.addQueryParameter("artist_name", artist)
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", "MusicaAndroid/1.0")
                .build()

            NetworkClient.sharedOkHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList<LyricsCandidate>() to emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return emptyList<LyricsCandidate>() to emptyList()

                val array = JSONArray(body)
                if (array.length() == 0) return emptyList<LyricsCandidate>() to emptyList()

                val candidates = mutableListOf<LyricsCandidate>()
                var fallbackPlain: List<String> = emptyList()

                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val cand = parseCandidateJson(obj)
                    if (cand != null && cand.syncedLines.isNotEmpty()) {
                        candidates.add(cand)
                    } else if (fallbackPlain.isEmpty()) {
                        val plainRaw = obj.optString("plainLyrics", "").trim()
                        if (plainRaw.isNotBlank() && plainRaw != "null") {
                            fallbackPlain = plainRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        }
                    }
                }

                val sorted = candidates.sortedBy { cand ->
                    if (durationSec != null && durationSec > 0 && cand.durationSec > 0) {
                        abs(durationSec - cand.durationSec)
                    } else {
                        0
                    }
                }
                sorted to fallbackPlain
            }
        } catch (_: Exception) {
            emptyList<LyricsCandidate>() to emptyList()
        }
    }

    private fun parseCandidateJson(obj: JSONObject): LyricsCandidate? {
        val syncedRaw = obj.optString("syncedLyrics", "").trim()
        if (syncedRaw.isBlank() || syncedRaw == "null") return null

        val syncedLines = parseLrc(syncedRaw)
        if (syncedLines.isEmpty()) return null

        return LyricsCandidate(
            id = obj.optInt("id", syncedLines.hashCode()),
            trackName = obj.optString("trackName", ""),
            artistName = obj.optString("artistName", ""),
            albumName = obj.optString("albumName", ""),
            durationSec = obj.optDouble("duration", 0.0).toInt(),
            syncedLines = syncedLines
        )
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

    private fun cleanArtistName(raw: String): String {
        return raw
            .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""VEVO$""", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun extractTitleAndArtist(rawTitle: String, fallbackArtist: String): Pair<String, String> {
        var title = rawTitle
            .replace(parenTagRegex, "")
            .replace(bracketTagRegex, "")
            .replace(featRegex, "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        // Handle YouTube titles formatted as "Artist - Song Title"
        val dashParts = title.split(" - ", limit = 2)
        if (dashParts.size == 2) {
            val left = dashParts[0].trim()
            val right = dashParts[1].trim()
            if (fallbackArtist.isBlank() || left.equals(fallbackArtist, ignoreCase = true)) {
                return right to (fallbackArtist.ifBlank { left })
            }
        }

        return title to fallbackArtist
    }
}