package com.musica.app.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musica.app.data.local.SongCache
import com.musica.app.data.model.Song
import com.musica.app.data.repository.SearchRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ExploreCategoryItem(
    val id: String,
    val label: String,
    val query: String
)

class ExploreViewModel(
    private val repository: SearchRepository,
    private val songCache: SongCache
) : ViewModel() {

    val categories: List<ExploreCategoryItem> = listOf(
        ExploreCategoryItem("trending", "Trending", "trending music hits"),
        ExploreCategoryItem("english", "English Hits", "top english pop hits"),
        ExploreCategoryItem("bollywood", "Bollywood", "bollywood hit songs"),
        ExploreCategoryItem("chill", "Chill", "chill lofi music"),
        ExploreCategoryItem("workout", "Workout", "workout motivation songs"),
        ExploreCategoryItem("romantic", "Romantic", "romantic love songs"),
        ExploreCategoryItem("lofi", "Lo-fi", "lofi hip hop beats")
    )

    private val _selectedCategory = MutableStateFlow(categories.first())
    val selectedCategory: StateFlow<ExploreCategoryItem> = _selectedCategory.asStateFlow()

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isOfflineCache = MutableStateFlow(false)
    val isOfflineCache: StateFlow<Boolean> = _isOfflineCache.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadCategory(categories.first(), forceRefresh = false)
    }

    fun selectCategory(category: ExploreCategoryItem) {
        if (_selectedCategory.value.id == category.id && _songs.value.isNotEmpty()) {
            return
        }
        _selectedCategory.value = category
        loadCategory(category, forceRefresh = false)
    }

    fun refresh() {
        loadCategory(_selectedCategory.value, forceRefresh = true)
    }

    private fun loadCategory(
        category: ExploreCategoryItem,
        forceRefresh: Boolean
    ) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (forceRefresh) {
                _isRefreshing.value = true
            } else {
                _isLoading.value = true
                // Show cached results immediately while refreshing if available
                val cached = songCache.getCategory(category.id)
                if (!cached.isNullOrEmpty()) {
                    _songs.value = cached
                    _isOfflineCache.value = false
                }
            }
            _error.value = null

            val result = repository.searchSongs(
                query = category.query,
                limit = 30
            )

            result
                .onSuccess { fetched ->
                    _songs.value = fetched
                    _isOfflineCache.value = false
                    _error.value = null
                    songCache.saveCategory(category.id, fetched)
                }
                .onFailure {
                    val cached = songCache.getCategory(category.id)
                    if (!cached.isNullOrEmpty()) {
                        _songs.value = cached
                        _isOfflineCache.value = true
                        _error.value = null
                    } else {
                        _songs.value = emptyList()
                        _isOfflineCache.value = false
                        _error.value = "Unable to load ${category.label}. Check your internet connection."
                    }
                }

            _isLoading.value = false
            _isRefreshing.value = false
        }
    }
}

class ExploreViewModelFactory(
    private val repository: SearchRepository,
    private val songCache: SongCache
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ExploreViewModel::class.java)) {
            return ExploreViewModel(repository, songCache) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
