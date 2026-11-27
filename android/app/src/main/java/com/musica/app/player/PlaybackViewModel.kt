package com.musica.app.ui.player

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
import com.musica.app.data.local.AppSettings
import com.musica.app.data.local.DatabaseProvider
import com.musica.app.data.model.Song
import com.musica.app.data.remote.MusicaApiClient
import com.musica.app.data.repository.LibraryRepository
import com.musica.app.data.repository.SearchRepository
import com.musica.app.player.MusicService

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch


class PlaybackViewModel(
    application: Application
) : AndroidViewModel(application) {


    // ==========================================
    // EXTRACTOR
    // ==========================================

    private val streamResolver =
        AudioStreamResolver(application)

    private val appSettings =
        AppSettings(application)

    private val searchRepository =
        SearchRepository(MusicaApiClient.api)

    private var recoveredCurrentSong = false
    private var isAutoplayingRelated = false


    // ==========================================
    // LIBRARY / HISTORY
    // ==========================================

    private val libraryRepository =
        DatabaseProvider
            .getDatabase(application)
            .let { database ->

                LibraryRepository(
                    database.likedSongDao(),
                    database.historyDao(),
                    database.playlistDao(),
                    database.playlistSongDao()
                )
            }


    // ==========================================
    // MEDIA CONTROLLER
    // ==========================================

    private var mediaController: MediaController? = null

    private var controllerFuture:
        ListenableFuture<MediaController>? = null


    // ==========================================
    // CURRENT SONG
    // ==========================================

    private val _currentSong =
        MutableStateFlow<Song?>(null)

    val currentSong:
        StateFlow<Song?> =
        _currentSong.asStateFlow()


    // ==========================================
    // PLAYING
    // ==========================================

    private val _isPlaying =
        MutableStateFlow(false)

    val isPlaying:
        StateFlow<Boolean> =
        _isPlaying.asStateFlow()


    // ==========================================
    // LOADING
    // ==========================================

    private val _isLoading =
        MutableStateFlow(false)

    val isLoading:
        StateFlow<Boolean> =
        _isLoading.asStateFlow()


    // ==========================================
    // ERROR
    // ==========================================

    private val _error =
        MutableStateFlow<String?>(null)

    val error:
        StateFlow<String?> =
        _error.asStateFlow()


    // ==========================================
    // QUEUE
    // ==========================================

    private val _queue =
        MutableStateFlow<List<Song>>(emptyList())

    val queue:
        StateFlow<List<Song>> =
        _queue.asStateFlow()


    // ==========================================
    // CURRENT QUEUE INDEX
    // ==========================================

    private val _currentQueueIndex =
        MutableStateFlow(-1)

    val currentQueueIndex:
        StateFlow<Int> =
        _currentQueueIndex.asStateFlow()


    // ==========================================
    // SHUFFLE
    // ==========================================

    private val _shuffleEnabled =
        MutableStateFlow(false)

    val shuffleEnabled:
        StateFlow<Boolean> =
        _shuffleEnabled.asStateFlow()


    // ==========================================
    // REPEAT
    // ==========================================

    private val _repeatMode =
        MutableStateFlow(Player.REPEAT_MODE_OFF)

    val repeatMode:
        StateFlow<Int> =
        _repeatMode.asStateFlow()

    private val _volume =
        MutableStateFlow(1f)

    val volume:
        StateFlow<Float> =
        _volume.asStateFlow()


    // ==========================================
    // INITIALIZE
    // ==========================================

    init {
        connectToMusicService()
    }


    // ==========================================
    // CONNECT TO MUSIC SERVICE
    // ==========================================

    private fun connectToMusicService() {

        val context =
            getApplication<Application>()

        val sessionToken =
            SessionToken(
                context,
                ComponentName(
                    context,
                    MusicService::class.java
                )
            )

        controllerFuture =
            MediaController.Builder(
                context,
                sessionToken
            )
                .buildAsync()

        controllerFuture?.addListener(

            {

                try {

                    val controller =
                        controllerFuture?.get()
                            ?: return@addListener

                    mediaController =
                        controller


                    // ==================================
                    // RESTORE PLAYBACK STATE
                    // ==================================

                    restoreCurrentSong(
                        controller
                    )

                    updateQueue(
                        controller
                    )

                    _isPlaying.value =
                        controller.isPlaying

                    _shuffleEnabled.value =
                        controller.shuffleModeEnabled

                    _repeatMode.value =
                        controller.repeatMode

                    _volume.value =
                        controller.volume

                    _currentQueueIndex.value =
                        controller.currentMediaItemIndex

                    if (controller.mediaItemCount == 0 && appSettings.resumeOnStart.value) {
                        restoreSavedSession(controller)
                    }


                    // ==================================
                    // PLAYER LISTENER
                    // ==================================

                    controller.addListener(

                        object :
                            Player.Listener {

                            override fun
                                onIsPlayingChanged(
                                    isPlaying: Boolean
                                ) {

                                _isPlaying.value =
                                    isPlaying
                                saveCurrentSession(controller)
                            }


                            override fun
                                onMediaItemTransition(
                                    mediaItem: MediaItem?,
                                    reason: Int
                                ) {
                                recoveredCurrentSong = false

                                restoreCurrentSong(
                                    controller
                                )

                                updateQueue(
                                    controller
                                )

                                _currentQueueIndex.value =
                                    controller.currentMediaItemIndex
                                saveCurrentSession(controller)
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
                                val song = _currentSong.value
                                val resumePos = controller.currentPosition.coerceAtLeast(0L)
                                if (song != null && !recoveredCurrentSong) {
                                    recoveredCurrentSong = true
                                    recoverStream(song, resumePos)
                                } else {
                                    _error.value = "Playback interrupted. Tap Retry or Skip to continue."
                                    _isPlaying.value = false
                                }
                            }


                            override fun
                                onMediaMetadataChanged(
                                    mediaMetadata: MediaMetadata
                                ) {

                                restoreCurrentSong(
                                    controller
                                )

                                updateQueue(
                                    controller
                                )
                            }


                            override fun
                                onTimelineChanged(
                                    timeline:
                                        androidx.media3.common.Timeline,
                                    reason: Int
                                ) {

                                updateQueue(
                                    controller
                                )

                                _currentQueueIndex.value =
                                    controller.currentMediaItemIndex
                            }


                            override fun
                                onShuffleModeEnabledChanged(
                                    shuffleModeEnabled: Boolean
                                ) {

                                _shuffleEnabled.value =
                                    shuffleModeEnabled
                            }


                            override fun
                                onRepeatModeChanged(
                                    repeatMode: Int
                                ) {

                                _repeatMode.value =
                                    repeatMode
                            }
                        }
                    )

                } catch (
                    exception: Exception
                ) {

                    _error.value =
                        exception.message
                            ?: "Unable to connect to music player"
                }

            },

            androidx.core.content.ContextCompat
                .getMainExecutor(
                    context
                )
        )
    }


    // ==========================================
    // RESTORE CURRENT SONG
    // ==========================================

    private fun restoreCurrentSong(
        controller: MediaController
    ) {

        val mediaItem =
            controller.currentMediaItem
                ?: return

        val videoId =
            mediaItem.mediaId
                .takeIf {
                    it.isNotBlank()
                }
                ?: return

        val metadata =
            mediaItem.mediaMetadata

        val title =
            metadata.title
                ?.toString()
                ?: "Unknown title"

        val artistText =
            metadata.artist
                ?.toString()
                ?: ""

        val artists =
            if (artistText.isBlank()) {

                emptyList()

            } else {

                artistText
                    .split(",")
                    .map {
                        it.trim()
                    }
                    .filter {
                        it.isNotBlank()
                    }
            }

        val album =
            metadata.albumTitle
                ?.toString()
                ?.takeIf {
                    it.isNotBlank()
                }

        val thumbnail =
            metadata.artworkUri
                ?.toString()

        _currentSong.value =
            Song(
                videoId = videoId,
                title = title,
                artists = artists,
                album = album,
                duration = null,
                thumbnail = thumbnail
            )
    }


    // ==========================================
    // CONVERT MEDIA ITEM → SONG
    // ==========================================

    private fun mediaItemToSong(
        mediaItem: MediaItem
    ): Song? {

        val videoId =
            mediaItem.mediaId
                .takeIf {
                    it.isNotBlank()
                }
                ?: return null

        val metadata =
            mediaItem.mediaMetadata

        val title =
            metadata.title
                ?.toString()
                ?: "Unknown title"

        val artistText =
            metadata.artist
                ?.toString()
                ?: ""

        val artists =
            if (artistText.isBlank()) {

                emptyList()

            } else {

                artistText
                    .split(",")
                    .map {
                        it.trim()
                    }
                    .filter {
                        it.isNotBlank()
                    }
            }

        return Song(
            videoId = videoId,
            title = title,
            artists = artists,
            album =
                metadata.albumTitle
                    ?.toString()
                    ?.takeIf {
                        it.isNotBlank()
                    },
            duration = null,
            thumbnail =
                metadata.artworkUri
                    ?.toString()
        )
    }


    // ==========================================
    // UPDATE QUEUE
    // ==========================================

    private fun updateQueue(
        controller: MediaController
    ) {

        val songs =
            mutableListOf<Song>()

        for (
            index in 0 until controller.mediaItemCount
        ) {

            val mediaItem =
                controller.getMediaItemAt(index)

            val song =
                mediaItemToSong(
                    mediaItem
                )

            if (song != null) {

                songs.add(song)
            }
        }

        _queue.value =
            songs

        _currentQueueIndex.value =
            controller.currentMediaItemIndex
    }


    // ==========================================
    // CREATE MEDIA ITEM
    // ==========================================

    private fun createMediaItem(
        song: Song,
        url: String
    ): MediaItem {

        val metadata =
            MediaMetadata.Builder()

                .setTitle(
                    song.title
                )

                .setArtist(
                    song.artists
                        .joinToString(", ")
                )

                .setAlbumTitle(
                    song.album
                )

                .setArtworkUri(
                    song.thumbnail
                        ?.let {
                            Uri.parse(it)
                        }
                )

                .build()

        return MediaItem.Builder()

            // IMPORTANT:
            // videoId is stored here so
            // Now Playing can restore
            // the correct Song.

            .setMediaId(
                song.videoId
            )

            .setUri(
                url
            )

            .setMediaMetadata(
                metadata
            )

            .build()
    }


    // ==========================================
    // PLAY SONG
    // ==========================================

    fun playSong(
        song: Song
    ) {

        viewModelScope.launch {

            _isLoading.value =
                true

            _error.value =
                null

            try {

                val controller =
                    mediaController
                        ?: throw Exception(
                            "Music player is still starting"
                        )


                // ----------------------------------
                // RESOLVE AUDIO
                // ----------------------------------

                val result =
                    streamResolver.resolve(
                        song
                    )


                result.fold(

                    onSuccess = { resolved ->

                        val mediaItem =
                            createMediaItem(
                                song,
                                resolved.url
                            )


                        // ----------------------------------
                        // NEW PLAYBACK CONTEXT
                        // ----------------------------------

                        controller.setMediaItem(
                            mediaItem
                        )

                        controller.prepare()

                        controller.play()


                        // ----------------------------------
                        // UPDATE UI
                        // ----------------------------------

                        _currentSong.value =
                            song

                        _isPlaying.value =
                            true

                        _currentQueueIndex.value =
                            0


                        // ----------------------------------
                        // ADD TO LISTENING HISTORY
                        // ----------------------------------

                        libraryRepository
                            .addToHistory(
                                song
                            )


                        updateQueue(
                            controller
                        )
                    },


                    onFailure = { exception ->

                        _error.value =
                            exception.message
                                ?: "Unable to extract audio"

                        _isPlaying.value =
                            false
                    }
                )

            } catch (
                exception: Exception
            ) {

                _error.value =
                    exception.message
                        ?: "Playback failed"

                _isPlaying.value =
                    false

            } finally {

                _isLoading.value =
                    false
            }
        }
    }


    // ==========================================
    // PLAY MULTIPLE SONGS
    // ==========================================

    fun playSongs(
        songs: List<Song>,
        shuffle: Boolean = false
    ) {

        viewModelScope.launch {

            if (songs.isEmpty()) {
                return@launch
            }

            _isLoading.value =
                true

            _error.value =
                null

            try {

                val controller =
                    mediaController
                        ?: throw Exception(
                            "Music player is still starting"
                        )


                // ----------------------------------
                // DETERMINE ORDER
                // ----------------------------------

                val orderedSongs =
                    if (shuffle) {
                        songs.shuffled()
                    } else {
                        songs
                    }


                // ----------------------------------
                // RESOLVE ALL SONGS SEQUENTIALLY
                // ----------------------------------

                val mediaItems =
                    mutableListOf<MediaItem>()

                val successfullyResolvedSongs =
                    mutableListOf<Song>()


                for (song in orderedSongs) {

                    try {

                        val result =
                            streamResolver.resolve(
                                song
                            )

                        result.fold(

                            onSuccess = { resolved ->

                                mediaItems.add(
                                    createMediaItem(
                                        song,
                                        resolved.url
                                    )
                                )

                                successfullyResolvedSongs.add(
                                    song
                                )
                            },

                            onFailure = {
                                // Skip songs that cannot be resolved.
                            }
                        )

                    } catch (_: Exception) {
                        // Skip failed songs and continue.
                    }
                }


                // ----------------------------------
                // NOTHING COULD BE RESOLVED
                // ----------------------------------

                if (mediaItems.isEmpty()) {

                    throw Exception(
                        "Unable to load songs"
                    )
                }


                // ----------------------------------
                // REPLACE PLAYER QUEUE
                // ----------------------------------

                controller.setMediaItems(
                    mediaItems,
                    0,
                    0L
                )

                controller.prepare()

                controller.play()


                // ----------------------------------
                // UPDATE CURRENT SONG
                // ----------------------------------

                _currentSong.value =
                    successfullyResolvedSongs.first()

                _currentQueueIndex.value =
                    0

                _isPlaying.value =
                    true


                // ----------------------------------
                // ADD FIRST SONG TO HISTORY
                // ----------------------------------

                libraryRepository
                    .addToHistory(
                        successfullyResolvedSongs.first()
                    )


                // ----------------------------------
                // UPDATE QUEUE STATE
                // ----------------------------------

                updateQueue(
                    controller
                )

            } catch (
                exception: Exception
            ) {

                _error.value =
                    exception.message
                        ?: "Unable to play songs"

                _isPlaying.value =
                    false

            } finally {

                _isLoading.value =
                    false
            }
        }
    }


    // ==========================================
    // ADD TO QUEUE
    // ==========================================

    fun addToQueue(
        song: Song
    ) {

        viewModelScope.launch {

            _error.value =
                null

            try {

                val controller =
                    mediaController
                        ?: throw Exception(
                            "Music player is still starting"
                        )

                _isLoading.value =
                    true

                val result =
                    streamResolver.resolve(
                        song
                    )

                result.fold(

                    onSuccess = { resolved ->

                        val mediaItem =
                            createMediaItem(
                                song,
                                resolved.url
                            )

                        controller.addMediaItem(
                            mediaItem
                        )

                        updateQueue(
                            controller
                        )
                    },

                    onFailure = { exception ->

                        _error.value =
                            exception.message
                                ?: "Unable to add song to queue"
                    }
                )

            } catch (
                exception: Exception
            ) {

                _error.value =
                    exception.message
                        ?: "Unable to add song to queue"

            } finally {

                _isLoading.value =
                    false
            }
        }
    }


    // ==========================================
    // PLAY NEXT
    // ==========================================

    fun playNext(
        song: Song
    ) {

        viewModelScope.launch {

            try {

                val controller =
                    mediaController
                        ?: return@launch

                val result =
                    streamResolver.resolve(
                        song
                    )

                result.fold(

                    onSuccess = { resolved ->

                        val mediaItem =
                            createMediaItem(
                                song,
                                resolved.url
                            )

                        val nextIndex =
                            if (
                                controller.currentMediaItemIndex >= 0
                            ) {

                                controller.currentMediaItemIndex + 1

                            } else {

                                0
                            }

                        controller.addMediaItem(
                            nextIndex,
                            mediaItem
                        )

                        updateQueue(
                            controller
                        )
                    },

                    onFailure = { exception ->

                        _error.value =
                            exception.message
                                ?: "Unable to add song"
                    }
                )

            } catch (
                exception: Exception
            ) {

                _error.value =
                    exception.message
                        ?: "Unable to add song"
            }
        }
    }


    // ==========================================
    // PLAY QUEUE ITEM
    // ==========================================

    fun playQueueItem(
        index: Int
    ) {

        val controller =
            mediaController
                ?: return

        if (
            index < 0 ||
            index >= controller.mediaItemCount
        ) {

            return
        }

        controller.seekToDefaultPosition(
            index
        )

        controller.play()

        _currentQueueIndex.value =
            index

        restoreCurrentSong(
            controller
        )
    }


    // ==========================================
    // REMOVE FROM QUEUE
    // ==========================================

    fun removeFromQueue(
        index: Int
    ) {

        val controller =
            mediaController
                ?: return

        if (
            index < 0 ||
            index >= controller.mediaItemCount
        ) {

            return
        }

        controller.removeMediaItem(
            index
        )

        updateQueue(
            controller
        )

        if (
            controller.mediaItemCount == 0
        ) {

            _currentSong.value =
                null

            _currentQueueIndex.value =
                -1

            _isPlaying.value =
                false
        }
    }


    // ==========================================
    // MOVE / REORDER QUEUE ITEM
    // ==========================================

    fun moveQueueItem(
        fromIndex: Int,
        toIndex: Int
    ) {

        val controller =
            mediaController
                ?: return

        if (
            fromIndex < 0 ||
            fromIndex >= controller.mediaItemCount ||
            toIndex < 0 ||
            toIndex >= controller.mediaItemCount ||
            fromIndex == toIndex
        ) {

            return
        }

        controller.moveMediaItem(
            fromIndex,
            toIndex
        )

        updateQueue(
            controller
        )

        _currentQueueIndex.value =
            controller.currentMediaItemIndex
    }


    // ==========================================
    // CLEAR QUEUE
    // ==========================================

    fun clearQueue() {

        val controller =
            mediaController
                ?: return

        // ------------------------------------------
        // IMPORTANT:
        // Keep the currently playing song.
        // Clear only the upcoming queue items.
        // ------------------------------------------

        val currentIndex =
            controller.currentMediaItemIndex

        if (
            currentIndex < 0 ||
            currentIndex >= controller.mediaItemCount
        ) {

            return
        }

        // Save the currently playing MediaItem
        val currentMediaItem =
            controller.getMediaItemAt(
                currentIndex
            )

        // Save playback state
        val wasPlaying =
            controller.isPlaying

        val currentPosition =
            controller.currentPosition

        // ------------------------------------------
        // Remove everything except current song
        // ------------------------------------------

        controller.clearMediaItems()

        // Put current song back
        controller.setMediaItem(
            currentMediaItem
        )

        // Restore playback position
        controller.seekTo(
            currentPosition
        )

        // Prepare again
        controller.prepare()

        // Continue playing if it was playing
        if (wasPlaying) {
            controller.play()
        }

        // ------------------------------------------
        // Update UI state
        // ------------------------------------------

        _currentSong.value =
            mediaItemToSong(
                currentMediaItem
            )

        _queue.value =
            listOfNotNull(
                mediaItemToSong(
                    currentMediaItem
                )
            )

        _currentQueueIndex.value =
            0

        _isPlaying.value =
            wasPlaying
    }


    // ==========================================
    // PREVIOUS
    // ==========================================

    fun previousSong() {

        val controller =
            mediaController
                ?: return

        // If more than 3 seconds into
        // the current song, restart it.

        if (
            controller.currentPosition >
            3_000L
        ) {

            controller.seekTo(
                0L
            )

            return
        }

        // Otherwise go to previous item.

        if (
            controller.hasPreviousMediaItem()
        ) {

            controller.seekToPreviousMediaItem()

        } else {

            controller.seekTo(
                0L
            )
        }
    }


    // ==========================================
    // NEXT
    // ==========================================

    fun nextSong() {

        val controller =
            mediaController
                ?: return

        if (
            controller.hasNextMediaItem()
        ) {

            controller.seekToNextMediaItem()

        } else {

            // If there is no next song,
            // simply stop at the end.

            controller.pause()
        }
    }


    // ==========================================
    // SHUFFLE
    // ==========================================

    fun toggleShuffle() {

        val controller =
            mediaController
                ?: return

        controller.shuffleModeEnabled =
            !controller.shuffleModeEnabled

        _shuffleEnabled.value =
            controller.shuffleModeEnabled
    }


    // ==========================================
    // REPEAT
    // ==========================================

    fun cycleRepeatMode() {

        val controller =
            mediaController
                ?: return

        val nextMode =
            when (
                controller.repeatMode
            ) {

                Player.REPEAT_MODE_OFF ->
                    Player.REPEAT_MODE_ALL

                Player.REPEAT_MODE_ALL ->
                    Player.REPEAT_MODE_ONE

                else ->
                    Player.REPEAT_MODE_OFF
            }

        controller.repeatMode =
            nextMode

        _repeatMode.value =
            nextMode
    }


    // ==========================================
    // PLAY / PAUSE
    // ==========================================

    fun togglePlayPause() {

        val controller =
            mediaController
                ?: return

        if (
            controller.isPlaying
        ) {

            controller.pause()

        } else {

            controller.play()
        }
    }


    // ==========================================
    // PAUSE
    // ==========================================

    fun pause() {

        mediaController?.pause()
    }


    // ==========================================
    // RESUME
    // ==========================================

    fun resume() {

        mediaController?.play()
    }


    // ==========================================
    // SEEK
    // ==========================================

    fun seekTo(
        positionMs: Long
    ) {

        mediaController
            ?.seekTo(
                positionMs
            )
    }


    // ==========================================
    // POSITION
    // ==========================================

    fun currentPosition(): Long {

        return mediaController
            ?.currentPosition
            ?: 0L
    }


    // ==========================================
    // DURATION
    // ==========================================

    fun duration(): Long {

        return mediaController
            ?.duration
            ?.coerceAtLeast(0L)
            ?: 0L
    }


    // ==========================================
    // CLEAR ERROR
    // ==========================================

    fun clearError() {

        _error.value =
            null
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
        playSong(song)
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
            val result = streamResolver.resolve(placeholder)
            result.fold(
                onSuccess = { resolved ->
                    val actualSong = Song(
                        videoId = videoId,
                        title = resolved.resolvedTitle ?: "YouTube Track",
                        artists = emptyList(),
                        thumbnail = resolved.resolvedThumbnail
                            ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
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
            val result = streamResolver.resolve(song)
            result.fold(
                onSuccess = { resolved ->
                    val controller = mediaController ?: return@fold
                    val idx = controller.currentMediaItemIndex.coerceAtLeast(0)
                    val item = createMediaItem(song, resolved.url)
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
                    val resolved = streamResolver.resolve(nextSong)
                    resolved.onSuccess { audio ->
                        val controller = mediaController ?: return@onSuccess
                        val item = createMediaItem(nextSong, audio.url)
                        controller.addMediaItem(item)
                        controller.seekToNextMediaItem()
                        controller.prepare()
                        controller.play()
                        libraryRepository.addToHistory(nextSong)
                        updateQueue(controller)
                    }
                }
            } finally {
                isAutoplayingRelated = false
            }
        }
    }

    private fun saveCurrentSession(controller: MediaController) {
        val songs = _queue.value
        if (songs.isNotEmpty()) {
            appSettings.saveQueueSession(
                songs = songs,
                currentIndex = controller.currentMediaItemIndex.coerceAtLeast(0),
                positionMs = controller.currentPosition.coerceAtLeast(0L)
            )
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
            val resolved = streamResolver.resolve(targetSong)
            resolved.onSuccess { audio ->
                if (controller.mediaItemCount == 0) {
                    val items = session.songs.mapIndexed { idx, s ->
                        createMediaItem(s, if (idx == targetIndex) audio.url else "")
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

        mediaController?.release()

        controllerFuture = null

        mediaController = null

        super.onCleared()
    }
}