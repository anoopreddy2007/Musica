package com.musica.app.data.repository

import com.musica.app.data.extractor.AndroidDownloader
import com.musica.app.data.extractor.NewPipeExtractorInitializer
import com.musica.app.data.model.Song
import com.musica.app.data.remote.NetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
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
    private val vttCueRegex = Regex(
        """(?:(\d{1,2}):)?(\d{2}):(\d{2})[.,](\d{3})\s*-->\s*(?:(\d{1,2}):)?(\d{2}):(\d{2})[.,](\d{3})"""
    )
    private val htmlTagRegex = Regex("""<[^>]+>""")

    private val parenTagRegex = Regex(
        """\((?:Official|Lyric|Lyrical|Audio|Video|HD|4K|8K|Visualizer|Full Song|Full Video|Video Song|Remaster|Explicit|From\s+["']?[^)]+|Theme|BGM|Reprise|Unplugged|Slowed|Reverb).*?\)""",
        RegexOption.IGNORE_CASE
    )
    private val bracketTagRegex = Regex(
        """\[(?:Official|Lyric|Lyrical|Audio|Video|HD|4K|8K|Visualizer|Full Song|Full Video|Video Song|Remaster|Explicit|From\s+["']?[^\]]+|Theme|BGM|Reprise|Unplugged).*?]""",
        RegexOption.IGNORE_CASE
    )
    private val pipeSuffixRegex = Regex("""\s*[|•]\s*.*$""")
    private val videoSuffixRegex = Regex(
        """\s*-\s*(?:Official\s*)?(?:Video\s*Song|Lyric\s*Video|Lyrical\s*Video|Full\s*Video|Full\s*Song|Audio\s*Song|HD\s*Video|4K\s*Video).*$""",
        RegexOption.IGNORE_CASE
    )
    private val featRegex = Regex("""\s*(?:\(|\[)?(?:feat\.?|ft\.?|with)\s+[^)\]]+(?:\)|\])?""", RegexOption.IGNORE_CASE)
    private val mplytBrowseIdRegex = Regex(""""browseId"\s*:\s*"(MPLYt[^"]+)"""")

    suspend fun getLyrics(song: Song, durationMs: Long = 0L): SongLyrics = withContext(Dispatchers.IO) {
        val durationSec = parseDurationSeconds(song, durationMs)
        val cacheKey = "${song.videoId}_${durationSec ?: 0}"
        memoryCache[cacheKey]?.let { return@withContext it }

        val rawArtist = cleanArtistName(song.artists.firstOrNull().orEmpty())
        val (cleanTitle, primaryArtist) = extractTitleAndArtist(song.title, rawArtist)
        val shortTitle = cleanTitle
            .replace(Regex("""\([^)]*\)"""), "")
            .replace(Regex("""\[[^\]]*]"""), "")
            .trim()
            .ifBlank { cleanTitle }

        val collectedCandidates = mutableListOf<LyricsCandidate>()
        var bestPlainLines: List<String> = emptyList()

        fun mergeResults(cands: List<LyricsCandidate>, plain: List<String>) {
            cands.forEach { cand ->
                if (collectedCandidates.none { it.id == cand.id || it.syncedLines == cand.syncedLines }) {
                    collectedCandidates.add(cand)
                }
            }
            if (bestPlainLines.isEmpty() && plain.isNotEmpty()) {
                bestPlainLines = plain
            }
        }

        // 1. Exact /api/get match
        fetchExactMatch(cleanTitle, primaryArtist, durationSec)?.let { exact ->
            if (exact.syncedLines.isNotEmpty()) {
                collectedCandidates.add(exact)
            }
        }

        // 2. Structured search with title + artist
        if (primaryArtist.isNotBlank()) {
            val (cands, plain) = fetchSearch(
                trackName = cleanTitle,
                artistName = primaryArtist,
                query = null,
                durationSec = durationSec
            )
            mergeResults(cands, plain)
        }

        // 3. Structured search with title only (catches film tracks where composer != singer)
        if (collectedCandidates.isEmpty()) {
            val (cands, plain) = fetchSearch(
                trackName = shortTitle,
                artistName = null,
                query = null,
                durationSec = durationSec
            )
            mergeResults(cands, plain)
        }

        // 4. Fuzzy full-text query with phonetic variants (catches Paatha Edathila / Paartha Idathila)
        if (collectedCandidates.isEmpty() && bestPlainLines.isEmpty()) {
            val titleVariants = buildTitleVariants(shortTitle)
            for (variant in titleVariants) {
                val queryStr = if (primaryArtist.isNotBlank()) "$variant $primaryArtist" else variant
                val (cands, plain) = fetchSearch(
                    trackName = null,
                    artistName = null,
                    query = queryStr,
                    durationSec = durationSec
                )
                mergeResults(cands, plain)
                if (collectedCandidates.isNotEmpty() || bestPlainLines.isNotEmpty()) break

                if (primaryArtist.isNotBlank()) {
                    val (candsNoArtist, plainNoArtist) = fetchSearch(
                        trackName = null,
                        artistName = null,
                        query = variant,
                        durationSec = durationSec
                    )
                    mergeResults(candsNoArtist, plainNoArtist)
                    if (collectedCandidates.isNotEmpty() || bestPlainLines.isNotEmpty()) break
                }
            }
        }

        // 5. Fallback to YouTube Captions / Subtitles via NewPipe Extractor
        if (collectedCandidates.isEmpty() && bestPlainLines.isEmpty() && song.videoId.isNotBlank()) {
            val ytLines = fetchYouTubeCaptions(song.videoId)
            if (ytLines.isNotEmpty()) {
                collectedCandidates.add(
                    LyricsCandidate(
                        id = song.videoId.hashCode(),
                        trackName = shortTitle,
                        artistName = primaryArtist,
                        albumName = song.album.orEmpty(),
                        durationSec = durationSec ?: 0,
                        syncedLines = ytLines
                    )
                )
            }
        }

        // 6. Fallback to YouTube Music internal lyrics tab (MPLYt browseId)
        if (collectedCandidates.isEmpty() && bestPlainLines.isEmpty() && song.videoId.isNotBlank()) {
            bestPlainLines = fetchYouTubeMusicLyrics(song.videoId)
        }

        val sortedCandidates = collectedCandidates.sortedBy { cand ->
            if (durationSec != null && durationSec > 0 && cand.durationSec > 0) {
                abs(durationSec - cand.durationSec)
            } else {
                0
            }
        }

        val bestCandidate = sortedCandidates.firstOrNull()
        val fetched = if (bestCandidate != null) {
            SongLyrics(
                syncedLines = bestCandidate.syncedLines,
                plainLines = bestPlainLines,
                candidates = sortedCandidates,
                matchedDurationSec = bestCandidate.durationSec
            )
        } else {
            SongLyrics(
                syncedLines = emptyList(),
                plainLines = bestPlainLines,
                candidates = emptyList(),
                matchedDurationSec = 0
            )
        }

        if (!fetched.isEmpty) {
            memoryCache[cacheKey] = fetched
        }
        fetched
    }

    private fun buildTitleVariants(title: String): List<String> {
        val variants = linkedSetOf(title)
        val normalized = title
            .replace(Regex("""aa""", RegexOption.IGNORE_CASE), "a")
            .replace(Regex("""ee""", RegexOption.IGNORE_CASE), "i")
            .replace(Regex("""oo""", RegexOption.IGNORE_CASE), "u")
            .replace(Regex("""th""", RegexOption.IGNORE_CASE), "t")
        if (!normalized.equals(title, ignoreCase = true)) {
            variants.add(normalized)
        }
        val words = title.split(" ").filter { it.isNotBlank() }
        if (words.size >= 2) {
            variants.add(words.take(2).joinToString(" "))
        }
        return variants.toList()
    }

    private fun fetchYouTubeCaptions(videoId: String): List<LyricLine> {
        return try {
            if (NewPipe.getDownloader() == null) {
                NewPipeExtractorInitializer.initialize(AndroidDownloader())
            }
            val extractor = ServiceList.YouTube.getStreamExtractor("https://www.youtube.com/watch?v=$videoId")
            extractor.fetchPage()

            val subtitles = extractor.subtitlesDefault
            if (subtitles.isEmpty()) return emptyList()

            val chosen = subtitles.firstOrNull { !it.isAutoGenerated && it.languageTag.startsWith("en", true) }
                ?: subtitles.firstOrNull { !it.isAutoGenerated && it.languageTag.startsWith("ta", true) }
                ?: subtitles.firstOrNull { !it.isAutoGenerated }
                ?: subtitles.firstOrNull { it.languageTag.startsWith("en", true) }
                ?: subtitles.first()

            val baseUrl = chosen.content.substringBefore("&fmt=")
            val vttUrl = "$baseUrl&fmt=vtt"

            val request = Request.Builder()
                .url(vttUrl)
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .build()

            NetworkClient.sharedOkHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return emptyList()
                parseWebVtt(body)
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun fetchYouTubeMusicLyrics(videoId: String): List<String> {
        return try {
            val mediaType = "application/json; charset=utf-8".toMediaType()
            val nextJson = """
                {
                  "context": {
                    "client": {
                      "clientName": "WEB_REMIX",
                      "clientVersion": "1.20241118.01.00",
                      "hl": "en",
                      "gl": "IN"
                    }
                  },
                  "videoId": "$videoId"
                }
            """.trimIndent()

            val nextReq = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/next?prettyPrint=false")
                .post(nextJson.toRequestBody(mediaType))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("Origin", "https://music.youtube.com")
                .build()

            val browseId = NetworkClient.sharedOkHttp.newCall(nextReq).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                mplytBrowseIdRegex.find(body)?.groupValues?.get(1)
            } ?: return emptyList()

            val browseJson = """
                {
                  "context": {
                    "client": {
                      "clientName": "WEB_REMIX",
                      "clientVersion": "1.20241118.01.00",
                      "hl": "en",
                      "gl": "IN"
                    }
                  },
                  "browseId": "$browseId"
                }
            """.trimIndent()

            val browseReq = Request.Builder()
                .url("https://music.youtube.com/youtubei/v1/browse?prettyPrint=false")
                .post(browseJson.toRequestBody(mediaType))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .header("Origin", "https://music.youtube.com")
                .build()

            NetworkClient.sharedOkHttp.newCall(browseReq).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string().orEmpty()
                val obj = JSONObject(body)
                val runs = obj.optJSONObject("contents")
                    ?.optJSONObject("sectionListRenderer")
                    ?.optJSONArray("contents")
                    ?.optJSONObject(0)
                    ?.optJSONObject("musicDescriptionShelfRenderer")
                    ?.optJSONObject("description")
                    ?.optJSONArray("runs")
                    ?: return emptyList()

                val fullText = buildString {
                    for (i in 0 until runs.length()) {
                        append(runs.optJSONObject(i)?.optString("text", "").orEmpty())
                    }
                }
                fullText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun parseWebVtt(vtt: String): List<LyricLine> {
        val result = mutableListOf<LyricLine>()
        val lines = vtt.lines()
        var i = 0

        while (i < lines.size) {
            val match = vttCueRegex.find(lines[i])
            if (match != null) {
                val hours = match.groupValues[1].toLongOrNull() ?: 0L
                val minutes = match.groupValues[2].toLongOrNull() ?: 0L
                val seconds = match.groupValues[3].toLongOrNull() ?: 0L
                val millis = match.groupValues[4].toLongOrNull() ?: 0L
                val startMs = (hours * 3_600_000L) + (minutes * 60_000L) + (seconds * 1_000L) + millis

                i++
                val textParts = mutableListOf<String>()
                while (i < lines.size && lines[i].isNotBlank()) {
                    val cleaned = lines[i]
                        .replace(htmlTagRegex, "")
                        .replace("&amp;", "&")
                        .replace("&quot;", "\"")
                        .replace("&#39;", "'")
                        .trim()
                    if (cleaned.isNotBlank() && !cleaned.startsWith("WEBVTT") && !cleaned.startsWith("Kind:") && !cleaned.startsWith("Language:")) {
                        textParts.add(cleaned)
                    }
                    i++
                }

                val combined = textParts.joinToString(" ").trim()
                if (combined.isNotBlank() && result.lastOrNull()?.text != combined) {
                    result.add(LyricLine(timestampMs = startMs, text = combined))
                }
            } else {
                i++
            }
        }

        return result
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
                .header("User-Agent", "MusicaAndroid/1.2")
                .build()

            NetworkClient.sharedOkHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return null
                parseCandidateJson(JSONObject(body))
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun fetchSearch(
        trackName: String?,
        artistName: String?,
        query: String?,
        durationSec: Int?
    ): Pair<List<LyricsCandidate>, List<String>> {
        if (trackName.isNullOrBlank() && query.isNullOrBlank()) {
            return emptyList<LyricsCandidate>() to emptyList()
        }
        return try {
            val urlBuilder = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            if (!query.isNullOrBlank()) {
                urlBuilder.addQueryParameter("q", query)
            } else {
                if (!trackName.isNullOrBlank()) {
                    urlBuilder.addQueryParameter("track_name", trackName)
                }
                if (!artistName.isNullOrBlank()) {
                    urlBuilder.addQueryParameter("artist_name", artistName)
                }
            }

            val request = Request.Builder()
                .url(urlBuilder.build())
                .header("User-Agent", "MusicaAndroid/1.2")
                .build()

            NetworkClient.sharedOkHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList<LyricsCandidate>() to emptyList()
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return emptyList<LyricsCandidate>() to emptyList()

                val array = JSONArray(body)
                if (array.length() == 0) return emptyList<LyricsCandidate>() to emptyList()

                val candidates = mutableListOf<LyricsCandidate>()
                var bestPlain: List<String> = emptyList()
                var bestPlainDurDiff = Int.MAX_VALUE

                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val cand = parseCandidateJson(obj)
                    if (cand != null && cand.syncedLines.isNotEmpty()) {
                        candidates.add(cand)
                    }

                    val plainRaw = obj.optString("plainLyrics", "").trim()
                    if (plainRaw.isNotBlank() && plainRaw != "null") {
                        val lines = plainRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        if (lines.isNotEmpty()) {
                            val objDur = obj.optDouble("duration", 0.0).toInt()
                            val diff = if (durationSec != null && durationSec > 0 && objDur > 0) {
                                abs(durationSec - objDur)
                            } else {
                                999
                            }
                            if (bestPlain.isEmpty() || diff < bestPlainDurDiff) {
                                bestPlain = lines
                                bestPlainDurDiff = diff
                            }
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
                sorted to bestPlain
            }
        } catch (_: Throwable) {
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
            .split(",", "&", "•")
            .firstOrNull()
            ?.trim()
            .orEmpty()
    }

    private fun extractTitleAndArtist(rawTitle: String, fallbackArtist: String): Pair<String, String> {
        val title = rawTitle
            .replace(pipeSuffixRegex, "")
            .replace(videoSuffixRegex, "")
            .replace(parenTagRegex, "")
            .replace(bracketTagRegex, "")
            .replace(featRegex, "")
            .replace(Regex("""\s+"""), " ")
            .trim()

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
