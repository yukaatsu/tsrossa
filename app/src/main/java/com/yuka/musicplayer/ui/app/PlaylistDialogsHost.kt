package com.yuka.musicplayer.ui.app

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.data.library.PlaylistRepository
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.player.LibraryStateHolder
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.OtoDialogScaffold
import com.yuka.musicplayer.ui.components.glyphs.GlyphDelete
import com.yuka.musicplayer.ui.dialogs.AppModalActionHandler
import com.yuka.musicplayer.ui.dialogs.CreatePlaylistDialog
import com.yuka.musicplayer.ui.dialogs.RenamePlaylistDialog
import com.yuka.musicplayer.ui.dialogs.SelectPlaylistDialog
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal fun resolvePendingPlaylistTrackPaths(
    selectedTracks: List<File>,
    singleTrack: File?
): List<String> {
    val files = when {
        selectedTracks.isNotEmpty() -> selectedTracks
        singleTrack != null -> listOf(singleTrack)
        else -> emptyList()
    }
    return files.map { it.absolutePath }.distinct()
}

@Composable
internal fun PlaylistDialogsHost(
    context: Context,
    libraryState: LibraryStateHolder,
    modalActionHandler: AppModalActionHandler,
    showCreatePlaylistDialog: Boolean,
    onDismissCreatePlaylistDialog: () -> Unit,
    onOpenCreatePlaylistDialog: () -> Unit,
    playlistToRename: Playlist?,
    onDismissRenamePlaylist: () -> Unit,
    playlistToClear: Playlist? = null,
    onDismissClearPlaylist: () -> Unit = {},
    onConfirmClearPlaylist: (String) -> Unit = {},
    pendingPlaylistTrackRemoval: PendingPlaylistTrackRemoval? = null,
    onDismissRemovePlaylistTracks: () -> Unit = {},
    onConfirmRemovePlaylistTracks: (PendingPlaylistTrackRemoval) -> Unit = {},
    playlistToDeleteConfirm: Playlist? = null,
    onDismissDeletePlaylistConfirm: () -> Unit = {},
    onConfirmDeletePlaylist: (Playlist) -> Unit = {},
    onClearMultiSelection: () -> Unit = {},
    showSelectPlaylistDialog: Boolean,
    onDismissSelectPlaylistDialog: () -> Unit,
    trackToAddForPlaylist: File?,
    onTrackToAddForPlaylistChange: (File?) -> Unit,
    selectedTracksForPlaylist: List<File>,
    onSelectedTracksForPlaylistChange: (List<File>) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val clearPendingPlaylistTargets = {
        onTrackToAddForPlaylistChange(null)
        onSelectedTracksForPlaylistChange(emptyList())
    }

    CreatePlaylistDialog(
        visible = showCreatePlaylistDialog,
        onDismissRequest = {
            onDismissCreatePlaylistDialog()
            clearPendingPlaylistTargets()
        },
        onConfirmCreate = { name ->
            val pendingPaths = resolvePendingPlaylistTrackPaths(
                selectedTracks = selectedTracksForPlaylist,
                singleTrack = trackToAddForPlaylist
            )
            onDismissCreatePlaylistDialog()
            clearPendingPlaylistTargets()
            coroutineScope.launch(Dispatchers.IO) {
                val (created, createdList) = PlaylistRepository.create(context, name)
                val addResult = if (pendingPaths.isNotEmpty()) {
                    PlaylistRepository.addTracks(context, created.id, pendingPaths)
                } else {
                    null
                }
                val finalPlaylists = addResult?.second ?: createdList
                val addedCount = addResult?.first ?: 0
                withContext(Dispatchers.Main) {
                    libraryState.allPlaylists = finalPlaylists
                    libraryState.selectedPlaylistId = created.id
                    if (pendingPaths.isNotEmpty()) {
                        onClearMultiSelection()
                    }
                    val message = if (addedCount > 0) {
                        val unit = if (addedCount == 1) "track" else "tracks"
                        "Playlist '${created.name}' created ($addedCount $unit added)"
                    } else {
                        "Playlist '${created.name}' created"
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    RenamePlaylistDialog(
        visible = playlistToRename != null,
        currentName = playlistToRename?.name ?: "",
        onDismissRequest = onDismissRenamePlaylist,
        onConfirmRename = { newName ->
            val target = playlistToRename
            onDismissRenamePlaylist()
            if (target != null) {
                coroutineScope.launch(Dispatchers.IO) {
                    val updated = PlaylistRepository.rename(context, target.id, newName)
                    if (updated != null) {
                        withContext(Dispatchers.Main) {
                            libraryState.allPlaylists = updated
                            Toast.makeText(context, "Playlist renamed to '$newName'", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    )

    SelectPlaylistDialog(
        visible = showSelectPlaylistDialog,
        targetTrack = trackToAddForPlaylist,
        targetTracks = selectedTracksForPlaylist,
        playlists = libraryState.allPlaylists,
        onDismissRequest = {
            onDismissSelectPlaylistDialog()
            clearPendingPlaylistTargets()
        },
        onSelectPlaylist = { playlist ->
            onDismissSelectPlaylistDialog()
            val singleTrack = if (selectedTracksForPlaylist.isEmpty()) trackToAddForPlaylist else null
            if (singleTrack != null && playlist.trackPaths.contains(singleTrack.absolutePath)) {
                modalActionHandler.onRemoveFromPlaylist(playlist.id, singleTrack.absolutePath)
            } else {
                val pathsToAdd = resolvePendingPlaylistTrackPaths(
                    selectedTracks = selectedTracksForPlaylist,
                    singleTrack = trackToAddForPlaylist
                )

                if (pathsToAdd.isNotEmpty()) {
                    modalActionHandler.onAddTracksToPlaylist(
                        playlistId = playlist.id,
                        playlistName = playlist.name,
                        pathsToAdd = pathsToAdd,
                        onComplete = { onClearMultiSelection() }
                    )
                }
            }
            clearPendingPlaylistTargets()
        },
        onCreateNewPlaylist = {
            onDismissSelectPlaylistDialog()
            onOpenCreatePlaylistDialog()
        }
    )

    var retainedClearTarget by remember { mutableStateOf<Playlist?>(null) }
    if (playlistToClear != null) {
        retainedClearTarget = playlistToClear
    }
    val activeClearTarget = playlistToClear ?: retainedClearTarget
    CyberBottomSheet(
        visible = playlistToClear != null,
        onDismissRequest = onDismissClearPlaylist,
        maxWidth = 420.dp,
        wrapHeight = true
    ) {
        if (activeClearTarget != null) {
            val songCount = activeClearTarget.trackPaths.size
            OtoDialogScaffold(
                title = "Clear Playlist",
                description = "Remove all $songCount ${if (songCount == 1) "song" else "songs"} from '${activeClearTarget.name}'? Audio files on your device will not be deleted.",
                icon = { GlyphDelete(color = Color(0xFFFF5252), modifier = Modifier.size(22.dp)) },
                negativeText = "Cancel",
                onNegative = onDismissClearPlaylist,
                positiveText = "Clear",
                positiveDestructive = true,
                onPositive = {
                    onDismissClearPlaylist()
                    onConfirmClearPlaylist(activeClearTarget.id)
                }
            ) {
                Text(
                    text = "Only playlist entries are removed; your local audio files remain untouched.",
                    color = m3OnSurfaceVariant(),
                    fontSize = 12.5.sp,
                    fontFamily = ModernSansFont,
                    lineHeight = 18.sp
                )
            }
        }
    }

    var retainedRemovalTarget by remember { mutableStateOf<PendingPlaylistTrackRemoval?>(null) }
    if (pendingPlaylistTrackRemoval != null) {
        retainedRemovalTarget = pendingPlaylistTrackRemoval
    }
    val activeRemovalTarget = pendingPlaylistTrackRemoval ?: retainedRemovalTarget
    CyberBottomSheet(
        visible = pendingPlaylistTrackRemoval != null,
        onDismissRequest = onDismissRemovePlaylistTracks,
        maxWidth = 420.dp,
        wrapHeight = true
    ) {
        if (activeRemovalTarget != null) {
            val isBulk = activeRemovalTarget.trackPaths.size > 1
            OtoDialogScaffold(
                title = if (isBulk) "Remove ${activeRemovalTarget.trackPaths.size} Songs" else "Remove from Playlist",
                description = "Remove '${activeRemovalTarget.displayLabel}' from '${activeRemovalTarget.playlistName}'? Audio files on your device will not be deleted.",
                icon = { GlyphDelete(color = Color(0xFFFF5252), modifier = Modifier.size(22.dp)) },
                negativeText = "Cancel",
                onNegative = onDismissRemovePlaylistTracks,
                positiveText = "Remove",
                positiveDestructive = true,
                onPositive = {
                    onDismissRemovePlaylistTracks()
                    onConfirmRemovePlaylistTracks(activeRemovalTarget)
                }
            ) {
                Text(
                    text = "The audio files on your storage will not be deleted.",
                    color = m3OnSurfaceVariant(),
                    fontSize = 12.5.sp,
                    fontFamily = ModernSansFont,
                    lineHeight = 18.sp
                )
            }
        }
    }

    var retainedDeletePlaylist by remember { mutableStateOf<Playlist?>(null) }
    if (playlistToDeleteConfirm != null) {
        retainedDeletePlaylist = playlistToDeleteConfirm
    }
    val activeDeletePlaylist = playlistToDeleteConfirm ?: retainedDeletePlaylist
    CyberBottomSheet(
        visible = playlistToDeleteConfirm != null,
        onDismissRequest = onDismissDeletePlaylistConfirm,
        maxWidth = 420.dp,
        wrapHeight = true
    ) {
        if (activeDeletePlaylist != null) {
            OtoDialogScaffold(
                title = "Delete Playlist",
                description = "Delete '${activeDeletePlaylist.name}' permanently? Songs inside remain stored on your device.",
                icon = { GlyphDelete(color = Color(0xFFFF5252), modifier = Modifier.size(22.dp)) },
                negativeText = "Cancel",
                onNegative = onDismissDeletePlaylistConfirm,
                positiveText = "Delete",
                positiveDestructive = true,
                onPositive = {
                    onDismissDeletePlaylistConfirm()
                    onConfirmDeletePlaylist(activeDeletePlaylist)
                }
            ) {
                Text(
                    text = "Your music files on device storage will not be affected.",
                    color = m3OnSurfaceVariant(),
                    fontSize = 12.5.sp,
                    fontFamily = ModernSansFont,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
