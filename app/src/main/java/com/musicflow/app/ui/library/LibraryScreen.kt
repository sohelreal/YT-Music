package com.musicflow.app.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.domain.Playlist
import com.musicflow.app.ui.components.EmptyStateView
import com.musicflow.app.ui.components.TrackListRow

private enum class LibraryTab(val label: String) {
    FAVORITES("Favorites"),
    PLAYLISTS("Playlists"),
    RECENT("Recent")
}

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    currentPlayingId: String?,
    favoriteIds: Set<String>,
    onPlayQueue: (List<MediaTrack>, Int, Boolean?) -> Unit,
    onToggleFavorite: (MediaTrack) -> Unit,
    onAddToPlaylist: (MediaTrack) -> Unit
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(LibraryTab.FAVORITES) }
    var activePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Playlist") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, placeholder = { Text("Playlist name") }, singleLine = true) },
            confirmButton = { Button(onClick = { if (name.isNotBlank()) { viewModel.createPlaylist(name); showCreateDialog = false } }) { Text("Create") } },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    playlistToRename?.let { pl ->
        var newName by remember(pl.id) { mutableStateOf(pl.name) }
        AlertDialog(
            onDismissRequest = { playlistToRename = null },
            title = { Text("Rename Playlist") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = { Button(onClick = { if (newName.isNotBlank()) { viewModel.renamePlaylist(pl.id, newName); playlistToRename = null } }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { playlistToRename = null }) { Text("Cancel") } }
        )
    }

    activePlaylist?.let { pl ->
        val tracks by viewModel.observePlaylistTracks(pl.id).collectAsStateWithLifecycle(initialValue = emptyList())
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { activePlaylist = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Text(pl.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (tracks.isEmpty()) {
                EmptyStateView(Icons.AutoMirrored.Rounded.QueueMusic, "Empty Playlist", "Tap the playlist icon on any song or video to add it here.")
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
                    itemsIndexed(tracks, key = { idx, t -> "pl_${idx}_${t.id}" }) { idx, track ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TrackListRow(
                                track = track,
                                isPlaying = track.id == currentPlayingId,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayQueue(tracks, idx, null) },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { viewModel.removeTrackFromPlaylist(pl.id, track.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove")
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Library", style = MaterialTheme.typography.headlineMedium)
            IconButton(onClick = { showCreateDialog = true }) { Icon(Icons.Rounded.Add, contentDescription = "Create playlist") }
        }

        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LibraryTab.entries, key = { "lt_${it.name}" }) { tab ->
                FilterChip(selected = selectedTab == tab, onClick = { selectedTab = tab }, label = { Text(tab.label) })
            }
        }

        when (selectedTab) {
            LibraryTab.FAVORITES -> {
                if (favorites.isEmpty()) {
                    EmptyStateView(Icons.Rounded.Favorite, "No Favorites Yet", "Tap the heart icon on any song or video to save it here.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
                        itemsIndexed(favorites, key = { idx, t -> "fav_${idx}_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isPlaying = track.id == currentPlayingId,
                                isFavorite = true,
                                onClick = { onPlayQueue(favorites, idx, null) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToPlaylist = { onAddToPlaylist(track) }
                            )
                        }
                    }
                }
            }
            LibraryTab.PLAYLISTS -> {
                if (playlists.isEmpty()) {
                    EmptyStateView(Icons.AutoMirrored.Rounded.QueueMusic, "No Playlists Yet", "Organize YouTube and local songs into playlists with no account needed.", "Create Playlist", { showCreateDialog = true })
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
                        items(playlists, key = { "p_${it.id}" }) { pl ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { activePlaylist = pl }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    Text("${pl.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { playlistToRename = pl }) { Icon(Icons.Rounded.Edit, contentDescription = "Rename") }
                                IconButton(onClick = { viewModel.deletePlaylist(pl.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete") }
                            }
                        }
                    }
                }
            }
            LibraryTab.RECENT -> {
                if (recent.isEmpty()) {
                    EmptyStateView(Icons.Rounded.History, "No Recent Plays", "Songs and videos you play appear here automatically.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
                        itemsIndexed(recent, key = { idx, t -> "his_${idx}_${t.id}" }) { idx, track ->
                            TrackListRow(
                                track = track,
                                isPlaying = track.id == currentPlayingId,
                                isFavorite = track.id in favoriteIds,
                                onClick = { onPlayQueue(recent, idx, null) },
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
