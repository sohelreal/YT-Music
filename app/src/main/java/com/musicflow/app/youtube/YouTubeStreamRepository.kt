package com.musicflow.app.youtube

import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.domain.ResolvedStream
import com.musicflow.app.domain.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class YouTubeStreamRepository {

    private val initialized = AtomicBoolean(false)
    private val feedCache = ConcurrentHashMap<String, Pair<Long, List<MediaTrack>>>()
    private val streamCache = ConcurrentHashMap<String, ResolvedStream>()

    private fun ensureInitialized() {
        if (initialized.compareAndSet(false, true)) {
            NewPipe.init(
                OkHttpDownloader.instance,
                Localization("en", "US"),
                ContentCountry("US")
            )
        }
    }

    suspend fun searchTracks(
        query: String,
        forceRefresh: Boolean = false
    ): Result<List<MediaTrack>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext Result.success(emptyList())

        val cacheKey = cleanQuery.lowercase()
        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            feedCache[cacheKey]?.let { (ts, cached) ->
                if (now - ts < FEED_TTL_MS && cached.isNotEmpty()) {
                    return@withContext Result.success(cached)
                }
            }
        }

        runCatching {
            ensureInitialized()
            val service = ServiceList.YouTube
            val qh = service.searchQHFactory.fromQuery(cleanQuery)
            val searchInfo = SearchInfo.getInfo(service, qh)
            val tracks = searchInfo.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { it.toMediaTrack() }
                .distinctBy { it.id }

            if (tracks.isNotEmpty()) {
                feedCache[cacheKey] = System.currentTimeMillis() to tracks
            }
            tracks
        }
    }

    suspend fun resolveStream(
        track: MediaTrack,
        dataSaver: Boolean = false,
        forceRefresh: Boolean = false
    ): Result<ResolvedStream> = withContext(Dispatchers.IO) {
        if (track.source == TrackSource.LOCAL) {
            return@withContext Result.success(
                ResolvedStream(
                    trackId = track.id,
                    audioUrl = track.mediaUrl,
                    videoUrl = null,
                    hlsUrl = null,
                    durationMs = track.durationMs
                )
            )
        }

        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            streamCache[track.id]?.let { cached ->
                if (now - cached.resolvedAtMs < STREAM_TTL_MS) {
                    return@withContext Result.success(cached)
                }
            }
        }

        runCatching {
            ensureInitialized()
            val info = StreamInfo.getInfo(ServiceList.YouTube, track.mediaUrl)
            val bestAudio = pickBestAudio(info.audioStreams.orEmpty(), dataSaver)
            val bestVideo = pickBestMuxedVideo(info.videoStreams.orEmpty(), dataSaver)
            val hls = info.hlsUrl?.takeIf { it.isNotBlank() }

            val related = info.relatedItems
                .orEmpty()
                .filterIsInstance<StreamInfoItem>()
                .mapNotNull { it.toMediaTrack() }
                .distinctBy { it.id }
                .take(15)

            val resolved = ResolvedStream(
                trackId = track.id,
                audioUrl = bestAudio?.content?.takeIf { it.isNotBlank() },
                videoUrl = bestVideo?.content?.takeIf { it.isNotBlank() },
                hlsUrl = hls,
                durationMs = if (info.duration > 0L) info.duration * 1000L else track.durationMs,
                relatedTracks = related,
                resolvedAtMs = System.currentTimeMillis()
            )
            if (resolved.audioUrl == null && resolved.videoUrl == null && resolved.hlsUrl == null) {
                throw IllegalStateException("No playable stream found for this track.")
            }
            streamCache[track.id] = resolved
            resolved
        }
    }

    fun clearCaches() {
        feedCache.clear()
        streamCache.clear()
    }

    private fun pickBestAudio(streams: List<AudioStream>, dataSaver: Boolean): AudioStream? {
        val valid = streams.filter { it.isUrl && it.content.isNotBlank() }
        if (valid.isEmpty()) return null
        val m4a = valid.filter { it.format == MediaFormat.M4A }
        val pool = if (m4a.isNotEmpty()) m4a else valid
        return if (dataSaver) {
            pool.minByOrNull { it.averageBitrate.takeIf { br -> br > 0 } ?: Int.MAX_VALUE }
        } else {
            pool.maxByOrNull { it.averageBitrate }
        }
    }

    private fun pickBestMuxedVideo(streams: List<VideoStream>, dataSaver: Boolean): VideoStream? {
        val valid = streams.filter { it.isUrl && it.content.isNotBlank() && !it.isVideoOnly }
        if (valid.isEmpty()) return null
        val mp4 = valid.filter { it.format == MediaFormat.MPEG_4 }
        val pool = if (mp4.isNotEmpty()) mp4 else valid
        fun resScore(v: VideoStream): Int = v.resolution.filter { it.isDigit() }.toIntOrNull() ?: 0
        return if (dataSaver) {
            pool.firstOrNull { resScore(it) in 360..480 } ?: pool.minByOrNull { resScore(it) }
        } else {
            pool.firstOrNull { resScore(it) == 720 } ?: pool.maxByOrNull { resScore(it) }
        }
    }

    private fun StreamInfoItem.toMediaTrack(): MediaTrack? {
        val videoUrl = url?.takeIf { it.isNotBlank() } ?: return null
        val titleText = name?.takeIf { it.isNotBlank() } ?: return null
        val thumb = thumbnails.lastOrNull()?.url ?: thumbnails.firstOrNull()?.url ?: ""
        val isLiveStream = streamType == StreamType.LIVE_STREAM || streamType == StreamType.AUDIO_LIVE_STREAM
        val durationMillis = if (duration > 0L) duration * 1000L else 0L
        val trackId = extractVideoId(videoUrl)
        return MediaTrack(
            id = trackId,
            title = titleText,
            artist = uploaderName?.takeIf { it.isNotBlank() } ?: "YouTube",
            thumbnailUrl = thumb,
            durationMs = durationMillis,
            source = TrackSource.YOUTUBE,
            mediaUrl = videoUrl,
            isLive = isLiveStream
        )
    }

    private fun extractVideoId(url: String): String {
        val vParam = url.substringAfter("v=", "")
        if (vParam.isNotBlank()) return vParam.substringBefore("&")
        val short = url.substringAfter("youtu.be/", "")
        if (short.isNotBlank()) return short.substringBefore("?")
        return "yt_${url.hashCode()}"
    }

    companion object {
        private const val FEED_TTL_MS = 30L * 60_000L
        private const val STREAM_TTL_MS = 90L * 60_000L
    }
}
