package com.musicflow.app.data

import com.musicflow.app.database.FavoriteTrackEntity
import com.musicflow.app.database.LibraryDao
import com.musicflow.app.database.PlaylistEntity
import com.musicflow.app.database.PlaylistItemEntity
import com.musicflow.app.database.RecentTrackEntity
import com.musicflow.app.database.SearchHistoryEntity
import com.musicflow.app.domain.MediaTrack
import com.musicflow.app.domain.Playlist
import com.musicflow.app.domain.TrackSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepository(private val dao: LibraryDao) {

    val favoriteIds: Flow<Set<String>> = dao.observeFavoriteIds().map { it.toSet() }
    val favorites: Flow<List<MediaTrack>> = dao.observeFavorites().map { list -> list.map { it.toTrack() } }
    val recentTracks: Flow<List<MediaTrack>> = dao.observeRecent().map { list -> list.map { it.toTrack() } }
    val playlists: Flow<List<Playlist>> = dao.observePlaylists().map { rows -> rows.map { Playlist(it.id, it.name, it.createdAt, it.trackCount) } }
    val searchHistory: Flow<List<String>> = dao.observeSearchHistory().map { list -> list.map { it.query } }

    suspend fun toggleFavorite(track: MediaTrack) {
        if (dao.isFavorite(track.id)) {
            dao.removeFavorite(track.id)
        } else {
            dao.addFavorite(
                FavoriteTrackEntity(
                    id = track.id, title = track.title, artist = track.artist,
                    thumbnailUrl = track.thumbnailUrl, durationMs = track.durationMs,
                    source = track.source.name, mediaUrl = track.mediaUrl
                )
            )
        }
    }

    suspend fun recordRecent(track: MediaTrack) {
        dao.recordRecent(
            RecentTrackEntity(
                id = track.id, title = track.title, artist = track.artist,
                thumbnailUrl = track.thumbnailUrl, durationMs = track.durationMs,
                source = track.source.name, mediaUrl = track.mediaUrl,
                playedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearRecent() = dao.clearRecent()

    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return -1L
        return dao.createPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun renamePlaylist(id: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) dao.renamePlaylist(id, clean)
    }

    suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)

    fun observePlaylistTracks(playlistId: Long): Flow<List<MediaTrack>> =
        dao.observePlaylistItems(playlistId).map { list -> list.map { it.toTrack() } }

    suspend fun addToPlaylist(playlistId: Long, track: MediaTrack) {
        dao.addPlaylistItem(
            PlaylistItemEntity(
                playlistId = playlistId, trackId = track.id, title = track.title,
                artist = track.artist, thumbnailUrl = track.thumbnailUrl,
                durationMs = track.durationMs, source = track.source.name, mediaUrl = track.mediaUrl
            )
        )
    }

    suspend fun removeFromPlaylist(playlistId: Long, trackId: String) = dao.removePlaylistItem(playlistId, trackId)

    suspend fun saveSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) dao.saveSearchQuery(SearchHistoryEntity(query = clean))
    }

    suspend fun deleteSearchQuery(query: String) = dao.deleteSearchQuery(query)
    suspend fun clearSearchHistory() = dao.clearSearchHistory()

    private fun FavoriteTrackEntity.toTrack() = MediaTrack(
        id = id, title = title, artist = artist, thumbnailUrl = thumbnailUrl, durationMs = durationMs,
        source = if (source == TrackSource.LOCAL.name) TrackSource.LOCAL else TrackSource.YOUTUBE, mediaUrl = mediaUrl
    )

    private fun RecentTrackEntity.toTrack() = MediaTrack(
        id = id, title = title, artist = artist, thumbnailUrl = thumbnailUrl, durationMs = durationMs,
        source = if (source == TrackSource.LOCAL.name) TrackSource.LOCAL else TrackSource.YOUTUBE, mediaUrl = mediaUrl
    )

    private fun PlaylistItemEntity.toTrack() = MediaTrack(
        id = trackId, title = title, artist = artist, thumbnailUrl = thumbnailUrl, durationMs = durationMs,
        source = if (source == TrackSource.LOCAL.name) TrackSource.LOCAL else TrackSource.YOUTUBE, mediaUrl = mediaUrl
    )
}
