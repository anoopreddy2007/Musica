package com.musica.app.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.musica.app.MainActivity
import com.musica.app.util.ThumbnailUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MusicService : MediaSessionService() {

    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaSession
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        // ==========================================
        // POWER-OPTIMIZED BUFFERING (RADIO BURSTING)
        // Buffers up to 90s in a single radio burst so
        // the modem can sleep longer between fetches.
        // ==========================================

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 25_000,
                /* maxBufferMs = */ 90_000,
                /* bufferForPlaybackMs = */ 2_000,
                /* bufferForPlaybackAfterRebufferMs = */ 4_000
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        // ==========================================
        // EXOPLAYER
        // ==========================================

        player = ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        // ==========================================
        // OPEN APP FROM NOTIFICATION
        // ==========================================

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // ==========================================
        // MEDIA SESSION WITH 404-SAFE COIL BITMAP LOADER
        // ==========================================

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setBitmapLoader(CoilNotificationBitmapLoader(applicationContext, serviceScope))
            .build()
    }

    // ==============================================
    // STOP SERVICE WHEN SWIPED AWAY WHILE PAUSED
    // ==============================================

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    // ==============================================
    // MEDIA CONTROLLER CONNECTION
    // ==============================================

    override fun onGetSession(
        controllerInfo: MediaSession.ControllerInfo
    ): MediaSession {
        return mediaSession
    }

    // ==============================================
    // CLEANUP
    // ==============================================

    override fun onDestroy() {
        serviceScope.cancel()
        mediaSession.release()
        player.release()
        super.onDestroy()
    }
}

@OptIn(UnstableApi::class)
private class CoilNotificationBitmapLoader(
    private val context: Context,
    private val scope: CoroutineScope
) : BitmapLoader {

    private val videoIdRegex = Regex("""(?:vi|vi_webp)/([A-Za-z0-9_-]{11})/""")

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/")
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        scope.launch {
            val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size)
            if (bitmap != null) {
                future.set(bitmap)
            } else {
                future.setException(IllegalArgumentException("Could not decode image data"))
            }
        }
        return future
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        scope.launch {
            try {
                val primaryUrl = uri.toString()
                val bitmap = fetchViaCoil(primaryUrl) ?: run {
                    // If maxresdefault.jpg 404s, extract videoId and fall back to hqdefault.jpg
                    val videoId = videoIdRegex.find(primaryUrl)?.groupValues?.getOrNull(1)
                    if (!videoId.isNullOrBlank()) {
                        fetchViaCoil(ThumbnailUtils.fallbackUrl(videoId))
                    } else {
                        null
                    }
                }

                if (bitmap != null) {
                    future.set(bitmap)
                } else {
                    future.setException(IllegalStateException("Failed to load notification bitmap: $uri"))
                }
            } catch (t: Throwable) {
                future.setException(t)
            }
        }
        return future
    }

    private suspend fun fetchViaCoil(url: String): Bitmap? {
        val request = ImageRequest.Builder(context)
            .data(url)
            .allowHardware(false) // Notification RemoteViews requires software bitmaps
            .build()
        val result = context.imageLoader.execute(request)
        return (result as? SuccessResult)?.drawable?.let { drawable ->
            (drawable as? BitmapDrawable)?.bitmap
        }
    }
}