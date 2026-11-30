package com.musicflow.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil.Coil
import coil.annotation.ExperimentalCoilApi
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.AppThemeMode
import com.musicflow.app.settings.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = container.preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { container.preferencesRepository.setThemeMode(mode) } }
    fun setAudioOnlyByDefault(enabled: Boolean) { viewModelScope.launch { container.preferencesRepository.setAudioOnlyByDefault(enabled) } }
    fun setDataSaver(enabled: Boolean) { viewModelScope.launch { container.preferencesRepository.setDataSaver(enabled) } }

    @OptIn(ExperimentalCoilApi::class)
    fun clearCache() {
        viewModelScope.launch {
            container.streamRepository.clearCaches()
            withContext(Dispatchers.IO) {
                runCatching {
                    val loader = Coil.imageLoader(container.appContext)
                    loader.memoryCache?.clear()
                    loader.diskCache?.clear()
                }
            }
            _status.value = "Stream and thumbnail caches cleared."
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            container.libraryRepository.clearSearchHistory()
            _status.value = "Search history cleared."
        }
    }

    fun clearRecentHistory() {
        viewModelScope.launch {
            container.libraryRepository.clearRecent()
            _status.value = "Playback history cleared."
        }
    }

    fun dismissStatus() { _status.value = null }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(container) as T
    }
}
