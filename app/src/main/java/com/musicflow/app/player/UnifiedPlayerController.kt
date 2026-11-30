package com.musicflow.app.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.musicflow.app.data.LibraryRepository
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.domain.PlaybackState
import com.musicflow.app.domain.RepeatMode
import com.musicflow.app.domain.ResolvedStream
import com.musicflow.app.domain.TrackSource
import com.musicflow.app.settings.PreferencesRepository
import com.musicflow.app.youtube.YouTubeStreamRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class UnifiedPlayerController(
    private val context: Context,
    private val streamRepository: YouTubeStreamRepository,
    private val libraryRepository: LibraryRepository,
    private val preferencesRepository: PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val _exoPlayer = MutableStateFlow<ExoPlayer?>(null)
    val exoPlayer: StateFlow<ExoPlayer?> = _exoPlayer.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private var currentResolved: ResolvedStream? = null
    private var resolveJob: Job? = null
    private var prefetchJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var pendingStart: Triple<List<MediaTrack>, Int, Boolean?>? = null
    private var retryCount = 0

    init {
        PlaybackServiceBridge.onExoPlayerAttached = { player -> _exoPlayer.value = player }
        PlaybackServiceBridge.onNextRequested = { skipNext() }
        PlaybackServiceBridge.onPreviousRequested = { skipPrevious() }
        PlaybackServiceBridge.hasNextTrack = { canSkipNext() }
        PlaybackServiceBridge.hasPreviousTrack = { canSkipPrevious() }
        PlaybackServiceBridge.onTaskRemovedStop = { resetStateOnClose() }
        PlaybackServiceBridge.onServiceDestroyed = {
            mediaController = null
            controllerFuture = null
        }

        connectService()
        startProgressTicker()
    }

    private fun connectService() {
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    scope.launch {
                        val savedSpeed = preferencesRepository.preferencesFlow.first().playbackSpeed
                        controller.playbackParameters = PlaybackParameters(savedSpeed)
                        _playbackState.update { it.copy(playbackSpeed = savedSpeed) }
                        pendingStart?.let { (tracks, idx, forceVideo) ->
                            pendingStart = null
                            playQueue(tracks, idx, forceVideo)
                        }
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private fun startProgressTicker() {
        scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && _playbackState.value.currentTrack != null) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L }
                        ?: currentResolved?.durationMs
                        ?: _playbackState.value.currentTrack?.durationMs
                        ?: 0L
                    _playbackState.update {
                        it.copy(
                            positionMs = pos,
                            durationMs = dur,
                            isPlaying = controller.isPlaying,
                            isBuffering = controller.playbackState == Player.STATE_BUFFERING
                        )
                    }
                }
                delay(500L)
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val isBuffering = playbackState == Player.STATE_BUFFERING
            _playbackState.update { it.copy(isBuffering = isBuffering) }
            if (playbackState == Player.STATE_ENDED) {
                handleTrackEnded()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playbackState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val state = _playbackState.value
            val track = state.currentTrack ?: return
            if (track.source == TrackSource.YOUTUBE && retryCount < 1) {
                retryCount++
                // Refresh expired stream URL once automatically
                loadTrackAt(state.currentIndex, state.isVideoMode, seekMs = state.positionMs, forceRefreshStream = true)
            } else {
                _playbackState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        isResolvingStream = false,
                        errorMessage = "Playback interrupted. Tap Retry or Next Track."
                    )
                }
            }
        }
    }

    fun playQueue(tracks: List<MediaTrack>, startIndex: Int = 0, forceVideoMode: Boolean? = null) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val activeController = mediaController
        if (activeController == null || !activeController.isConnected) {
            mediaController = null
            pendingStart = Triple(tracks, safeIndex, forceVideoMode)
            connectService()
            return
        }

        scope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            val selectedTrack = tracks[safeIndex]
            val useVideo = when {
                selectedTrack.source == TrackSource.LOCAL -> false
                forceVideoMode != null -> forceVideoMode
                else -> !prefs.audioOnlyByDefault
            }

            _playbackState.update {
                it.copy(
                    queue = tracks,
                    currentIndex = safeIndex,
                    currentTrack = selectedTrack,
                    isVideoMode = useVideo,
                    errorMessage = null
                )
            }
            loadTrackAt(safeIndex, useVideo, seekMs = 0L, forceRefreshStream = false)
        }
    }

    fun playSingleTrack(track: MediaTrack, forceVideoMode: Boolean? = null) {
        playQueue(listOf(track), 0, forceVideoMode)
    }

    fun selectQueueIndex(index: Int) {
        val state = _playbackState.value
        if (index !in state.queue.indices) return
        val targetTrack = state.queue[index]
        val useVideo = if (targetTrack.source == TrackSource.LOCAL) false else state.isVideoMode
        loadTrackAt(index, useVideo, seekMs = 0L, forceRefreshStream = false)
    }

    fun retryCurrentTrack() {
        val state = _playbackState.value
        if (state.currentIndex in state.queue.indices) {
            loadTrackAt(state.currentIndex, state.isVideoMode, seekMs = 0L, forceRefreshStream = true)
        }
    }

    fun toggleVideoAudioMode() {
        val state = _playbackState.value
        val track = state.currentTrack ?: return
        if (track.source != TrackSource.YOUTUBE) return

        val resolved = currentResolved ?: return
        val targetVideo = !state.isVideoMode
        if (targetVideo && resolved.videoUrl.isNullOrBlank() && resolved.hlsUrl.isNullOrBlank()) return

        val currentPos = mediaController?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
        val wasPlaying = mediaController?.isPlaying ?: state.isPlaying
        applyResolvedToPlayer(track, resolved, targetVideo, currentPos, autoPlay = wasPlaying)
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else if (controller.playbackState == Player.STATE_ENDED) {
            controller.seekTo(0L)
            controller.play()
        } else if (controller.mediaItemCount > 0) {
            controller.play()
        } else {
            retryCurrentTrack()
        }
    }

    fun stop() {
        resolveJob?.cancel()
        prefetchJob?.cancel()
        cancelSleepTimer()
        currentResolved = null
        mediaController?.apply {
            stop()
            clearMediaItems()
        }
        _playbackState.update {
            PlaybackState(
                playbackSpeed = it.playbackSpeed,
                shuffleEnabled = it.shuffleEnabled,
                repeatMode = it.repeatMode
            )
        }
    }

    private fun resetStateOnClose() {
        resolveJob?.cancel()
        prefetchJob?.cancel()
        cancelSleepTimer()
        currentResolved = null
        _playbackState.update {
            PlaybackState(
                playbackSpeed = it.playbackSpeed,
                shuffleEnabled = it.shuffleEnabled,
                repeatMode = it.repeatMode
            )
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        mediaController?.seekTo(clamped)
        _playbackState.update { it.copy(positionMs = clamped) }
    }

    fun skipNext() {
        val state = _playbackState.value
        if (state.queue.isEmpty()) return
        val nextIdx = computeNextIndex(state, manual = true) ?: return
        selectQueueIndex(nextIdx)
    }

    fun skipPrevious() {
        val state = _playbackState.value
        if (state.queue.isEmpty()) return
        val currentPos = mediaController?.currentPosition ?: 0L
        if (currentPos > 3500L) {
            seekTo(0L)
            return
        }
        val prevIdx = when {
            state.currentIndex > 0 -> state.currentIndex - 1
            state.repeatMode == RepeatMode.ALL -> state.queue.lastIndex
            else -> 0
        }
        selectQueueIndex(prevIdx)
    }

    fun toggleShuffle() {
        _playbackState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _playbackState.update {
            val next = when (it.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.playbackParameters = PlaybackParameters(clamped)
        scope.launch { preferencesRepository.setPlaybackSpeed(clamped) }
        _playbackState.update { it.copy(playbackSpeed = clamped) }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _playbackState.update { it.copy(sleepTimerRemainingMs = 0L) }
            return
        }
        val endMs = System.currentTimeMillis() + minutes * 60_000L
        sleepTimerJob = scope.launch {
            while (isActive) {
                val rem = (endMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _playbackState.update { it.copy(sleepTimerRemainingMs = rem) }
                if (rem == 0L) {
                    mediaController?.pause()
                    break
                }
                delay(1000L)
            }
        }
    }

    fun cancelSleepTimer() = setSleepTimer(0)

    fun removeFromQueue(index: Int) {
        val state = _playbackState.value
        if (index !in state.queue.indices || state.queue.size <= 1) return
        val updated = state.queue.toMutableList().apply { removeAt(index) }
        val newCurrentIdx = when {
            index < state.currentIndex -> state.currentIndex - 1
            index == state.currentIndex -> state.currentIndex.coerceAtMost(updated.lastIndex)
            else -> state.currentIndex
        }
        _playbackState.update { it.copy(queue = updated, currentIndex = newCurrentIdx) }
        if (index == state.currentIndex) {
            selectQueueIndex(newCurrentIdx)
        }
    }

    private fun canSkipNext(): Boolean {
        val st = _playbackState.value
        return st.queue.size > 1 && (st.currentIndex < st.queue.lastIndex || st.repeatMode == RepeatMode.ALL || st.shuffleEnabled)
    }

    private fun canSkipPrevious(): Boolean {
        val st = _playbackState.value
        return st.queue.isNotEmpty()
    }

    private fun handleTrackEnded() {
        val state = _playbackState.value
        if (state.repeatMode == RepeatMode.ONE) {
            seekTo(0L)
            mediaController?.play()
            return
        }
        val nextIdx = computeNextIndex(state, manual = false)
        if (nextIdx != null) {
            selectQueueIndex(nextIdx)
        } else {
            _playbackState.update { it.copy(isPlaying = false) }
        }
    }

    private fun computeNextIndex(state: PlaybackState, manual: Boolean): Int? {
        if (state.queue.isEmpty()) return null
        if (state.shuffleEnabled && state.queue.size > 1) {
            val candidates = state.queue.indices.filter { it != state.currentIndex }
            return candidates.randomOrNull()
        }
        return when {
            state.currentIndex < state.queue.lastIndex -> state.currentIndex + 1
            state.repeatMode == RepeatMode.ALL || manual -> 0
            else -> null
        }
    }

    private fun loadTrackAt(
        index: Int,
        wantVideo: Boolean,
        seekMs: Long,
        forceRefreshStream: Boolean
    ) {
        val state = _playbackState.value
        val track = state.queue.getOrNull(index) ?: return
        resolveJob?.cancel()
        retryCount = 0

        _playbackState.update {
            it.copy(
                currentTrack = track,
                currentIndex = index,
                isVideoMode = wantVideo,
                isResolvingStream = track.source == TrackSource.YOUTUBE,
                isBuffering = true,
                positionMs = seekMs,
                durationMs = track.durationMs,
                errorMessage = null
            )
        }

        resolveJob = scope.launch {
            try {
                runCatching { libraryRepository.recordRecent(track) }
                val dataSaver = preferencesRepository.preferencesFlow.first().dataSaverEnabled
                val result = streamRepository.resolveStream(track, dataSaver = dataSaver, forceRefresh = forceRefreshStream)
                result.onSuccess { resolved ->
                    currentResolved = resolved

                    // If user tapped a single track (queue size 1), enrich Up Next with related YouTube tracks!
                    if (_playbackState.value.queue.size == 1 && resolved.relatedTracks.isNotEmpty()) {
                        val enrichedQueue = (listOf(track) + resolved.relatedTracks).distinctBy { it.id }
                        _playbackState.update { it.copy(queue = enrichedQueue) }
                    }

                    applyResolvedToPlayer(track, resolved, wantVideo, seekMs, autoPlay = true)
                    prefetchNextTrack(dataSaver)
                }.onFailure { err ->
                    _playbackState.update {
                        it.copy(
                            isResolvingStream = false,
                            isBuffering = false,
                            isPlaying = false,
                            errorMessage = err.localizedMessage ?: "Could not load stream. Tap Retry or Next."
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _playbackState.update {
                    it.copy(
                        isResolvingStream = false,
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = e.localizedMessage ?: "Unexpected playback error."
                    )
                }
            }
        }
    }

    private fun applyResolvedToPlayer(
        track: MediaTrack,
        resolved: ResolvedStream,
        wantVideo: Boolean,
        seekMs: Long,
        autoPlay: Boolean
    ) {
        val controller = mediaController ?: return
        val hasVideo = !resolved.videoUrl.isNullOrBlank() || !resolved.hlsUrl.isNullOrBlank()

        val chosenUrl: String? = when {
            track.source == TrackSource.LOCAL -> track.mediaUrl
            wantVideo -> resolved.videoUrl ?: resolved.hlsUrl ?: resolved.audioUrl
            else -> resolved.audioUrl ?: resolved.hlsUrl ?: resolved.videoUrl
        }

        if (chosenUrl.isNullOrBlank()) {
            _playbackState.update {
                it.copy(
                    isResolvingStream = false,
                    isBuffering = false,
                    errorMessage = "No playable audio or video stream available."
                )
            }
            return
        }

        val actualVideoMode = wantVideo && hasVideo && (chosenUrl == resolved.videoUrl || chosenUrl == resolved.hlsUrl)
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setArtworkUri(track.thumbnailUrl.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
            .build()

        val mediaItem = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(chosenUrl))
            .setMediaMetadata(metadata)
            .build()

        controller.setMediaItem(mediaItem, seekMs.coerceAtLeast(0L))
        controller.prepare()
        if (autoPlay) controller.play() else controller.pause()

        _playbackState.update {
            it.copy(
                isResolvingStream = false,
                isVideoMode = actualVideoMode,
                hasVideoStream = hasVideo,
                durationMs = if (resolved.durationMs > 0L) resolved.durationMs else track.durationMs,
                errorMessage = null
            )
        }
    }

    private fun prefetchNextTrack(dataSaver: Boolean) {
        prefetchJob?.cancel()
        val state = _playbackState.value
        val nextTrack = state.queue.getOrNull(state.currentIndex + 1) ?: return
        if (nextTrack.source != TrackSource.YOUTUBE) return
        prefetchJob = scope.launch {
            delay(2500L)
            runCatching { streamRepository.resolveStream(nextTrack, dataSaver = dataSaver, forceRefresh = false) }
        }
    }

    fun release() {
        resolveJob?.cancel()
        prefetchJob?.cancel()
        sleepTimerJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
    }
}
