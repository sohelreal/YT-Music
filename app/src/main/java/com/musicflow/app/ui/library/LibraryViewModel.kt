package com.musicflow.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.musicflow.app.AppContainer
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.domain.Playlist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryViewModel(private val container: AppContainer) : ViewModel() {

    val playlists: StateFlow<List<Playlist>> = container.libraryRepository.playlists.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val favorites: StateFlow<List<MediaTrack>> = container.libraryRepository.favorites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recent: StateFlow<List<MediaTrack>> = container.libraryRepository.recentTracks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observePlaylistTracks(id: Long): Flow<List<MediaTrack>> = container.libraryRepository.observePlaylistTracks(id)
    fun createPlaylist(name: String) { viewModelScope.launch { container.libraryRepository.createPlaylist(name) } }
    fun renamePlaylist(id: Long, newName: String) { viewModelScope.launch { container.libraryRepository.renamePlaylist(id, newName) } }
    fun deletePlaylist(id: Long) { viewModelScope.launch { container.libraryRepository.deletePlaylist(id) } }
    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) { viewModelScope.launch { container.libraryRepository.removeFromPlaylist(playlistId, trackId) } }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = LibraryViewModel(container) as T
    }
}
