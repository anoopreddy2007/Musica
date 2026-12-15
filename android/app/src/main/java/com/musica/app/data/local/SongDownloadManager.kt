package com.musica.app.data.local

import android.content.Context
import android.net.Uri
import com.musica.app.data.extractor.AudioStreamResolver
import com.musica.app.data.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class DownloadTaskState {
    data object Idle : DownloadTaskState()
    data class Downloading(val progress: Float) : DownloadTaskState()
    data object Completed : DownloadTaskState()
    data class Failed(val message: String) : DownloadTaskState()
}

class SongDownloadManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val concurrencySemaphore = Semaphore(2)
    private val streamResolver = AudioStreamResolver(appContext)
    private val downloadedDao = DatabaseProvider.getDatabase(appContext).downloadedSongDao()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val downloadsDir: File by lazy {
        File(appContext.filesDir, "offline_audio").apply {
            if (!exists()) mkdirs()
        }
    }

    private val _activeStates = MutableStateFlow(emptyMap<String, DownloadTaskState>())
    val activeStates = _activeStates.asStateFlow()

    fun downloadSong(song: Song, onResult: ((Result<Unit>) -> Unit)? = null) {
        val current = _activeStates.value[song.videoId]
        if (current is DownloadTaskState.Downloading) return

        updateState(song.videoId, DownloadTaskState.Downloading(0f))

        scope.launch {
            concurrencySemaphore.withPermit {
                try {
                    val existing = downloadedDao.getByVideoId(song.videoId)
                    if (existing != null && File(existing.filePath).exists() && File(existing.filePath).length() > 0L) {
                        updateState(song.videoId, DownloadTaskState.Completed)
                        onResult?.invoke(Result.success(Unit))
                        return@withPermit
                    }

                    val resolved = streamResolver.resolve(song).getOrThrow()
                    val upgradedSong = resolved.song
                    val ext = if (resolved.mimeType?.contains("webm", ignoreCase = true) == true) "webm" else "m4a"
                    val targetFile = File(downloadsDir, "${song.videoId}.$ext")
                    val tempFile = File(downloadsDir, "${song.videoId}.$ext.tmp")
                    if (tempFile.exists()) tempFile.delete()

                    downloadChunked(
                        url = resolved.url,
                        outputFile = tempFile,
                        onProgress = { progress ->
                            updateState(song.videoId, DownloadTaskState.Downloading(progress))
                        }
                    )

                    if (targetFile.exists()) targetFile.delete()
                    if (!tempFile.renameTo(targetFile)) {
                        tempFile.copyTo(targetFile, overwrite = true)
                        tempFile.delete()
                    }

                    downloadedDao.insert(
                        DownloadedSongEntity(
                            videoId = upgradedSong.videoId,
                            title = upgradedSong.title,
                            artists = upgradedSong.artists.joinToString(", "),
                            album = upgradedSong.album,
                            duration = upgradedSong.duration,
                            thumbnail = upgradedSong.thumbnail,
                            filePath = targetFile.absolutePath,
                            fileSizeBytes = targetFile.length()
                        )
                    )

                    updateState(song.videoId, DownloadTaskState.Completed)
                    onResult?.invoke(Result.success(Unit))
                } catch (e: Exception) {
                    File(downloadsDir, "${song.videoId}.m4a.tmp").delete()
                    File(downloadsDir, "${song.videoId}.webm.tmp").delete()
                    updateState(song.videoId, DownloadTaskState.Failed(e.message ?: "Download failed"))
                    onResult?.invoke(Result.failure(e))
                }
            }
        }
    }

    private fun downloadChunked(
        url: String,
        outputFile: File,
        onProgress: (Float) -> Unit
    ) {
        val chunkSize = 512L * 1024L
        var offset = 0L
        var totalSize = -1L

        FileOutputStream(outputFile).use { output ->
            while (totalSize < 0L || offset < totalSize) {
                val rangeEnd = if (totalSize > 0L) {
                    minOf(offset + chunkSize - 1L, totalSize - 1L)
                } else {
                    offset + chunkSize - 1L
                }

                var attempt = 0
                var chunkWritten = false
                var lastError: Exception? = null

                while (attempt < 3 && !chunkWritten) {
                    attempt++
                    try {
                        val request = Request.Builder()
                            .url(url)
                            .header("Range", "bytes=$offset-$rangeEnd")
                            .header(
                                "User-Agent",
                                "com.google.android.youtube/19.29.37 (Linux; U; Android 14) gzip"
                            )
                            .header("Accept", "*/*")
                            .build()

                        httpClient.newCall(request).execute().use { response ->
                            if (response.code != 200 && response.code != 206) {
                                throw IOException("HTTP ${response.code}")
                            }

                            if (totalSize < 0L) {
                                val contentRange = response.header("Content-Range")
                                totalSize = contentRange
                                    ?.substringAfter('/')
                                    ?.toLongOrNull()
                                    ?: response.body?.contentLength()
                                    ?: -1L
                            }

                            val body = response.body ?: throw IOException("Empty response body")
                            val buffer = ByteArray(16 * 1024)
                            var bytesReadInChunk = 0L

                            body.byteStream().use { input ->
                                var read: Int
                                while (input.read(buffer).also { read = it } != -1) {
                                    output.write(buffer, 0, read)
                                    bytesReadInChunk += read
                                }
                            }

                            if (bytesReadInChunk == 0L) {
                                throw IOException("Zero bytes received")
                            }

                            offset += bytesReadInChunk
                            chunkWritten = true

                            if (response.code == 200) {
                                totalSize = offset
                            }

                            val progress = if (totalSize > 0L) {
                                (offset.toFloat() / totalSize.toFloat()).coerceIn(0f, 1f)
                            } else {
                                -1f
                            }
                            onProgress(progress)
                        }
                    } catch (e: Exception) {
                        lastError = e
                        if (attempt >= 3) throw e
                    }
                }

                if (!chunkWritten) {
                    throw lastError ?: IOException("Chunk download aborted")
                }
            }
            output.flush()
        }

        if (offset <= 0L) {
            throw IOException("Downloaded 0 bytes")
        }
    }

    suspend fun removeDownload(videoId: String) {
        val entity = downloadedDao.getByVideoId(videoId)
        if (entity != null) {
            runCatching { File(entity.filePath).delete() }
        }
        runCatching { File(downloadsDir, "$videoId.m4a").delete() }
        runCatching { File(downloadsDir, "$videoId.webm").delete() }
        downloadedDao.deleteByVideoId(videoId)
        updateState(videoId, DownloadTaskState.Idle)
    }

    suspend fun clearAllDownloads() {
        downloadedDao.deleteAll()
        downloadsDir.listFiles()?.forEach { runCatching { it.delete() } }
        _activeStates.value = emptyMap()
    }

    suspend fun getOfflineAudioUri(videoId: String): String? {
        val entity = downloadedDao.getByVideoId(videoId) ?: return null
        val file = File(entity.filePath)
        return if (file.exists() && file.length() > 0L) {
            Uri.fromFile(file).toString()
        } else {
            downloadedDao.deleteByVideoId(videoId)
            null
        }
    }

    private fun updateState(videoId: String, state: DownloadTaskState) {
        _activeStates.update { current ->
            if (state is DownloadTaskState.Idle) current - videoId else current + (videoId to state)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: SongDownloadManager? = null

        fun getInstance(context: Context): SongDownloadManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SongDownloadManager(context).also { INSTANCE = it }
            }
        }
    }
}
