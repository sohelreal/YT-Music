package com.musicflow.app.ui.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.domain.PlaybackState
import com.musicflow.app.domain.RepeatMode
import com.musicflow.app.domain.TrackSource
import com.musicflow.app.player.UnifiedPlayerController
import com.musicflow.app.ui.components.SleepTimerDialog
import com.musicflow.app.ui.components.TrackListRow
import com.musicflow.app.ui.components.TrackThumbnail
import com.musicflow.app.utilities.TimeFormatter

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playbackState: PlaybackState,
    controller: UnifiedPlayerController,
    isFavorite: Boolean,
    isInPipMode: Boolean,
    onCollapse: () -> Unit,
    onToggleFavorite: (MediaTrack) -> Unit,
    onAddToPlaylist: (MediaTrack) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val exoPlayer by controller.exoPlayer.collectAsStateWithLifecycle()
    val track = playbackState.currentTrack ?: return

    var isFullscreen by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    fun setFullscreen(enable: Boolean) {
        isFullscreen = enable
        activity?.requestedOrientation = if (enable) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    BackHandler(enabled = isFullscreen) {
        setFullscreen(false)
    }

    if (isInPipMode || isFullscreen) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            if (playbackState.isVideoMode && exoPlayer != null) {
                NativeExoVideoSurface(exoPlayer = exoPlayer!!, modifier = Modifier.fillMaxSize())
            } else {
                TrackThumbnail(url = track.thumbnailUrl, modifier = Modifier.fillMaxSize(), cornerRadius = 0.dp)
            }
            if (!isInPipMode) {
                IconButton(
                    onClick = { setFullscreen(false) },
                    modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit Fullscreen", tint = Color.White, modifier = Modifier.size(32.dp))
                }
            }
        }
        return
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            remainingMs = playbackState.sleepTimerRemainingMs,
            onSelectMinutes = { controller.setSleepTimer(it) },
            onDismiss = { showSleepDialog = false }
        )
    }

    if (showSpeedDialog) {
        val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Playback Speed") },
            text = {
                Column {
                    speeds.forEach { spd ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { controller.setPlaybackSpeed(spd); showSpeedDialog = false }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${spd}x", style = MaterialTheme.typography.bodyLarge)
                            if (playbackState.playbackSpeed == spd) Text("Active", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSpeedDialog = false }) { Text("Close") } }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Header Bar (cleanly below status bar)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCollapse) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Minimize", modifier = Modifier.size(30.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (playbackState.isVideoMode) "VIDEO PLAYER" else "AUDIO PLAYER",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (playbackState.queue.size > 1) {
                    Text(
                        text = "Track ${playbackState.currentIndex + 1} of ${playbackState.queue.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (track.source == TrackSource.YOUTUBE && playbackState.hasVideoStream) {
                FilterChip(
                    selected = playbackState.isVideoMode,
                    onClick = { controller.toggleVideoAudioMode() },
                    label = { Text(if (playbackState.isVideoMode) "Video" else "Audio") },
                    leadingIcon = {
                        Icon(
                            if (playbackState.isVideoMode) Icons.Rounded.Videocam else Icons.Rounded.Audiotrack,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }

        // Visual Area: Native ExoPlayer Video Surface OR Crisp Rounded Album Art
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (playbackState.isVideoMode && exoPlayer != null) {
                NativeExoVideoSurface(exoPlayer = exoPlayer!!, modifier = Modifier.fillMaxSize())
                IconButton(
                    onClick = { setFullscreen(true) },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                ) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = "Fullscreen", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            } else {
                TrackThumbnail(
                    url = track.thumbnailUrl,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 0.dp
                )
            }

            if (playbackState.isResolvingStream || playbackState.isBuffering) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        // Error Banner (if stream fails, tap Retry or Next cleanly)
        playbackState.errorMessage?.let { errMsg ->
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(errMsg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(onClick = { controller.retryCurrentTrack() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Retry")
                    }
                }
            }
        }

        // Scrollable Track Info + Transport Controls + Up Next Queue
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "controls_panel") {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(track.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onToggleFavorite(track) }) {
                            Icon(
                                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onAddToPlaylist(track) }) {
                            Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Add to playlist")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Seek Bar & Time
                    val dur = playbackState.durationMs.coerceAtLeast(1L)
                    Slider(
                        value = playbackState.positionMs.coerceIn(0L, dur).toFloat(),
                        onValueChange = { controller.seekTo(it.toLong()) },
                        valueRange = 0f..dur.toFloat(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(TimeFormatter.formatDuration(playbackState.positionMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(TimeFormatter.formatDuration(playbackState.durationMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Primary Controls: Previous | Play-Pause | Stop | Next
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = { controller.skipPrevious() }) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(36.dp))
                        }

                        FilledIconButton(
                            onClick = { controller.togglePlayPause() },
                            modifier = Modifier.size(64.dp),
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        IconButton(onClick = { controller.stop(); onCollapse() }) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop", modifier = Modifier.size(34.dp))
                        }

                        IconButton(onClick = { controller.skipNext() }) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(36.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Secondary Controls: Shuffle | Repeat | Speed | Sleep Timer
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        IconButton(onClick = { controller.toggleShuffle() }) {
                            Icon(
                                Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { controller.cycleRepeatMode() }) {
                            val icon = if (playbackState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
                            Icon(
                                icon,
                                contentDescription = "Repeat",
                                tint = if (playbackState.repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showSpeedDialog = true }) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${playbackState.playbackSpeed}x")
                        }
                        TextButton(onClick = { showSleepDialog = true }) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (playbackState.sleepTimerRemainingMs > 0L) TimeFormatter.formatDuration(playbackState.sleepTimerRemainingMs) else "Sleep"
                            )
                        }
                    }
                }
            }

            if (playbackState.queue.size > 1) {
                item(key = "queue_hdr") {
                    Text(
                        text = "Up Next (${playbackState.queue.size} tracks)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                itemsIndexed(playbackState.queue, key = { idx, item -> "up_${idx}_${item.id}" }) { idx, qTrack ->
                    val isCurrent = idx == playbackState.currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackListRow(
                            track = qTrack,
                            isPlaying = isCurrent,
                            isFavorite = false,
                            onClick = { controller.selectQueueIndex(idx) },
                            modifier = Modifier.weight(1f)
                        )
                        if (playbackState.queue.size > 1) {
                            IconButton(onClick = { controller.removeFromQueue(idx) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove from queue", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun NativeExoVideoSurface(
    exoPlayer: ExoPlayer,
    modifier: Modifier = Modifier
) {
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    DisposableEffect(exoPlayer) {
        onDispose {
            // Detach video surface cleanly while ExoPlayer continues audio in background!
            playerViewRef?.player = null
            playerViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                keepScreenOn = true
                player = exoPlayer
                playerViewRef = this
            }
        },
        update = { pv ->
            if (pv.player !== exoPlayer) {
                pv.player = exoPlayer
            }
        }
    )
}
