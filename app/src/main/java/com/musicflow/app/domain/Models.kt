package com.musicflow.app.domain

enum class AppThemeMode(val key: String, val label: String) {
    DARK("dark", "Dark"),
    AMOLED("amoled", "AMOLED Black"),
    LIGHT("light", "Light");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

enum class TrackSource {
    YOUTUBE,
    LOCAL
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class MediaTrack(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationMs: Long,
    val source: TrackSource,
    val mediaUrl: String,
    val isLive: Boolean = false
)

data class ResolvedStream(
    val trackId: String,
    val audioUrl: String?,
    val videoUrl: String?,
    val hlsUrl: String?,
    val durationMs: Long,
    val relatedTracks: List<MediaTrack> = emptyList(),
    val resolvedAtMs: Long = System.currentTimeMillis()
)

data class Playlist(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val trackCount: Int = 0
)

data class PlaybackState(
    val currentTrack: MediaTrack? = null,
    val queue: List<MediaTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isResolvingStream: Boolean = false,
    val isVideoMode: Boolean = false,
    val hasVideoStream: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingMs: Long = 0L,
    val errorMessage: String? = null
)

data class CategoryPreset(
    val id: String,
    val label: String,
    val query: String
)
