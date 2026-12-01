package com.yuka.musicplayer.ui.dialogs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import java.io.File
import com.yuka.musicplayer.ui.dialogs.queue.QueuePanel

@Immutable
data class TrackAndQueueSheetsState(
    val viewState: ViewState,
    val showQueuePanel: Boolean,
    val queueRevealFractionProvider: (() -> Float)? = null,
    val isQueueDragging: Boolean = false,
    val onDismissQueuePanel: () -> Unit,
    val currentTrack: TrackInfo?,
    val priorityQueue: List<File>,
    val upcomingTracks: List<File>,
    val scannedItemsMap: Map<String, ScannedMusicItem> = emptyMap(),
    val onRemoveFromQueue: (Int) -> Unit,
    val onClearQueue: () -> Unit,
    val onSelectQueueTrack: (File) -> Unit,
    val trackActionTarget: File?,
    val onDismissTrackOptions: () -> Unit,
    val playlistSet: Set<String>,
    val onPlayTrackAction: (File, PlaybackSource) -> Unit,
    val onPlayNextInQueue: (File) -> Unit,
    val onAddToQueue: (File) -> Unit,
    val onOpenAddToPlaylist: (File) -> Unit,
    val onSelectMultiple: (File) -> Unit,
    val onShowDetails: (File) -> Unit,
    val onDeleteTrack: (File) -> Unit,
    val openedFromNowPlaying: Boolean = false,
    val activePlaylistId: String? = null,
    val isSearchOpen: Boolean = false,
    val isBrowseOverlayOpen: Boolean = false,
    val onRemoveFromPlaylist: ((String, String) -> Unit)? = null,
    val trackDetailsTarget: File?,
    val onDismissTrackDetails: () -> Unit,
    val onOpenSignalPath: () -> Unit,
    val onOpenSystemLogs: () -> Unit,
    val tracksToDelete: List<File>,
    val onDismissConfirmDelete: () -> Unit,
    val onConfirmDeleteTracks: (List<File>) -> Unit
)

@Composable
internal fun TrackAndQueueSheetsHost(state: TrackAndQueueSheetsState) {
    CyberBottomSheet(
        visible = state.showQueuePanel,
        onDismissRequest = state.onDismissQueuePanel,
        maxHeightFraction = 0.84f,
        externalRevealProgressProvider = state.queueRevealFractionProvider,
        isExternallyDragging = state.isQueueDragging
    ) {
        QueuePanel(
            currentTrack = state.currentTrack,
            priorityQueue = state.priorityQueue,
            upcomingTracks = state.upcomingTracks,
            onRemoveFromQueue = state.onRemoveFromQueue,
            onClearQueue = state.onClearQueue,
            onSelectTrack = state.onSelectQueueTrack,
            scannedItemsMap = state.scannedItemsMap
        )
    }

    TrackOptionsBottomSheet(
        target = state.trackActionTarget,
        scannedItem = state.trackActionTarget?.let { state.scannedItemsMap[it.absolutePath] },
        onDismissRequest = state.onDismissTrackOptions,
        playlistSet = state.playlistSet,
        viewState = state.viewState,
        onPlayTrack = state.onPlayTrackAction,
        onPlayNextInQueue = state.onPlayNextInQueue,
        onAddToQueue = state.onAddToQueue,
        onOpenAddToPlaylist = state.onOpenAddToPlaylist,
        onShowDetails = state.onShowDetails,
        onDeleteTrack = state.onDeleteTrack,
        onSelectMultiple = state.onSelectMultiple,
        openedFromNowPlaying = state.openedFromNowPlaying,
        activePlaylistId = state.activePlaylistId,
        isSearchOpen = state.isSearchOpen,
        isBrowseOverlayOpen = state.isBrowseOverlayOpen,
        onRemoveFromPlaylist = state.onRemoveFromPlaylist
    )

    TrackDetailsModalSheet(
        target = state.trackDetailsTarget,
        scannedItem = state.trackDetailsTarget?.let { state.scannedItemsMap[it.absolutePath] },
        onDismissRequest = state.onDismissTrackDetails,
        onOpenSignalPath = state.onOpenSignalPath,
        onOpenSystemLogs = state.onOpenSystemLogs
    )

    ConfirmDeleteDialog(
        visible = state.tracksToDelete.isNotEmpty(),
        tracksToDelete = state.tracksToDelete,
        onDismissRequest = state.onDismissConfirmDelete,
        onConfirmDelete = state.onConfirmDeleteTracks
    )
}
