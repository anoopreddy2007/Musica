package com.musica.app.ui.player

import com.musica.app.player.MusicService


import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.musica.app.data.extractor.AudioStreamResolver
import com.musica.app.data.extractor.ResolvedAudio
import com.musica.app.data.local.AppSettings
import com.musica.app.data.local.DatabaseProvider
import com.musica.app.data.local.SongDownloadManager
import com.musica.app.data.model.Song
import com.musica.app.data.remote.MusicaApiClient
import com.musica.app.data.repository.LibraryRepository
import com.musica.app.data.repository.SearchRepository
import com.musica.app.util.ThumbnailUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PlaybackViewModel(
    application: Application
) : AndroidViewModel(application) {

    // ==========================================
    // EXTRACTOR & REPOSITORIES
    // ==========================================

    private val streamResolver = AudioStreamResolver(application)
    private val downloadManager = SongDownloadManager.getInstance(application)
    private val appSettings = AppSettings(application)
    private val searchRepository = SearchRepository(MusicaApiClient.api)

    private var recoveredCurrentSong = false
    private var isAutoplayingRelated = false
    private var resolveIndexJob: Job? = null
    private var preloadNextJob: Job? = null
    private var saveSessionJob: Job? = null

    private val libraryRepository =
        DatabaseProvider
            .getDatabase(application)
            .let { database ->
                LibraryRepository(
                    database.likedSongDao(),
                    database.historyDao(),
                    database.playlistDao(),
                    database.playlistSongDao(),
                    database.downloadedSongDao()
                )
            }

    // ==========================================
    // OFFLINE-FIRST AUDIO RESOLUTION
    // ==========================================

    private suspend fun resolveOfflineOrStream(song: Song): Result<ResolvedAudio> {
        val localUri = downloadManager.getOfflineAudioUri(song.videoId)
        if (!localUri.isNullOrBlank()) {
            return Result.success(
                ResolvedAudio(
                    song = song,
                    url = localUri,
                    mimeType = "audio/mp4",
                    bitrate = 128000
                )
            )
        }
        return streamResolver.resolve(song)
    }

    // ==========================================
    // MEDIA CONTROLLER
    // ==========================================

    private var mediaController: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null

    // ==========================================
    // STATE FLOWS
    // ==========================================

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _currentQueueIndex = MutableStateFlow(-1)
    val currentQueueIndex: StateFlow<Int> = _currentQueueIndex.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _volume = MutableStateFlow(1f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    init {
        connectToMusicService()
    }

    // ==========================================
    // CONNECT TO MUSIC SERVICE
    // ==========================================

    private fun connectToMusicService() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(
            context,
            ComponentName(context, MusicService::class.java)
        )

        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()

        controllerFuture?.addListener(
            {
                try {
                    val controller = controllerFuture?.get() ?: return@addListener
                    mediaController = controller

                    restoreCurrentSong(controller)
                    updateQueue(controller)

                    _isPlaying.value = controller.isPlaying
                    _shuffleEnabled.value = controller.shuffleModeEnabled
                    _repeatMode.value = controller.repeatMode
                    _volume.value = controller.volume
                    _currentQueueIndex.value = controller.currentMediaItemIndex

                    if (controller.mediaItemCount == 0 && appSettings.resumeOnStart.value) {
                        restoreSavedSession(controller)
                    }

                    controller.addListener(
                        object : Player.Listener {

                            override fun onIsPlayingChanged(isPlaying: Boolean) {
                                _isPlaying.value = isPlaying
                                if (!isPlaying) {
                                    preloadNextJob?.cancel()
                                }
                                scheduleSessionSave(controller)
                            }

                            override fun onMediaItemTransition(
                                mediaItem: MediaItem?,
                                reason: Int
                            ) {
                                recoveredCurrentSong = false
                                restoreCurrentSong(controller)
                                updateQueue(controller)

                                val idx = controller.currentMediaItemIndex
                                _currentQueueIndex.value = idx
                                scheduleSessionSave(controller)

                                if (idx in 0 until controller.mediaItemCount) {
                                    val item = controller.getMediaItemAt(idx)
                                    val uriStr = item.localConfiguration?.uri?.toString().orEmpty()
                                    val song = mediaItemToSong(item)
                                    if (uriStr.isBlank() && song != null) {
                                        resolveAndPlayIndex(idx, song)
                                    } else {
                                        if (song != null) {
                                            viewModelScope.launch {
                                                libraryRepository.addToHistory(song)
                                            }
                                        }
                                        preloadNextTrack(controller, idx)
                                    }
                                }
                            }

                            override fun onPlaybackStateChanged(playbackState: Int) {
                                if (
                                    playbackState == Player.STATE_ENDED &&
                                    controller.repeatMode == Player.REPEAT_MODE_OFF &&
                                    !controller.hasNextMediaItem() &&
                                    appSettings.relatedAutoplay.value &&
                                    !isAutoplayingRelated
                                ) {
                                    triggerRelatedAutoplay()
                                }
                            }

                            override fun onPlayerError(error: PlaybackException) {
                                val idx = controller.currentMediaItemIndex
                                val item = if (idx in 0 until controller.mediaItemCount) {
                                    controller.getMediaItemAt(idx)
                                } else {
                                    null
                                }
                                val uriStr = item?.localConfiguration?.uri?.toString().orEmpty()
                                val song = _currentSong.value

                                if (uriStr.isBlank() && song != null && idx >= 0) {
                                    resolveAndPlayIndex(idx, song)
                                    return
                                }

                                val resumePos = controller.currentPosition.coerceAtLeast(0L)
                                if (song != null && !recoveredCurrentSong) {
                                    recoveredCurrentSong = true
                                    recoverStream(song, resumePos)
                                } else {
                                    _error.value = "Playback interrupted. Tap Retry or Skip to continue."
                                    _isPlaying.value = false
                                }
                            }

                            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                                restoreCurrentSong(controller)
                                updateQueue(controller)
                            }

                            override fun onTimelineChanged(
                                timeline: androidx.media3.common.Timeline,
                                reason: Int
                            ) {
                                updateQueue(controller)
                                _currentQueueIndex.value = controller.currentMediaItemIndex
                            }

                            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                                _shuffleEnabled.value = shuffleModeEnabled
                            }

                            override fun onRepeatModeChanged(repeatMode: Int) {
                                _repeatMode.value = repeatMode
                            }
                        }
                    )
                } catch (exception: Exception) {
                    _error.value = exception.message ?: "Unable to connect to music player"
                }
            },
            androidx.core.content.ContextCompat.getMainExecutor(context)
        )
    }

    // ==========================================
    // RESTORE CURRENT SONG
    // ==========================================

    private fun restoreCurrentSong(controller: MediaController) {
        val mediaItem = controller.currentMediaItem ?: return
        val videoId = mediaItem.mediaId.takeIf { it.isNotBlank() } ?: return
        val metadata = mediaItem.mediaMetadata

        val title = metadata.title?.toString() ?: "Unknown title"
        val artistText = metadata.artist?.toString() ?: ""
        val artists = if (artistText.isBlank()) {
            emptyList()
        } else {
            artistText.split(",").map { it.trim() }.filter { it.isNotBlank() }
        }

        val album = metadata.albumTitle?.toString()?.takeIf { it.isNotBlank() }
        val thumbnail = ThumbnailUtils.toHighRes(
            url = metadata.artworkUri?.toString(),
            videoId = videoId,
            targetSizePx = 1080
        ) ?: metadata.artworkUri?.toString()

        _currentSong.value = Song(
            videoId = videoId,
            title = title,
            artists = artists,
            album = album,
            duration = null,
            thumbnail = thumbnail
        )
    }

    // ==========================================
    // CONVERT MEDIA ITEM -> SONG
    // ==========================================

    private fun mediaItemToSong(mediaItem: MediaItem): Song? {
        val videoId = mediaItem.mediaId.takeIf { it.isNotBlank() } ?: return null
        val metadata = mediaItem.mediaMetadata

        val title = metadata.title?.toString() ?: "Unknown title"
        val artistText = metadata.artist?.toString() ?: ""
        val artists = if (artistText.isBlank()) {
            emptyList()
        } else {
            artistText.split(",").map { it.trim() }.filter { it.isNotBlank() }
        }

        val thumbnail = ThumbnailUtils.toHighRes(
            url = metadata.artworkUri?.toString(),
            videoId = videoId,
            targetSizePx = 1080
        ) ?: metadata.artworkUri?.toString()

        return Song(
            videoId = videoId,
            title = title,
            artists = artists,
            album = metadata.albumTitle?.toString()?.takeIf { it.isNotBlank() },
            duration = null,
            thumbnail = thumbnail
        )
    }

    // ==========================================
    // UPDATE QUEUE
    // ==========================================

    private fun updateQueue(controller: MediaController) {
        val songs = mutableListOf<Song>()
        for (index in 0 until controller.mediaItemCount) {
            val mediaItem = controller.getMediaItemAt(index)
            val song = mediaItemToSong(mediaItem)
            if (song != null) {
                songs.add(song)
            }
        }
        _queue.value = songs
        _currentQueueIndex.value = controller.currentMediaItemIndex
    }

    // ==========================================
    // CREATE MEDIA ITEM (1080p NOTIFICATION ARTWORK)
    // ==========================================

    private fun createMediaItem(song: Song, url: String): MediaItem {
        val highResArtworkUrl = ThumbnailUtils.toHighRes(
            url = song.thumbnail,
            videoId = song.videoId,
            targetSizePx = 1080
        ) ?: song.thumbnail

        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artists.joinToString(", "))
            .setAlbumTitle(song.album)
            .setArtworkUri(highResArtworkUrl?.let { Uri.parse(it) })
            .build()

        return MediaItem.Builder()
            .setMediaId(song.videoId)
            .setUri(url)
            .setMediaMetadata(metadata)
            .build()
    }

    // ==========================================
    // LAZY QUEUE RESOLUTION & POWER-SAFE PRELOAD
    // ==========================================

    private fun resolveAndPlayIndex(index: Int, song: Song) {
        resolveIndexJob?.cancel()
        resolveIndexJob = viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                val controller = mediaController ?: return@launch
                val result = resolveOfflineOrStream(song)
                result.fold(
                    onSuccess = { resolved ->
                        if (index in 0 until controller.mediaItemCount) {
                            val currentItem = controller.getMediaItemAt(index)
                            if (currentItem.mediaId == song.videoId) {
                                val upgradedSong = resolved.song
                                val resolvedItem = createMediaItem(upgradedSong, resolved.url)
                                controller.replaceMediaItem(index, resolvedItem)
                                controller.seekTo(index, 0L)
                                controller.prepare()
                                controller.play()
                                _currentSong.value = upgradedSong
                                _currentQueueIndex.value = index
                                _isPlaying.value = true
                                libraryRepository.addToHistory(upgradedSong)
                                preloadNextTrack(controller, index)
                            }
                        }
                    },
                    onFailure = { err ->
                        _error.value = err.message ?: "Unable to extract audio"
                        _isPlaying.value = false
                    }
                )
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun preloadNextTrack(controller: MediaController, currentIndex: Int) {
        val nextIndex = currentIndex + 1
        if (nextIndex !in 0 until controller.mediaItemCount) return

        val nextItem = controller.getMediaItemAt(nextIndex)
        val existingUri = nextItem.localConfiguration?.uri?.toString().orEmpty()
        if (existingUri.isNotBlank()) return

        val nextSong = mediaItemToSong(nextItem) ?: return

        preloadNextJob?.cancel()
        preloadNextJob = viewModelScope.launch {
            delay(12_000L)
            if (!controller.isPlaying) return@launch

            val result = resolveOfflineOrStream(nextSong)
            result.onSuccess { resolved ->
                if (nextIndex in 0 until controller.mediaItemCount) {
                    val stillSame = controller.getMediaItemAt(nextIndex)
                    if (stillSame.mediaId == nextSong.videoId &&
                        stillSame.localConfiguration?.uri?.toString().isNullOrBlank()
                    ) {
                        controller.replaceMediaItem(
                            nextIndex,
                            createMediaItem(resolved.song, resolved.url)
                        )
                    }
                }
            }
        }
    }

    // ==========================================
    // PLAY SONG
    // ==========================================

    fun playSong(song: Song) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null

            try {
                val controller = mediaController
                    ?: throw Exception("Music player is still starting")

                val result = resolveOfflineOrStream(song)

                result.fold(
                    onSuccess = { resolved ->
                        val upgradedSong = resolved.song
                        val mediaItem = createMediaItem(upgradedSong, resolved.url)

                        controller.setMediaItem(mediaItem)
                        controller.prepare()
                        controller.play()

                        _currentSong.value = upgradedSong
                        _isPlaying.value = true
                        _currentQueueIndex.value = 0

                        libraryRepository.addToHistory(upgradedSong)
                        updateQueue(controller)
                    },
                    onFailure = { exception ->
                        _error.value = exception.message ?: "Unable to extract audio"
                        _isPlaying.value = false
                    }
                )
            } catch (exception: Exception) {
                _error.value = exception.message ?: "Playback failed"
                _isPlaying.value = false
            } finally {
                _isLoading.value = false
            }
        }
    }

    // ==========================================
    // PLAY MULTIPLE SONGS (INSTANT START + FULL QUEUE)
    // ==========================================

    fun playSongs(songs: List<Song>, shuffle: Boolean = false) {
        viewModelScope.launch {
            if (songs.isEmpty()) return@launch

            _isLoading.value = true
            _error.value = null

            try {
                val controller = mediaController
                    ?: throw Exception("Music player is still starting")

                val orderedSongs = if (shuffle) songs.shuffled() else songs

                var startIndex = -1
                var firstResolvedUrl = ""
                var firstResolvedSong: Song? = null

                for (i in orderedSongs.indices) {
                    val res = resolveOfflineOrStream(orderedSongs[i])
                    val audio = res.getOrNull()
                    if (audio != null && audio.url.isNotBlank()) {
                        startIndex = i
                        firstResolvedUrl = audio.url
                        firstResolvedSong = audio.song
                        break
                    }
                }

                if (startIndex == -1 || firstResolvedSong == null) {
                    throw Exception("Unable to load songs")
                }

                val allMediaItems = orderedSongs.mapIndexed { index, song ->
                    createMediaItem(
                        song = if (index == startIndex) firstResolvedSong else song,
                        url = if (index == startIndex) firstResolvedUrl else ""
                    )
                }

                controller.setMediaItems(allMediaItems, startIndex, 0L)
                controller.prepare()
                controller.play()

                _currentSong.value = firstResolvedSong
                _currentQueueIndex.value = startIndex
                _isPlaying.value = true

                libraryRepository.addToHistory(firstResolvedSong)
                updateQueue(controller)

                preloadNextTrack(controller, startIndex)
            } catch (exception: Exception) {
                _error.value = exception.message ?: "Unable to play songs"
                _isPlaying.value = false
            } finally {
                _isLoading.value = false
            }
        }
    }

    // ==========================================
    // ADD TO QUEUE
    // ==========================================

    fun addToQueue(song: Song) {
        viewModelScope.launch {
            _error.value = null

            try {
                val controller = mediaController
                    ?: throw Exception("Music player is still starting")

                val placeholderItem = createMediaItem(song, "")
                controller.addMediaItem(placeholderItem)
                updateQueue(controller)
            } catch (exception: Exception) {
                _error.value = exception.message ?: "Unable to add song to queue"
            }
        }
    }

    // ==========================================
    // PLAY NEXT
    // ==========================================

    fun playNext(song: Song) {
        viewModelScope.launch {
            try {
                val controller = mediaController ?: return@launch
                val nextIndex = if (controller.currentMediaItemIndex >= 0) {
                    controller.currentMediaItemIndex + 1
                } else {
                    0
                }

                controller.addMediaItem(nextIndex, createMediaItem(song, ""))
                updateQueue(controller)
                preloadNextTrack(controller, controller.currentMediaItemIndex.coerceAtLeast(0))
            } catch (exception: Exception) {
                _error.value = exception.message ?: "Unable to add song"
            }
        }
    }

    // ==========================================
    // PLAY QUEUE ITEM
    // ==========================================

    fun playQueueItem(index: Int) {
        val controller = mediaController ?: return
        if (index < 0 || index >= controller.mediaItemCount) return

        val item = controller.getMediaItemAt(index)
        val song = mediaItemToSong(item)
        val uriStr = item.localConfiguration?.uri?.toString().orEmpty()

        _currentQueueIndex.value = index
        if (song != null) {
            _currentSong.value = song
        }

        if (uriStr.isBlank() && song != null) {
            resolveAndPlayIndex(index, song)
        } else {
            controller.seekToDefaultPosition(index)
            controller.play()
            restoreCurrentSong(controller)
        }
    }

    // ==========================================
    // REMOVE FROM QUEUE
    // ==========================================

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index < 0 || index >= controller.mediaItemCount) return

        controller.removeMediaItem(index)
        updateQueue(controller)

        if (controller.mediaItemCount == 0) {
            _currentSong.value = null
            _currentQueueIndex.value = -1
            _isPlaying.value = false
        }
    }

    // ==========================================
    // MOVE / REORDER QUEUE ITEM
    // ==========================================

    fun moveQueueItem(
        fromIndex: Int,
        toIndex: Int
    ) {
        val controller = mediaController ?: return

        if (
            fromIndex < 0 ||
            fromIndex >= controller.mediaItemCount ||
            toIndex < 0 ||
            toIndex >= controller.mediaItemCount ||
            fromIndex == toIndex
        ) {
            return
        }

        val updated = _queue.value.toMutableList()
        if (fromIndex < updated.size && toIndex < updated.size) {
            val item = updated.removeAt(fromIndex)
            updated.add(toIndex, item)
            _queue.value = updated
        }

        controller.moveMediaItem(
            fromIndex,
            toIndex
        )

        _currentQueueIndex.value = controller.currentMediaItemIndex
    }

    // ==========================================
    // SHUFFLE QUEUE (KEEP CURRENT ON TOP)
    // ==========================================

    fun shuffleQueueKeepingCurrent() {
        val controller = mediaController ?: return
        val total = controller.mediaItemCount
        if (total <= 1) return

        val currentIdx = controller.currentMediaItemIndex.coerceIn(0, total - 1)
        val currentItem = controller.getMediaItemAt(currentIdx)

        val remainingItems = mutableListOf<MediaItem>()
        for (i in 0 until total) {
            if (i != currentIdx) {
                remainingItems.add(controller.getMediaItemAt(i))
            }
        }
        remainingItems.shuffle()

        if (currentIdx + 1 < total) {
            controller.removeMediaItems(currentIdx + 1, total)
        }
        if (currentIdx > 0) {
            controller.removeMediaItems(0, currentIdx)
        }

        controller.addMediaItems(remainingItems)

        val reorderedSongs = buildList {
            mediaItemToSong(currentItem)?.let { add(it) }
            remainingItems.forEach { item ->
                mediaItemToSong(item)?.let { add(it) }
            }
        }
        _queue.value = reorderedSongs
        _currentQueueIndex.value = 0

        preloadNextTrack(controller, 0)
        scheduleSessionSave(controller)
    }

    // ==========================================
    // CLEAR QUEUE
    // ==========================================

    fun clearQueue() {
        val controller = mediaController ?: return
        val currentIndex = controller.currentMediaItemIndex

        if (currentIndex < 0 || currentIndex >= controller.mediaItemCount) return

        val currentMediaItem = controller.getMediaItemAt(currentIndex)
        val wasPlaying = controller.isPlaying
        val currentPosition = controller.currentPosition

        controller.clearMediaItems()
        controller.setMediaItem(currentMediaItem)
        controller.seekTo(currentPosition)
        controller.prepare()

        if (wasPlaying) {
            controller.play()
        }

        _currentSong.value = mediaItemToSong(currentMediaItem)
        _queue.value = listOfNotNull(mediaItemToSong(currentMediaItem))
        _currentQueueIndex.value = 0
        _isPlaying.value = wasPlaying
    }

    // ==========================================
    // PREVIOUS / NEXT / SHUFFLE / REPEAT
    // ==========================================

    fun previousSong() {
        val controller = mediaController ?: return

        if (controller.currentPosition > 3_000L) {
            controller.seekTo(0L)
            return
        }

        if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
    }

    fun nextSong() {
        val controller = mediaController ?: return

        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else {
            controller.pause()
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        _shuffleEnabled.value = controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return

        val nextMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }

        controller.repeatMode = nextMode
        _repeatMode.value = nextMode
    }

    // ==========================================
    // PLAY / PAUSE / SEEK / POSITION
    // ==========================================

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.play()
        }
    }

    fun pause() {
        mediaController?.pause()
    }

    fun resume() {
        mediaController?.play()
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        controller.seekTo(positionMs)
        scheduleSessionSave(controller)
    }

    fun currentPosition(): Long {
        return mediaController?.currentPosition ?: 0L
    }

    fun duration(): Long {
        return mediaController?.duration?.coerceAtLeast(0L) ?: 0L
    }

    fun clearError() {
        _error.value = null
    }

    fun setVolume(newVolume: Float) {
        val clamped = newVolume.coerceIn(0f, 1f)
        _volume.value = clamped
        mediaController?.volume = clamped
    }

    fun retryCurrentSong() {
        val song = _currentSong.value ?: return
        recoveredCurrentSong = false
        _error.value = null
        val idx = mediaController?.currentMediaItemIndex ?: -1
        if (idx >= 0 && (mediaController?.mediaItemCount ?: 0) > 1) {
            resolveAndPlayIndex(idx, song)
        } else {
            playSong(song)
        }
    }

    fun skipToNext() {
        _error.value = null
        nextSong()
    }

    fun playByVideoId(videoId: String) {
        if (videoId.isBlank()) return
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            val placeholder = Song(
                videoId = videoId,
                title = "Loading...",
                artists = emptyList()
            )
            val result = resolveOfflineOrStream(placeholder)
            result.fold(
                onSuccess = { resolved ->
                    val actualSong = Song(
                        videoId = videoId,
                        title = resolved.resolvedTitle ?: resolved.song.title.takeIf { it != "Loading..." } ?: "YouTube Track",
                        artists = resolved.song.artists,
                        thumbnail = resolved.resolvedThumbnail
                            ?: resolved.song.thumbnail
                            ?: ThumbnailUtils.toHighRes(null, videoId, targetSizePx = 1080)
                    )
                    val controller = mediaController
                    if (controller != null) {
                        val mediaItem = createMediaItem(actualSong, resolved.url)
                        controller.setMediaItem(mediaItem)
                        controller.prepare()
                        controller.play()
                        _currentSong.value = actualSong
                        _isPlaying.value = true
                        _currentQueueIndex.value = 0
                        libraryRepository.addToHistory(actualSong)
                        updateQueue(controller)
                    }
                },
                onFailure = { e ->
                    _error.value = e.message ?: "Unable to play link"
                }
            )
            _isLoading.value = false
        }
    }

    private fun recoverStream(song: Song, resumePositionMs: Long) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = resolveOfflineOrStream(song)
            result.fold(
                onSuccess = { resolved ->
                    val controller = mediaController ?: return@fold
                    val idx = controller.currentMediaItemIndex.coerceAtLeast(0)
                    val item = createMediaItem(resolved.song, resolved.url)
                    if (idx < controller.mediaItemCount) {
                        controller.replaceMediaItem(idx, item)
                    } else {
                        controller.setMediaItem(item)
                    }
                    controller.seekTo(resumePositionMs)
                    controller.prepare()
                    controller.play()
                    _error.value = null
                    _isPlaying.value = true
                },
                onFailure = { e ->
                    _error.value = e.message ?: "Stream expired. Tap Retry or Skip."
                    _isPlaying.value = false
                }
            )
            _isLoading.value = false
        }
    }

    private fun triggerRelatedAutoplay() {
        val current = _currentSong.value ?: return
        isAutoplayingRelated = true
        viewModelScope.launch {
            try {
                val query = "${current.artists.firstOrNull() ?: current.title} songs"
                val result = searchRepository.searchSongs(query = query, limit = 10)
                val existingIds = _queue.value.map { it.videoId }.toSet()
                val nextSong = result.getOrNull()
                    ?.firstOrNull { it.videoId != current.videoId && it.videoId !in existingIds }
                if (nextSong != null) {
                    val resolved = resolveOfflineOrStream(nextSong)
                    resolved.onSuccess { audio ->
                        val controller = mediaController ?: return@onSuccess
                        val upgradedSong = audio.song
                        val item = createMediaItem(upgradedSong, audio.url)
                        controller.addMediaItem(item)
                        controller.seekToNextMediaItem()
                        controller.prepare()
                        controller.play()
                        libraryRepository.addToHistory(upgradedSong)
                        updateQueue(controller)
                    }
                }
            } finally {
                isAutoplayingRelated = false
            }
        }
    }

    private fun scheduleSessionSave(controller: MediaController) {
        saveSessionJob?.cancel()
        saveSessionJob = viewModelScope.launch {
            delay(800L)
            val songs = _queue.value
            if (songs.isNotEmpty()) {
                appSettings.saveQueueSession(
                    songs = songs,
                    currentIndex = controller.currentMediaItemIndex.coerceAtLeast(0),
                    positionMs = controller.currentPosition.coerceAtLeast(0L)
                )
            }
        }
    }

    private fun restoreSavedSession(controller: MediaController) {
        val session = appSettings.loadQueueSession() ?: return
        if (session.songs.isEmpty()) return
        val targetIndex = session.currentIndex.coerceIn(0, session.songs.lastIndex)
        val targetSong = session.songs[targetIndex]
        _queue.value = session.songs
        _currentSong.value = targetSong
        _currentQueueIndex.value = targetIndex
        viewModelScope.launch {
            val resolved = resolveOfflineOrStream(targetSong)
            resolved.onSuccess { audio ->
                if (controller.mediaItemCount == 0) {
                    val items = session.songs.mapIndexed { idx, s ->
                        createMediaItem(
                            song = if (idx == targetIndex) audio.song else s,
                            url = if (idx == targetIndex) audio.url else ""
                        )
                    }
                    controller.setMediaItems(items, targetIndex, session.positionMs)
                    controller.prepare()
                }
            }
        }
    }

    // ==========================================
    // CLEANUP
    // ==========================================

    override fun onCleared() {
        resolveIndexJob?.cancel()
        preloadNextJob?.cancel()
        saveSessionJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
        super.onCleared()
    }
}
