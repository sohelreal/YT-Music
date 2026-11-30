package com.musicflow.app.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.core.app.ServiceCompat
import androidx.media3.session.MediaSessionService
import com.musicflow.app.MainActivity
import com.musicflow.app.R

object PlaybackServiceBridge {
    @Volatile var onNextRequested: (() -> Unit)? = null
    @Volatile var onPreviousRequested: (() -> Unit)? = null
    @Volatile var hasNextTrack: () -> Boolean = { false }
    @Volatile var hasPreviousTrack: () -> Boolean = { false }
    @Volatile var onExoPlayerAttached: ((ExoPlayer?) -> Unit)? = null
    @Volatile var onTaskRemovedStop: (() -> Unit)? = null
    @Volatile var onServiceDestroyed: (() -> Unit)? = null
}

@OptIn(UnstableApi::class)
class MusicPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        // Fast-start buffer configuration so tracks start playing rapidly without lag
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 1_200,
                /* bufferForPlaybackAfterRebufferMs = */ 2_500
            )
            .build()

        val realPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setLoadControl(loadControl)
            .build()

        exoPlayer = realPlayer
        PlaybackServiceBridge.onExoPlayerAttached?.invoke(realPlayer)

        val forwardingPlayer = object : ForwardingPlayer(realPlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(COMMAND_SEEK_TO_NEXT)
                    .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(COMMAND_SEEK_TO_PREVIOUS)
                    .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> PlaybackServiceBridge.hasNextTrack()
                    COMMAND_SEEK_TO_PREVIOUS, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> PlaybackServiceBridge.hasPreviousTrack()
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun hasNextMediaItem(): Boolean = PlaybackServiceBridge.hasNextTrack()

            override fun hasPreviousMediaItem(): Boolean = PlaybackServiceBridge.hasPreviousTrack()

            override fun seekToNext() {
                PlaybackServiceBridge.onNextRequested?.invoke()
            }

            override fun seekToNextMediaItem() {
                PlaybackServiceBridge.onNextRequested?.invoke()
            }

            override fun seekToPrevious() {
                if (realPlayer.currentPosition > 3500L) {
                    realPlayer.seekTo(0L)
                } else {
                    PlaybackServiceBridge.onPreviousRequested?.invoke()
                }
            }

            override fun seekToPreviousMediaItem() {
                PlaybackServiceBridge.onPreviousRequested?.invoke()
            }
        }

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .build()
            .apply { setSmallIcon(R.drawable.ic_notification_music) }
        setMediaNotificationProvider(notificationProvider)

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(sessionActivityIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Stop playback and clear notification immediately when the user closes/swipes the app from Recents.
        // Pressing Home or locking the screen does NOT trigger onTaskRemoved, so background play keeps working.
        PlaybackServiceBridge.onTaskRemovedStop?.invoke()
        exoPlayer?.apply {
            playWhenReady = false
            stop()
            clearMediaItems()
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        PlaybackServiceBridge.onExoPlayerAttached?.invoke(null)
        PlaybackServiceBridge.onServiceDestroyed?.invoke()
        mediaSession?.release()
        mediaSession = null
        exoPlayer?.release()
        exoPlayer = null
        super.onDestroy()
    }
}
