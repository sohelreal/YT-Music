package com.musicflow.app.ui.videos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.ui.components.EmptyStateView
import com.musicflow.app.ui.components.ErrorRetryCard
import com.musicflow.app.ui.components.TrackListRow
import com.musicflow.app.utilities.CatalogPresets

@Composable
fun VideosScreen(
    viewModel: VideosViewModel,
    currentPlayingId: String?,
    favoriteIds: Set<String>,
    onOpenSearch: () -> Unit,
    onPlayQueue: (List<MediaTrack>, Int, Boolean?) -> Unit,
    onToggleFavorite: (MediaTrack) -> Unit,
    onAddToPlaylist: (MediaTrack) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { viewModel.ensureLoaded() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Videos", style = MaterialTheme.typography.headlineMedium)
            Row {
                IconButton(onClick = onOpenSearch) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                IconButton(onClick = viewModel::refresh) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh") }
            }
        }

        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(CatalogPresets.videoCategories, key = { "vc_${it.id}" }) { cat ->
                FilterChip(
                    selected = uiState.selectedCategory.id == cat.id,
                    onClick = { viewModel.selectCategory(cat) },
                    label = { Text(cat.label) }
                )
            }
        }

        when {
            uiState.isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            uiState.errorMessage != null -> ErrorRetryCard(uiState.errorMessage.orEmpty(), viewModel::refresh)
            uiState.items.isEmpty() -> EmptyStateView(Icons.Rounded.VideoLibrary, "No Videos Found", "Try another category or retry.", "Retry", viewModel::refresh)
            else -> {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
                    itemsIndexed(uiState.items, key = { idx, t -> "vid_${idx}_${t.id}" }) { idx, track ->
                        TrackListRow(
                            track = track,
                            isPlaying = track.id == currentPlayingId,
                            isFavorite = track.id in favoriteIds,
                            // Videos tab opens directly in Video mode (still plays in background when screen locks!)
                            onClick = { onPlayQueue(uiState.items, idx, true) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) }
                        )
                    }
                }
            }
        }
    }
}
