package com.musicflow.app.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.utilities.CatalogPresets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val hasSearched: Boolean = false,
    val isLoading: Boolean = false,
    val localResults: List<MediaTrack> = emptyList(),
    val youtubeResults: List<MediaTrack> = emptyList(),
    val errorMessage: String? = null
)

class SearchViewModel(private val container: AppContainer) : ViewModel() {

    val searchHistory: StateFlow<List<String>> = container.libraryRepository.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun onQueryChange(newQuery: String) {
        _uiState.update {
            it.copy(
                query = newQuery,
                hasSearched = if (newQuery.isBlank()) false else it.hasSearched
            )
        }
    }

    fun executeSearch(rawQuery: String = _uiState.value.query) {
        val q = rawQuery.trim()
        if (q.isEmpty()) return

        job?.cancel()
        _uiState.update { it.copy(query = q, hasSearched = true, isLoading = true, errorMessage = null) }

        job = viewModelScope.launch {
            try {
                runCatching { container.libraryRepository.saveSearchQuery(q) }
                val localMatches = runCatching { container.localAudioRepository.searchLocal(q) }.getOrDefault(emptyList())
                _uiState.update { it.copy(localResults = localMatches) }

                container.streamRepository.searchTracks(q, forceRefresh = false)
                    .onSuccess { yt ->
                        _uiState.update { it.copy(youtubeResults = yt, isLoading = false, errorMessage = null) }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(youtubeResults = emptyList(), isLoading = false, errorMessage = err.localizedMessage ?: "Search failed. Please retry.")
                        }
                    }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Search failed.") }
            }
        }
    }

    fun deleteHistory(q: String) { viewModelScope.launch { runCatching { container.libraryRepository.deleteSearchQuery(q) } } }
    fun clearHistory() { viewModelScope.launch { runCatching { container.libraryRepository.clearSearchHistory() } } }

    fun suggestions(): List<String> = CatalogPresets.searchSuggestions

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SearchViewModel(container) as T
    }
}
