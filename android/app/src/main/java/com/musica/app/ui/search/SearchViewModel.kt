package com.musica.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musica.app.data.extractor.ArtistAlbumExtractor
import com.musica.app.data.local.SongCache
import com.musica.app.data.model.AlbumResult
import com.musica.app.data.model.ArtistResult
import com.musica.app.data.model.Song
import com.musica.app.data.repository.SearchRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SearchFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    ARTISTS("Artists"),
    ALBUMS("Albums")
}

class SearchViewModel(
    private val repository: SearchRepository,
    private val songCache: SongCache
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _selectedFilter = MutableStateFlow(SearchFilter.ALL)
    val selectedFilter: StateFlow<SearchFilter> = _selectedFilter.asStateFlow()

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _artists = MutableStateFlow<List<ArtistResult>>(emptyList())
    val artists: StateFlow<List<ArtistResult>> = _artists.asStateFlow()

    private val _albums = MutableStateFlow<List<AlbumResult>>(emptyList())
    val albums: StateFlow<List<AlbumResult>> = _albums.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _hasMore = MutableStateFlow(false)
    val hasMore: StateFlow<Boolean> = _hasMore.asStateFlow()

    private val _isOfflineCache = MutableStateFlow(false)
    val isOfflineCache: StateFlow<Boolean> = _isOfflineCache.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _recentSearches = MutableStateFlow(songCache.getRecentSearches())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private var searchJob: Job? = null
    private var currentLimit = 20

    fun selectFilter(filter: SearchFilter) {
        _selectedFilter.value = filter
    }

    fun updateQuery(newQuery: String) {
        _query.value = newQuery
        searchJob?.cancel()

        if (newQuery.isBlank()) {
            _songs.value = emptyList()
            _artists.value = emptyList()
            _albums.value = emptyList()
            _error.value = null
            _isLoading.value = false
            _isLoadingMore.value = false
            _hasMore.value = false
            _isOfflineCache.value = false
            return
        }

        searchJob = viewModelScope.launch {
            delay(300)
            search(newQuery.trim())
        }
    }

    fun selectRecentSearch(recentQuery: String) {
        _query.value = recentQuery
        search(recentQuery.trim())
    }

    fun removeRecentSearch(recentQuery: String) {
        songCache.removeRecentSearch(recentQuery)
        _recentSearches.value = songCache.getRecentSearches()
    }

    fun clearRecentSearches() {
        songCache.clearRecentSearches()
        _recentSearches.value = emptyList()
    }

    fun search(query: String = _query.value.trim()) {
        if (query.isBlank()) return

        searchJob?.cancel()
        currentLimit = 20

        searchJob = viewModelScope.launch {
            _isLoading.value = true
            _isLoadingMore.value = false
            _error.value = null
            _isOfflineCache.value = false

            val songsDeferred = async {
                repository.searchSongs(
                    query = query,
                    limit = currentLimit
                )
            }
            val artistsDeferred = async {
                ArtistAlbumExtractor.searchArtists(query)
            }
            val albumsDeferred = async {
                ArtistAlbumExtractor.searchAlbums(query)
            }

            val songResult = songsDeferred.await()
            val fetchedArtists = artistsDeferred.await()
            val fetchedAlbums = albumsDeferred.await()

            _artists.value = fetchedArtists
            _albums.value = fetchedAlbums

            songResult
                .onSuccess { songs ->
                    val unique = songs.distinctBy { it.videoId }
                    _songs.value = unique
                    _hasMore.value = unique.size >= 20
                    _isOfflineCache.value = false
                    songCache.saveSearch(query, unique)
                    songCache.addRecentSearch(query)
                    _recentSearches.value = songCache.getRecentSearches()
                }
                .onFailure { exception ->
                    val cached = songCache.getSearch(query)
                    if (!cached.isNullOrEmpty()) {
                        _songs.value = cached
                        _hasMore.value = false
                        _isOfflineCache.value = true
                        _error.value = null
                    } else if (fetchedArtists.isNotEmpty() || fetchedAlbums.isNotEmpty()) {
                        _songs.value = emptyList()
                        _hasMore.value = false
                        _error.value = null
                    } else {
                        _songs.value = emptyList()
                        _hasMore.value = false
                        _isOfflineCache.value = false
                        _error.value = exception.message ?: "Unable to search. Check your internet connection."
                    }
                }

            _isLoading.value = false
        }
    }

    fun loadMore() {
        val activeQuery = _query.value.trim()
        if (
            activeQuery.isBlank() ||
            _isLoading.value ||
            _isLoadingMore.value ||
            !_hasMore.value ||
            _isOfflineCache.value ||
            currentLimit >= 50 ||
            (_selectedFilter.value != SearchFilter.ALL && _selectedFilter.value != SearchFilter.SONGS)
        ) {
            return
        }

        viewModelScope.launch {
            _isLoadingMore.value = true
            currentLimit = 50

            val result = repository.searchSongs(
                query = activeQuery,
                limit = currentLimit
            )

            result
                .onSuccess { fetched ->
                    val merged = (_songs.value + fetched).distinctBy { it.videoId }.take(50)
                    _songs.value = merged
                    _hasMore.value = false
                    songCache.saveSearch(activeQuery, merged)
                }
                .onFailure {
                    _hasMore.value = false
                }

            _isLoadingMore.value = false
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _query.value = ""
        _songs.value = emptyList()
        _artists.value = emptyList()
        _albums.value = emptyList()
        _error.value = null
        _isLoading.value = false
        _isLoadingMore.value = false
        _hasMore.value = false
        _isOfflineCache.value = false
    }
}

class SearchViewModelFactory(
    private val repository: SearchRepository,
    private val songCache: SongCache
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SearchViewModel::class.java)) {
            return SearchViewModel(repository, songCache) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}