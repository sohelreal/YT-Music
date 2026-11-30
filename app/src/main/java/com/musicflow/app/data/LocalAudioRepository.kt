package com.musicflow.app.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.domain.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

class LocalAudioRepository(private val context: Context) {

    private val _tracks = MutableStateFlow<List<MediaTrack>>(emptyList())
    val tracks: StateFlow<List<MediaTrack>> = _tracks.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val imported = mutableListOf<MediaTrack>()

    suspend fun scanDeviceAudio() = withContext(Dispatchers.IO) {
        _isScanning.value = true
        try {
            val found = mutableListOf<MediaTrack>()
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.DISPLAY_NAME
            )
            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 15000"
            val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            val albumArtBase = Uri.parse("content://media/external/audio/albumart")

            runCatching {
                context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val durationMs = cursor.getLong(durCol)
                        if (durationMs <= 0L) continue
                        val displayName = cursor.getString(nameCol) ?: "Audio"
                        val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: displayName.substringBeforeLast('.')
                        val rawArtist = cursor.getString(artistCol)
                        val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "Local Audio" else rawArtist
                        val albumId = cursor.getLong(albumIdCol)
                        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                        val art = if (albumId > 0L) ContentUris.withAppendedId(albumArtBase, albumId).toString() else ""
                        found.add(
                            MediaTrack(
                                id = "local_$id", title = title, artist = artist, thumbnailUrl = art,
                                durationMs = durationMs, source = TrackSource.LOCAL, mediaUrl = uri.toString()
                            )
                        )
                    }
                }
            }
            _tracks.value = (imported + found).distinctBy { it.mediaUrl }
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun importAudioUri(uri: Uri): MediaTrack? = withContext(Dispatchers.IO) {
        val track = runCatching {
            val retriever = MediaMetadataRetriever()
            var title: String? = null
            var artist: String? = null
            var durationMs = 0L
            try {
                retriever.setDataSource(context, uri)
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } finally {
                runCatching { retriever.release() }
            }
            if (title.isNullOrBlank()) {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) title = c.getString(0)?.substringBeforeLast('.')
                }
            }
            MediaTrack(
                id = "saf_${uri.toString().hashCode()}",
                title = title?.takeIf { it.isNotBlank() } ?: "Selected Audio",
                artist = artist?.takeIf { it.isNotBlank() } ?: "Device File",
                thumbnailUrl = "", durationMs = durationMs,
                source = TrackSource.LOCAL, mediaUrl = uri.toString()
            )
        }.getOrNull() ?: return@withContext null

        if (imported.none { it.mediaUrl == track.mediaUrl }) imported.add(0, track)
        _tracks.update { (listOf(track) + it).distinctBy { t -> t.mediaUrl } }
        track
    }

    fun searchLocal(query: String): List<MediaTrack> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return _tracks.value.filter { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
    }
}
