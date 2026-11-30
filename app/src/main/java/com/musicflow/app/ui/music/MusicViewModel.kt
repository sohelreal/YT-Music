package com.musicflow.app.ui.music

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.CategoryPreset
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.utilities.CatalogPresets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MusicSourceTab(val label: String) {
    WORLD_HITS("World Latest Hits"),
    ON_PHONE("On This Phone")
}

data class MusicUiState(
    val sourceTab: MusicSourceTab = MusicSourceTab.WORLD_HITS,
    val selectedChart: CategoryPreset = CatalogPresets.worldMusicCharts.first(),
    val worldTracks: List<MediaTrack> = emptyList(),
    val isLoadingWorld: Boolean = false,
    val worldError: String? = null
)

class MusicViewModel(private val container: AppContainer) : ViewModel() {

    val localTracks: StateFlow<List<MediaTrack>> = container.localAudioRepository.tracks
    val isScanningLocal: StateFlow<Boolean> = container.localAudioRepository.isScanning

    private val _uiState = MutableStateFlow(MusicUiState())
    val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()

    fun ensureWorldLoaded() {
        val st = _uiState.value
        if (st.worldTracks.isEmpty() && !st.isLoadingWorld) {
            loadWorldChart(st.selectedChart, forceRefresh = false)
        }
    }

    fun setSourceTab(tab: MusicSourceTab) {
        _uiState.update { it.copy(sourceTab = tab) }
        if (tab == MusicSourceTab.WORLD_HITS) ensureWorldLoaded()
    }

    fun selectChart(preset: CategoryPreset) {
        _uiState.update { it.copy(selectedChart = preset) }
        loadWorldChart(preset, forceRefresh = false)
    }

    fun refreshWorld() = loadWorldChart(_uiState.value.selectedChart, forceRefresh = true)

    fun scanLocalMusic() {
        viewModelScope.launch { container.localAudioRepository.scanDeviceAudio() }
    }

    fun importLocalUri(uri: Uri, onReady: (MediaTrack) -> Unit) {
        viewModelScope.launch {
            val track = container.localAudioRepository.importAudioUri(uri)
            if (track != null) onReady(track)
        }
    }

    private fun loadWorldChart(preset: CategoryPreset, forceRefresh: Boolean) {
        _uiState.update { it.copy(isLoadingWorld = true, worldError = null) }
        viewModelScope.launch {
            container.streamRepository.searchTracks(preset.query, forceRefresh = forceRefresh)
                .onSuccess { list ->
                    _uiState.update { it.copy(worldTracks = list, isLoadingWorld = false, worldError = null) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoadingWorld = false, worldError = err.localizedMessage ?: "Failed to load popular music.")
                    }
                }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MusicViewModel(container) as T
    }
}
