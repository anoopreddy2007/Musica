package com.musica.app.data.local

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.musica.app.data.model.Song

class SongCache(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences(
            "musica_song_cache",
            Context.MODE_PRIVATE
        )

    private val gson = Gson()
    private val songListType = object : TypeToken<List<Song>>() {}.type
    private val stringListType = object : TypeToken<List<String>>() {}.type

    fun saveSearch(query: String, songs: List<Song>) {
        val key = "search_${query.trim().lowercase()}"
        prefs.edit().putString(key, gson.toJson(songs)).apply()
    }

    fun getSearch(query: String): List<Song>? {
        val key = "search_${query.trim().lowercase()}"
        val json = prefs.getString(key, null) ?: return null
        return runCatching {
            gson.fromJson<List<Song>>(json, songListType)
        }.getOrNull()
    }

    fun saveCategory(category: String, songs: List<Song>) {
        val key = "explore_${category.trim().lowercase()}"
        prefs.edit().putString(key, gson.toJson(songs)).apply()
    }

    fun getCategory(category: String): List<Song>? {
        val key = "explore_${category.trim().lowercase()}"
        val json = prefs.getString(key, null) ?: return null
        return runCatching {
            gson.fromJson<List<Song>>(json, songListType)
        }.getOrNull()
    }

    fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val current = getRecentSearches().toMutableList()
        current.removeAll { it.equals(trimmed, ignoreCase = true) }
        current.add(0, trimmed)
        val bounded = current.take(10)
        prefs.edit()
            .putBoolean("recent_searches_initialized", true)
            .putString("recent_searches", gson.toJson(bounded))
            .apply()
    }

    fun getRecentSearches(): List<String> {
        if (!prefs.getBoolean("recent_searches_initialized", false)) {
            val defaults = listOf("Arijit Singh", "English hits", "Workout songs")
            prefs.edit()
                .putBoolean("recent_searches_initialized", true)
                .putString("recent_searches", gson.toJson(defaults))
                .apply()
            return defaults
        }
        val json = prefs.getString("recent_searches", null) ?: return emptyList()
        return runCatching {
            gson.fromJson<List<String>>(json, stringListType)
        }.getOrNull() ?: emptyList()
    }

    fun removeRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val current = getRecentSearches().toMutableList()
        current.removeAll { it.equals(trimmed, ignoreCase = true) }
        prefs.edit()
            .putBoolean("recent_searches_initialized", true)
            .putString("recent_searches", gson.toJson(current))
            .remove("search_${trimmed.lowercase()}")
            .apply()
    }

    fun clearRecentSearches() {
        prefs.edit()
            .putBoolean("recent_searches_initialized", true)
            .putString("recent_searches", gson.toJson(emptyList<String>()))
            .apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }
}

fun HistoryEntity.toSong(): Song {
    return Song(
        videoId = videoId,
        title = title,
        artists = artists.split(",").map { it.trim() }.filter { it.isNotBlank() },
        album = album,
        duration = duration,
        thumbnail = thumbnail
    )
}