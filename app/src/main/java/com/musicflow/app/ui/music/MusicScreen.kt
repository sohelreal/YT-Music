package com.musicflow.app.ui.music

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.ui.components.EmptyStateView
import com.musicflow.app.ui.components.ErrorRetryCard
import com.musicflow.app.ui.components.TrackListRow
import com.musicflow.app.utilities.AudioPermissionHelper
import com.musicflow.app.utilities.CatalogPresets

@Composable
fun MusicScreen(
    viewModel: MusicViewModel,
    currentPlayingId: String?,
    favoriteIds: Set<String>,
    onOpenSearch: () -> Unit,
    onPlayQueue: (List<MediaTrack>, Int, Boolean?) -> Unit,
    onToggleFavorite: (MediaTrack) -> Unit,
    onAddToPlaylist: (MediaTrack) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val isScanningLocal by viewModel.isScanningLocal.collectAsStateWithLifecycle()

    var hasAudioPerm by remember { mutableStateOf(AudioPermissionHelper.hasAudioPermission(context)) }

    val audioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasAudioPerm = granted
        if (granted) viewModel.scanLocalMusic()
    }

    val safPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            viewModel.importLocalUri(uri) { track -> onPlayQueue(listOf(track), 0, false) }
        }
    }

    LaunchedEffect(uiState.sourceTab) {
        if (uiState.sourceTab == MusicSourceTab.WORLD_HITS) {
            viewModel.ensureWorldLoaded()
        } else if (hasAudioPerm && localTracks.isEmpty()) {
            viewModel.scanLocalMusic()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Music", style = MaterialTheme.typography.headlineMedium)
            Row {
                IconButton(onClick = onOpenSearch) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                if (uiState.sourceTab == MusicSourceTab.ON_PHONE) {
                    IconButton(onClick = { safPicker.launch(arrayOf("audio/*")) }) {
                        Icon(Icons.Rounded.Folder, contentDescription = "Pick audio file")
                    }
                    IconButton(onClick = viewModel::scanLocalMusic) { Icon(Icons.Rounded.Refresh, contentDescription = "Rescan") }
                } else {
                    IconButton(onClick = viewModel::refreshWorld) { Icon(Icons.Rounded.Refresh, contentDescription = "Refresh") }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MusicSourceTab.entries.forEach { tab ->
                FilterChip(
                    selected = uiState.sourceTab == tab,
                    onClick = { viewModel.setSourceTab(tab) },
                    label = { Text(tab.label) },
                    leadingIcon = {
                        Icon(
                            if (tab == MusicSourceTab.WORLD_HITS) Icons.Rounded.Public else Icons.Rounded.Audiotrack,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }

        if (uiState.sourceTab == MusicSourceTab.WORLD_HITS) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CatalogPresets.worldMusicCharts, key = { "chart_${it.id}" }) { preset ->
                    FilterChip(
                        selected = uiState.selectedChart.id == preset.id,
                        onClick = { viewModel.selectChart(preset) },
                        label = { Text(preset.label) }
                    )
                }
            }

            when {
                uiState.isLoadingWorld -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                uiState.worldError != null -> ErrorRetryCard(uiState.worldError.orEmpty(), viewModel::refreshWorld)
                uiState.worldTracks.isEmpty() -> EmptyStateView(Icons.Rounded.Public, "No Music Found", "Tap retry to load the latest popular music.", "Retry", viewModel::refreshWorld)
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
                        item(key = "world_actions") {
                            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { onPlayQueue(uiState.worldTracks, 0, false) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play All")
                                }
                                OutlinedButton(onClick = { onPlayQueue(uiState.worldTracks.shuffled(), 0, false) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle")
                                }
                            }
                        }
                        itemsIndexed(uiState.worldTracks, key = { idx, t -> "wm_${idx}_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isPlaying = track.id == currentPlayingId,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayQueue(uiState.worldTracks, idx, false) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }
            }
        } else {
            if (!hasAudioPerm && localTracks.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.Audiotrack,
                    title = "Offline Music on This Phone",
                    subtitle = "Grant audio access to browse MP3, M4A, AAC, FLAC, and WAV files stored on your device, or pick a file directly.",
                    actionLabel = "Grant Audio Access",
                    onAction = { audioPermLauncher.launch(AudioPermissionHelper.requiredAudioPermission()) }
                )
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    OutlinedButton(onClick = { safPicker.launch(arrayOf("audio/*")) }) { Text("Pick Audio File") }
                }
            } else if (isScanningLocal) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else if (localTracks.isEmpty()) {
                EmptyStateView(Icons.Rounded.Audiotrack, "No Local Audio Files", "Put MP3/M4A/FLAC files on your device or pick one with the folder button.", "Pick Audio File", { safPicker.launch(arrayOf("audio/*")) })
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
                    item(key = "local_shuffle") {
                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                            Button(onClick = { onPlayQueue(localTracks.shuffled(), 0, false) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle All (${localTracks.size})")
                            }
                        }
                    }
                    itemsIndexed(localTracks, key = { idx, t -> "loc_${idx}_${t.id}" }) { idx, track ->
                        TrackListRow(
                            track = track,
                            isPlaying = track.id == currentPlayingId,
                            isFavorite = track.id in favoriteIds,
                            onClick = { onPlayQueue(localTracks, idx, false) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) }
                        )
                    }
                }
            }
        }
    }
}
