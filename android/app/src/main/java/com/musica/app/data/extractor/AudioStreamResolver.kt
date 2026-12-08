package com.musica.app.data.extractor

import android.content.Context
import com.musica.app.data.local.AppSettings
import com.musica.app.data.local.StreamQuality
import com.musica.app.data.model.Song
import com.musica.app.util.ThumbnailUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.AudioStream
import java.io.IOException

data class ResolvedAudio(
    val song: Song,
    val url: String,
    val mimeType: String?,
    val bitrate: Int,
    val resolvedTitle: String? = null,
    val resolvedThumbnail: String? = null
)

class AudioStreamResolver(
    context: Context
) {
    private val appSettings = AppSettings(context)

    init {
        NewPipeExtractorInitializer.initialize(
            AndroidDownloader()
        )
    }

    suspend fun resolve(
        song: Song,
        quality: StreamQuality = appSettings.streamQuality.value
    ): Result<ResolvedAudio> {
        return withContext(Dispatchers.IO) {
            try {
                val service = ServiceList.YouTube
                val streamInfo = service.getStreamExtractor(
                    "https://www.youtube.com/watch?v=${song.videoId}"
                )
                streamInfo.fetchPage()

                val audioStreams = streamInfo.audioStreams
                if (audioStreams.isEmpty()) {
                    appSettings.recordExtraction(false, "No audio stream available")
                    return@withContext Result.failure(
                        Exception("This track is currently unavailable for audio playback.")
                    )
                }

                val selectedStream = selectAudioStream(audioStreams, quality)
                appSettings.recordExtraction(true, "Healthy")

                val rawBestThumb = runCatching {
                    streamInfo.thumbnails.maxByOrNull { it.width }?.url
                }.getOrNull() ?: song.thumbnail

                val bestThumb = ThumbnailUtils.toHighRes(
                    url = rawBestThumb,
                    videoId = song.videoId,
                    targetSizePx = 1080
                )

                Result.success(
                    ResolvedAudio(
                        song = song.copy(thumbnail = bestThumb ?: song.thumbnail),
                        url = selectedStream.content,
                        mimeType = selectedStream.format?.mimeType,
                        bitrate = selectedStream.averageBitrate,
                        resolvedTitle = runCatching { streamInfo.name }.getOrNull(),
                        resolvedThumbnail = bestThumb
                    )
                )
            } catch (e: Exception) {
                val friendly = mapFriendlyError(e)
                appSettings.recordExtraction(false, friendly)
                Result.failure(Exception(friendly))
            }
        }
    }

    private fun selectAudioStream(
        streams: List<AudioStream>,
        quality: StreamQuality
    ): AudioStream {
        val valid = streams.filter { it.content.isNotBlank() }
        if (valid.isEmpty()) return streams.first()

        return when (quality) {
            StreamQuality.LOW -> valid.minByOrNull { it.averageBitrate } ?: valid.first()
            StreamQuality.HIGH -> valid.maxByOrNull { it.averageBitrate } ?: valid.first()
            StreamQuality.AUTO -> {
                valid.filter { it.averageBitrate in 96..160 }
                    .maxByOrNull { it.averageBitrate }
                    ?: valid.maxByOrNull { it.averageBitrate }
                    ?: valid.first()
            }
        }
    }

    private fun mapFriendlyError(e: Exception): String {
        val msg = e.message?.lowercase().orEmpty()
        return when {
            e is IOException || "unable to resolve host" in msg || "timeout" in msg || "network" in msg ->
                "Network error. Check your internet connection and try again."
            "age" in msg || "sign in" in msg || "confirm your age" in msg ->
                "This track is age-restricted and cannot be played without an account."
            "country" in msg || "region" in msg || "not available in your" in msg ->
                "This track is not available in your region."
            "unavailable" in msg || "removed" in msg || "private" in msg || "deleted" in msg ->
                "This track has been removed or is unavailable."
            else ->
                "Unable to extract audio for this track. Please try again or skip."
        }
    }
}