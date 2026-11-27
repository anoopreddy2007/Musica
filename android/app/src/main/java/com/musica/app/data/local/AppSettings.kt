package com.musica.app.data.local

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.musica.app.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light")
}

enum class StreamQuality(val label: String) {
    AUTO("Auto"),
    LOW("Low"),
    HIGH("High")
}

data class SavedQueueSession(
    val songs: List<Song>,
    val currentIndex: Int,
    val positionMs: Long
)

class AppSettings(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences("musica_settings", Context.MODE_PRIVATE)
    private val gson = Gson()

    private val _themeMode = MutableStateFlow(
        ThemeMode.entries.getOrNull(prefs.getInt("theme_mode", 0)) ?: ThemeMode.SYSTEM
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _streamQuality = MutableStateFlow(
        StreamQuality.entries.getOrNull(prefs.getInt("stream_quality", 0)) ?: StreamQuality.AUTO
    )
    val streamQuality: StateFlow<StreamQuality> = _streamQuality.asStateFlow()

    private val _relatedAutoplay = MutableStateFlow(prefs.getBoolean("related_autoplay", true))
    val relatedAutoplay: StateFlow<Boolean> = _relatedAutoplay.asStateFlow()

    private val _resumeOnStart = MutableStateFlow(prefs.getBoolean("resume_on_start", true))
    val resumeOnStart: StateFlow<Boolean> = _resumeOnStart.asStateFlow()

    private val _lastExtractionTime = MutableStateFlow(prefs.getLong("last_extraction_time", 0L))
    val lastExtractionTime: StateFlow<Long> = _lastExtractionTime.asStateFlow()

    private val _lastExtractionStatus = MutableStateFlow(
        prefs.getString("last_extraction_status", "Ready") ?: "Ready"
    )
    val lastExtractionStatus: StateFlow<String> = _lastExtractionStatus.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putInt("theme_mode", mode.ordinal).apply()
        _themeMode.value = mode
    }

    fun setStreamQuality(quality: StreamQuality) {
        prefs.edit().putInt("stream_quality", quality.ordinal).apply()
        _streamQuality.value = quality
    }

    fun setRelatedAutoplay(enabled: Boolean) {
        prefs.edit().putBoolean("related_autoplay", enabled).apply()
        _relatedAutoplay.value = enabled
    }

    fun setResumeOnStart(enabled: Boolean) {
        prefs.edit().putBoolean("resume_on_start", enabled).apply()
        _resumeOnStart.value = enabled
    }

    fun recordExtraction(success: Boolean, statusMessage: String) {
        val now = if (success) System.currentTimeMillis() else _lastExtractionTime.value
        prefs.edit()
            .putLong("last_extraction_time", now)
            .putString("last_extraction_status", statusMessage)
            .apply()
        _lastExtractionTime.value = now
        _lastExtractionStatus.value = statusMessage
    }

    fun saveQueueSession(songs: List<Song>, currentIndex: Int, positionMs: Long) {
        val session = SavedQueueSession(
            songs = songs.take(200),
            currentIndex = currentIndex,
            positionMs = positionMs
        )
        prefs.edit().putString("saved_queue_session", gson.toJson(session)).apply()
    }

    fun loadQueueSession(): SavedQueueSession? {
        val json = prefs.getString("saved_queue_session", null) ?: return null
        return runCatching {
            val type = object : TypeToken<SavedQueueSession>() {}.type
            gson.fromJson<SavedQueueSession>(json, type)
        }.getOrNull()
    }

    fun clearQueueSession() {
        prefs.edit().remove("saved_queue_session").apply()
    }
}
