package com.musica.app.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musica.app.data.model.TopSong
import com.musica.app.data.repository.StatsPeriod
import com.musica.app.data.repository.StatsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class StatsViewModel(
    private val repository: StatsRepository
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(StatsPeriod.ALL_TIME)
    val selectedPeriod: StateFlow<StatsPeriod> = _selectedPeriod.asStateFlow()

    private val _top50PlaylistId = MutableStateFlow<Long?>(null)
    val top50PlaylistId: StateFlow<Long?> = _top50PlaylistId.asStateFlow()

    val top50Songs: StateFlow<List<TopSong>> =
        _selectedPeriod
            .flatMapLatest { period ->
                repository.getTop50Songs(period)
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                emptyList()
            )

    init {
        viewModelScope.launch {
            repository.getTop50Songs(StatsPeriod.ALL_TIME)
                .distinctUntilChangedBy { list -> list.map { it.videoId to it.playCount } }
                .collect {
                    _top50PlaylistId.value = repository.syncTop50Playlist()
                }
        }
    }

    fun setPeriod(period: StatsPeriod) {
        _selectedPeriod.value = period
    }

    fun syncTop50Playlist() {
        viewModelScope.launch {
            _top50PlaylistId.value = repository.syncTop50Playlist()
        }
    }
}

class StatsViewModelFactory(
    private val repository: StatsRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StatsViewModel::class.java)) {
            return StatsViewModel(repository) as T
        }

        throw IllegalArgumentException("Unknown ViewModel class")
    }
}