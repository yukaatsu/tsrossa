package com.yuka.musicplayer.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.components.nav.OtoTopSearchHeader
import java.io.File

@Composable
internal fun TopSelectionHeaderHost(
    modalState: AppModalStateHolder,
    viewState: ViewState,
    scannedLibraryItemsProvider: () -> List<ScannedMusicItem>,
    scannedItemsMapProvider: () -> Map<String, ScannedMusicItem> = { emptyMap() },
    playlistsProvider: () -> List<Playlist> = { emptyList() },
    hasUpdateAvailable: Boolean,
    modifier: Modifier = Modifier
) {
    val allSelectableSelected = modalState.visibleSelectablePaths.isNotEmpty() &&
        modalState.visibleSelectablePaths.all { it in modalState.selectedLibraryFilePaths }
    OtoTopSearchHeader(
        onActivateSearch = {
            modalState.clearLibrarySelection()
            modalState.isSearchPageOpen = true
        },
        onOpenDrawer = {
            modalState.clearLibrarySelection()
            modalState.showDrawer = true
        },
        hasUpdateAvailable = hasUpdateAvailable,
        isSelectionMode = modalState.isLibrarySelectionMode,
        selectedCount = modalState.selectedLibraryFilePaths.size,
        allSelected = allSelectableSelected,
        onCloseSelection = { modalState.clearLibrarySelection() },
        onToggleSelectAll = { modalState.toggleSelectAllVisible() },
        onBulkAddToPlaylist = {
            val scannedMap = scannedItemsMapProvider()
            val selectedFiles = if (scannedMap.isNotEmpty()) {
                modalState.selectedLibraryFilePaths.map { path -> scannedMap[path]?.file ?: File(path) }
            } else {
                scannedLibraryItemsProvider()
                    .filter { it.file.absolutePath in modalState.selectedLibraryFilePaths }
                    .map { it.file }
            }
            modalState.selectedTracksForPlaylist = selectedFiles
            modalState.trackToAddForPlaylist = null
            modalState.showSelectPlaylistDialog = true
        },
        onBulkDelete = {
            val detailPlaylistId = modalState.activeDetailPlaylistId
            if (viewState == ViewState.PLAYLIST && !detailPlaylistId.isNullOrEmpty()) {
                val targetPlaylist = playlistsProvider().firstOrNull { it.id == detailPlaylistId }
                val pathsToRemove = modalState.selectedLibraryFilePaths.toList()
                if (targetPlaylist != null && pathsToRemove.isNotEmpty()) {
                    val label = if (pathsToRemove.size == 1) {
                        val p = pathsToRemove.first()
                        val item = scannedItemsMapProvider()[p]
                        item?.displayTitle?.takeIf { it.isNotBlank() }
                            ?: item?.title?.takeIf { it.isNotBlank() }
                            ?: File(p).nameWithoutExtension.ifBlank { File(p).name }
                    } else {
                        "${pathsToRemove.size} songs"
                    }
                    modalState.pendingPlaylistTrackRemoval = PendingPlaylistTrackRemoval(
                        playlistId = targetPlaylist.id,
                        playlistName = targetPlaylist.name,
                        trackPaths = pathsToRemove,
                        displayLabel = label
                    )
                }
            } else {
                val scannedMap = scannedItemsMapProvider()
                val selectedFiles = if (scannedMap.isNotEmpty()) {
                    modalState.selectedLibraryFilePaths.map { path -> scannedMap[path]?.file ?: File(path) }
                } else {
                    scannedLibraryItemsProvider()
                        .filter { it.file.absolutePath in modalState.selectedLibraryFilePaths }
                        .map { it.file }
                }
                modalState.tracksToDelete = selectedFiles
            }
        },
        modifier = modifier
    )
}
