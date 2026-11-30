package com.musicflow.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.R
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.ui.components.ErrorRetryCard
import com.musicflow.app.ui.components.SectionHeader
import com.musicflow.app.ui.components.TrackHorizontalCard
import com.musicflow.app.ui.components.TrackListRow
import com.musicflow.app.utilities.CatalogPresets

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    currentPlayingId: String?,
    favoriteIds: Set<String>,
    onOpenSearch: () -> Unit,
    onPlayQueue: (List<MediaTrack>, Int, Boolean?) -> Unit,
    onToggleFavorite: (MediaTrack) -> Unit,
    onAddToPlaylist: (MediaTrack) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val recent by viewModel.recentTracks.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                }
            }
        }

        item(key = "search_bar") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .clickable(onClick = onOpenSearch),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.search_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (recent.isNotEmpty()) {
            item(key = "recent_block") {
                Spacer(modifier = Modifier.height(6.dp))
                SectionHeader(title = "Recently Played")
                val topRecent = recent.take(12)
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(topRecent, key = { idx, t -> "rec_${idx}_${t.id}" }) { idx, track ->
                        TrackHorizontalCard(track = track, onClick = { onPlayQueue(topRecent, idx, null) })
                    }
                }
            }
        }

        item(key = "category_chips") {
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CatalogPresets.homeFeeds, key = { "home_chip_${it.id}" }) { preset ->
                    FilterChip(
                        selected = uiState.selectedPreset.id == preset.id,
                        onClick = { viewModel.selectPreset(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }
        }

        when {
            uiState.isLoading -> {
                item(key = "loading") {
                    Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            uiState.errorMessage != null -> {
                item(key = "error") {
                    ErrorRetryCard(message = uiState.errorMessage.orEmpty(), onRetry = viewModel::refresh)
                }
            }
            else -> {
                if (uiState.tracks.isNotEmpty()) {
                    item(key = "play_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(onClick = { onPlayQueue(uiState.tracks, 0, null) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play All")
                            }
                            OutlinedButton(onClick = { onPlayQueue(uiState.tracks.shuffled(), 0, null) }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle")
                            }
                        }
                    }
                }
                itemsIndexed(uiState.tracks, key = { idx, t -> "home_${idx}_${t.id}" }) { idx, track ->
                    TrackListRow(
                        track = track,
                        isPlaying = track.id == currentPlayingId,
                        isFavorite = track.id in favoriteIds,
                        onClick = { onPlayQueue(uiState.tracks, idx, null) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) }
                    )
                }
            }
        }
    }
}
