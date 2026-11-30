package com.musicflow.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.CategoryPreset
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.utilities.CatalogPresets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val selectedPreset: CategoryPreset = CatalogPresets.homeFeeds.first(),
    val tracks: List<MediaTrack> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    val recentTracks: StateFlow<List<MediaTrack>> = container.libraryRepository.recentTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadFeed(_uiState.value.selectedPreset, forceRefresh = false)
    }

    fun selectPreset(preset: CategoryPreset) {
        _uiState.update { it.copy(selectedPreset = preset) }
        loadFeed(preset, forceRefresh = false)
    }

    fun refresh() {
        loadFeed(_uiState.value.selectedPreset, forceRefresh = true)
    }

    private fun loadFeed(preset: CategoryPreset, forceRefresh: Boolean) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            container.streamRepository.searchTracks(preset.query, forceRefresh = forceRefresh)
                .onSuccess { items ->
                    _uiState.update { it.copy(tracks = items, isLoading = false, errorMessage = null) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.localizedMessage ?: "Could not load feed. Check internet and retry.")
                    }
                }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(container) as T
    }
}
