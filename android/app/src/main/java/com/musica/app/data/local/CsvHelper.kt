package com.musica.app.data.local

import android.content.Context
import android.net.Uri
import com.musica.app.data.model.Song
import java.io.BufferedReader
import java.io.InputStreamReader

data class CsvParseResult(
    val songs: List<Song>,
    val failedRows: Int
)

data class CsvImportSummary(
    val added: Int,
    val skipped: Int,
    val failed: Int
)

object CsvHelper {

    fun buildPlaylistCsv(songs: List<Song>): String {
        val builder = StringBuilder()
        builder.append("title,artists,album,duration,videoId,thumbnail\n")
        songs.forEach { song ->
            builder.append(csvEscape(song.title)).append(',')
            builder.append(csvEscape(song.artists.joinToString(", "))).append(',')
            builder.append(csvEscape(song.album ?: "")).append(',')
            builder.append(csvEscape(song.duration ?: "")).append(',')
            builder.append(csvEscape(song.videoId)).append(',')
            builder.append(csvEscape(song.thumbnail ?: "")).append('\n')
        }
        return builder.toString()
    }

    fun parsePlaylistCsv(context: Context, uri: Uri): CsvParseResult {
        val lines = context.contentResolver.openInputStream(uri)?.use { stream ->
            BufferedReader(InputStreamReader(stream)).readLines()
        } ?: throw Exception("Unable to read CSV file")

        if (lines.isEmpty()) {
            throw Exception("CSV file is empty")
        }

        val header = parseCsvLine(lines.first()).map { it.trim().lowercase() }
        val videoIdIndex = header.indexOfFirst { it == "videoid" || it == "video_id" || it == "id" }
        if (videoIdIndex == -1) {
            throw Exception("CSV must contain a 'videoId' column")
        }

        val titleIndex = header.indexOfFirst { it == "title" || it == "name" }
        val artistsIndex = header.indexOfFirst { it == "artists" || it == "artist" }
        val albumIndex = header.indexOf("album")
        val durationIndex = header.indexOf("duration")
        val thumbnailIndex = header.indexOf("thumbnail")

        val songs = mutableListOf<Song>()
        var failedRows = 0

        for (i in 1 until lines.size) {
            val line = lines[i].trim()
            if (line.isEmpty()) continue

            val cols = parseCsvLine(line)
            val videoId = cols.getOrNull(videoIdIndex)?.trim().orEmpty()
            if (videoId.isBlank()) {
                failedRows++
                continue
            }

            val title = cols.getOrNull(titleIndex)?.trim().takeUnless { it.isNullOrBlank() } ?: "Unknown Title"
            val artistsRaw = cols.getOrNull(artistsIndex)?.trim().orEmpty()
            val artists = artistsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }
            val album = cols.getOrNull(albumIndex)?.trim()?.takeIf { it.isNotBlank() }
            val duration = cols.getOrNull(durationIndex)?.trim()?.takeIf { it.isNotBlank() }
            val thumbnail = cols.getOrNull(thumbnailIndex)?.trim()?.takeIf { it.isNotBlank() }
                ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

            songs.add(
                Song(
                    videoId = videoId,
                    title = title,
                    artists = artists,
                    album = album,
                    duration = duration,
                    thumbnail = thumbnail
                )
            )
        }

        return CsvParseResult(songs = songs, failedRows = failedRows)
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (
            escaped.contains(',') ||
            escaped.contains('"') ||
            escaped.contains('\n') ||
            escaped.contains('\r')
        ) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    current.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (ch == ',' && !inQuotes) {
                result.add(current.toString())
                current.clear()
            } else {
                current.append(ch)
            }
            i++
        }
        result.add(current.toString())
        return result
    }
}
