package com.musica.app.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.musica.app.MainActivity

class MusicService : MediaSessionService() {

    private lateinit var player: ExoPlayer

    private lateinit var mediaSession: MediaSession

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
        // MEDIA SESSION
        // ==========================================

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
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
        mediaSession.release()
        player.release()
        super.onDestroy()
    }
}