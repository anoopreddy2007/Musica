package com.musica.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.musica.app.data.local.AppSettings
import com.musica.app.data.local.ThemeMode
import com.musica.app.navigation.MusicaNavigation
import com.musica.app.ui.theme.MusicaTheme

class MainActivity : ComponentActivity() {

    private val incomingVideoId = mutableStateOf<String?>(null)

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        handleIncomingIntent(intent)

        val appSettings = AppSettings(applicationContext)

        setContent {
            val themeMode by appSettings.themeMode.collectAsState()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            MusicaTheme(darkTheme = darkTheme) {
                MusicaNavigation(
                    appSettings = appSettings,
                    incomingVideoId = incomingVideoId.value,
                    onIncomingVideoConsumed = { incomingVideoId.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data: Uri = intent?.data ?: return
        val videoId = when {
            data.host?.contains("youtu.be") == true ->
                data.lastPathSegment?.takeIf { it.isNotBlank() }
            else ->
                data.getQueryParameter("v")?.takeIf { it.isNotBlank() }
        }
        if (videoId != null) {
            incomingVideoId.value = videoId
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
