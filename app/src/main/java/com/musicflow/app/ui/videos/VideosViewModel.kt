package com.musicflow.app.ui.videos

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

data class VideosUiState(
    val selectedCategory: CategoryPreset = CatalogPresets.videoCategories.first(),
    val items: List<MediaTrack> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class VideosViewModel(private val container: AppContainer) : ViewModel() {

    private val _uiState = MutableStateFlow(VideosUiState())
    val uiState: StateFlow<VideosUiState> = _uiState.asStateFlow()

    fun ensureLoaded() {
        val st = _uiState.value
        if (st.items.isEmpty() && !st.isLoading) {
            loadCategory(st.selectedCategory, forceRefresh = false)
        }
    }

    fun selectCategory(category: CategoryPreset) {
        _uiState.update { it.copy(selectedCategory = category) }
        loadCategory(category, forceRefresh = false)
    }

    fun refresh() = loadCategory(_uiState.value.selectedCategory, forceRefresh = true)

    private fun loadCategory(category: CategoryPreset, forceRefresh: Boolean) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            container.streamRepository.searchTracks(category.query, forceRefresh = forceRefresh)
                .onSuccess { list ->
                    _uiState.update { it.copy(items = list, isLoading = false, errorMessage = null) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.localizedMessage ?: "Failed to load videos.")
                    }
                }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = VideosViewModel(container) as T
    }
}
