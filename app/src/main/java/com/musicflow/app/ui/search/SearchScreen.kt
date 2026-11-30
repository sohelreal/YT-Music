package com.musicflow.app.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.ui.components.EmptyStateView
import com.musicflow.app.ui.components.ErrorRetryCard
import com.musicflow.app.ui.components.SectionHeader
import com.musicflow.app.ui.components.TrackListRow

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    currentPlayingId: String?,
    favoriteIds: Set<String>,
    onBack: () -> Unit,
    onPlayQueue: (List<MediaTrack>, Int, Boolean?) -> Unit,
    onToggleFavorite: (MediaTrack) -> Unit,
    onAddToPlaylist: (MediaTrack) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            OutlinedTextField(
                value = uiState.query,
                onValueChange = viewModel::onQueryChange,
                placeholder = { Text("Search songs, artists, natok, podcasts...") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.executeSearch() }),
                trailingIcon = {
                    Row {
                        if (uiState.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onQueryChange("") }) { Icon(Icons.Rounded.Clear, contentDescription = "Clear") }
                        }
                        IconButton(onClick = { viewModel.executeSearch() }) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (!uiState.hasSearched) {
            val histSet = history.map { it.lowercase() }.toSet()
            val suggestions = viewModel.suggestions().filter { it.lowercase() !in histSet }

            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
                if (history.isNotEmpty()) {
                    item(key = "h_hdr") { SectionHeader("Recent Searches", "Clear All", viewModel::clearHistory) }
                    itemsIndexed(history, key = { idx, q -> "h_${idx}_$q" }) { _, q ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.executeSearch(q) }.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(q, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = { viewModel.deleteHistory(q) }) { Icon(Icons.Rounded.Close, contentDescription = "Delete") }
                        }
                    }
                }
                if (suggestions.isNotEmpty()) {
                    item(key = "s_hdr") { SectionHeader("Popular Searches") }
                    itemsIndexed(suggestions, key = { idx, s -> "s_${idx}_$s" }) { _, s ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { viewModel.executeSearch(s) }.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(s, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
                if (uiState.localResults.isNotEmpty()) {
                    item(key = "loc_hdr") { SectionHeader("On This Phone (${uiState.localResults.size})") }
                    itemsIndexed(uiState.localResults, key = { idx, t -> "sl_${idx}_${t.id}" }) { idx, track ->
                        TrackListRow(
                            track = track,
                            isPlaying = track.id == currentPlayingId,
                            isFavorite = track.id in favoriteIds,
                            onClick = { onPlayQueue(uiState.localResults, idx, false) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) }
                        )
                    }
                }

                item(key = "yt_hdr") { SectionHeader("Online Results") }
                when {
                    uiState.isLoading -> item(key = "load") {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    }
                    uiState.errorMessage != null -> item(key = "err") {
                        ErrorRetryCard(uiState.errorMessage.orEmpty(), { viewModel.executeSearch() })
                    }
                    uiState.youtubeResults.isEmpty() -> item(key = "empty") {
                        EmptyStateView(Icons.Rounded.Search, "No Results Found", "Try another keyword.", "Retry", { viewModel.executeSearch() })
                    }
                    else -> {
                        itemsIndexed(uiState.youtubeResults, key = { idx, t -> "sy_${idx}_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isPlaying = track.id == currentPlayingId,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayQueue(uiState.youtubeResults, idx, null) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }
            }
        }
    }
}
