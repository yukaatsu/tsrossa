package com.yuka.musicplayer.data.library

import android.content.Context
import android.content.SharedPreferences
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.util.PlaylistStorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Data-layer repository encapsulating playlist persistence, legacy v2 migration,
 * CRUD mutations, and playable file resolution.
 */
internal object PlaylistRepository {

    private const val PREF_PLAYLISTS_V2_MIGRATED = "playlists_v2_migrated"

    suspend fun migrateAndLoadAll(
        context: Context,
        sharedPref: SharedPreferences
    ): List<Playlist> = withContext(Dispatchers.IO) {
        if (!sharedPref.getBoolean(PREF_PLAYLISTS_V2_MIGRATED, false)) {
            PlaylistStorageHelper.performOneTimeLegacyReset(context, sharedPref)
        }
        PlaylistStorageHelper.loadAllPlaylists(context)
    }

    suspend fun loadAll(context: Context): List<Playlist> = withContext(Dispatchers.IO) {
        PlaylistStorageHelper.loadAllPlaylists(context)
    }

    suspend fun create(context: Context, name: String): Pair<Playlist, List<Playlist>> = withContext(Dispatchers.IO) {
        PlaylistStorageHelper.createPlaylist(context, name)
    }

    suspend fun rename(context: Context, id: String, newName: String): List<Playlist>? = withContext(Dispatchers.IO) {
        PlaylistStorageHelper.renamePlaylist(context, id, newName)
    }

    suspend fun delete(context: Context, id: String): List<Playlist>? = withContext(Dispatchers.IO) {
        PlaylistStorageHelper.deletePlaylist(context, id)
    }

    suspend fun clearTracks(context: Context, playlistId: String): List<Playlist>? = withContext(Dispatchers.IO) {
        PlaylistStorageHelper.clearPlaylistTracks(context, playlistId)
    }

    suspend fun togglePin(context: Context, playlistId: String): List<Playlist>? = withContext(Dispatchers.IO) {
        PlaylistStorageHelper.togglePinPlaylist(context, playlistId)
    }

    fun addTrackSync(context: Context, playlistId: String, trackPath: String): List<Playlist>? =
        PlaylistStorageHelper.addTrackToPlaylist(context, playlistId, trackPath)

    suspend fun addTracks(
        context: Context,
        playlistId: String,
        trackPaths: List<String>
    ): Pair<Int, List<Playlist>>? = withContext(Dispatchers.IO) {
        PlaylistStorageHelper.addTracksToPlaylist(context, playlistId, trackPaths)
    }

    suspend fun removeTracks(
        context: Context,
        playlistId: String,
        trackPaths: Set<String>
    ): List<Playlist>? = withContext(Dispatchers.IO) {
        var result: List<Playlist>? = null
        val current = PlaylistStorageHelper.loadAllPlaylists(context)
        val target = current.firstOrNull { it.id == playlistId } ?: return@withContext null
        val filtered = target.trackPaths.filter { it !in trackPaths }
        if (filtered.size == target.trackPaths.size) return@withContext current
        val updated = current.map { if (it.id == playlistId) it.copy(trackPaths = filtered) else it }
        if (PlaylistStorageHelper.saveAllPlaylists(context, updated)) {
            result = updated
        }
        result
    }

    fun removeTrackSync(context: Context, playlistId: String, trackPath: String): List<Playlist>? =
        PlaylistStorageHelper.removeTrackFromPlaylist(context, playlistId, trackPath)

    fun resolvePlaylistTracks(
        playlistTrackPaths: List<String>?,
        fallbackTrackPaths: List<String>,
        supportedFileMap: Map<String, File>
    ): List<File> {
        val paths = if (!playlistTrackPaths.isNullOrEmpty()) {
            playlistTrackPaths
        } else {
            fallbackTrackPaths
        }
        return paths.mapNotNull { path ->
            supportedFileMap[path] ?: File(path).takeIf { it.exists() && it.isFile }
        }
    }
}
