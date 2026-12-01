package com.yuka.musicplayer.ui.dialogs

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.model.PlaybackSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Controller/handler for all modal actions (Queue manipulation, Playlist operations, Track Context actions, Permissions).
 */
class AppModalActionHandler(
    private val context: Context,
    private val coroutineScope: CoroutineScope,
    private val sharedPref: SharedPreferences,
    private val getPriorityQueue: () -> List<File>,
    private val setPriorityQueue: (List<File>) -> Unit,
    private val getAllPlaylists: () -> List<com.yuka.musicplayer.model.Playlist>,
    private val setAllPlaylists: (List<com.yuka.musicplayer.model.Playlist>) -> Unit,
    private val getSelectedPlaylistId: () -> String,
    private val setSelectedPlaylistId: (String) -> Unit,
    private val getPlaylistPaths: () -> List<String>,
    private val getCurrentPlaybackSourceStr: () -> String,
    private val getActivePlayingPlaylistId: () -> String? = { null },
    private val isShuffleEnabled: () -> Boolean,
    private val getShuffledList: () -> List<File>,
    private val setShuffledList: (List<File>) -> Unit,
    private val syncPreparedNextTrack: () -> Unit,
    private val playTrack: (
        file: File,
        isAutoAdvance: Boolean,
        recordHistory: Boolean,
        source: PlaybackSource?,
        playlistId: String?,
        targetSource: PlaybackSource?,
        initialSeekSeconds: Double,
        fromPriorityQueue: Boolean,
        expandNowPlaying: Boolean,
        queueContextFiles: List<File>?,
        shuffleOverride: Boolean?
    ) -> Unit,
    private val onDismissPermissionDialog: () -> Unit,
    private val onDismissQueuePanel: () -> Unit,
    private val onDismissTrackOptions: () -> Unit,
    private val onShowSelectPlaylistDialog: (File) -> Unit
) {

    fun onCompletePermissions() {
        sharedPref.edit().putBoolean("completed_permission_onboarding", true).apply()
        onDismissPermissionDialog()
    }

    fun onRemoveFromQueue(idx: Int) {
        val currentQueue = getPriorityQueue()
        if (idx in currentQueue.indices) {
            val updated = currentQueue.filterIndexed { i, _ -> i != idx }
            setPriorityQueue(updated)
            AudioPlayerManager.priorityQueue = updated
            syncPreparedNextTrack()
        }
    }

    fun onClearQueue() {
        setPriorityQueue(emptyList())
        AudioPlayerManager.priorityQueue = emptyList()
        syncPreparedNextTrack()
    }

    fun onSelectQueueTrack(file: File) {
        onDismissQueuePanel()
        val currentQueue = getPriorityQueue()
        val wasInQueue = currentQueue.any { it.absolutePath == file.absolutePath }
        if (wasInQueue) {
            val updated = currentQueue.filter { it.absolutePath != file.absolutePath }
            setPriorityQueue(updated)
            AudioPlayerManager.priorityQueue = updated
        }
        val activeSource = runCatching {
            PlaybackSource.valueOf(getCurrentPlaybackSourceStr())
        }.getOrDefault(PlaybackSource.LIBRARY)
        val activePlaylistId = if (activeSource == PlaybackSource.PLAYLIST) {
            getActivePlayingPlaylistId()?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        playTrack(file, false, true, activeSource, activePlaylistId, activeSource, -1.0, wasInQueue, true, null, null)
    }

    fun onPlayTrackAction(target: File, targetSource: PlaybackSource) {
        onDismissTrackOptions()
        val playlistId = if (targetSource == PlaybackSource.PLAYLIST) {
            getSelectedPlaylistId().takeIf { it.isNotBlank() }
        } else {
            null
        }
        playTrack(target, false, true, targetSource, playlistId, targetSource, -1.0, false, true, null, null)
    }

    fun onPlayNextInQueue(target: File) {
        val updated = listOf(target) + getPriorityQueue()
        setPriorityQueue(updated)
        AudioPlayerManager.priorityQueue = updated
        syncPreparedNextTrack()
        Toast.makeText(context, "Added as next track", Toast.LENGTH_SHORT).show()
    }

    fun onAddToQueue(target: File) {
        val updated = getPriorityQueue() + target
        setPriorityQueue(updated)
        AudioPlayerManager.priorityQueue = updated
        syncPreparedNextTrack()
        Toast.makeText(context, "Added to queue (#${updated.size})", Toast.LENGTH_SHORT).show()
    }

    fun onOpenAddToPlaylist(target: File) {
        onDismissTrackOptions()
        onShowSelectPlaylistDialog(target)
    }

    fun onAddToPlaylist(playlistId: String, pathToAdd: String) {
        coroutineScope.launch(Dispatchers.IO) {
            val updated = com.yuka.musicplayer.data.library.PlaylistRepository.addTrackSync(context, playlistId, pathToAdd)
            if (updated != null) {
                withContext(Dispatchers.Main) {
                    setAllPlaylists(updated)
                    Toast.makeText(context, "Added to playlist", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun onAddTracksToPlaylist(
        playlistId: String,
        playlistName: String,
        pathsToAdd: List<String>,
        onComplete: () -> Unit = {}
    ) {
        if (pathsToAdd.isEmpty()) {
            onComplete()
            return
        }
        coroutineScope.launch(Dispatchers.IO) {
            val result = com.yuka.musicplayer.data.library.PlaylistRepository.addTracks(
                context = context,
                playlistId = playlistId,
                trackPaths = pathsToAdd
            )
            withContext(Dispatchers.Main) {
                if (result != null) {
                    val (addedCount, updated) = result
                    setAllPlaylists(updated)
                    val msg = if (addedCount > 0) {
                        "$addedCount ${if (addedCount == 1) "track" else "tracks"} added to '$playlistName'"
                    } else {
                        "Already in '$playlistName'"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
                onComplete()
            }
        }
    }

    fun onRemoveFromPlaylist(playlistId: String, pathToRemove: String) {
        onRemoveTracksFromPlaylist(playlistId, setOf(pathToRemove))
    }

    fun onRemoveTracksFromPlaylist(
        playlistId: String,
        pathsToRemove: Set<String>,
        onComplete: () -> Unit = {}
    ) {
        if (pathsToRemove.isEmpty()) {
            onComplete()
            return
        }
        coroutineScope.launch(Dispatchers.IO) {
            val updated = com.yuka.musicplayer.data.library.PlaylistRepository.removeTracks(
                context = context,
                playlistId = playlistId,
                trackPaths = pathsToRemove
            )
            withContext(Dispatchers.Main) {
                if (updated != null) {
                    setAllPlaylists(updated)
                    if (getCurrentPlaybackSourceStr() == PlaybackSource.PLAYLIST.name &&
                        AudioPlayerManager.activePlayingPlaylistId == playlistId
                    ) {
                        if (isShuffleEnabled()) {
                            setShuffledList(getShuffledList().filter { it.absolutePath !in pathsToRemove })
                        }
                        syncPreparedNextTrack()
                    }
                    val count = pathsToRemove.size
                    val msg = if (count == 1) "Removed from playlist" else "Removed $count tracks from playlist"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
                onComplete()
            }
        }
    }
}
