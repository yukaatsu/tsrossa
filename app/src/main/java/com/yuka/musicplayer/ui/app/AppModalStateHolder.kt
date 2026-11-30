package com.yuka.musicplayer.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.yuka.musicplayer.audio.PeqConfiguration
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.ui.views.settings.SettingsSubPage
import java.io.File

@Stable
class AppModalStateHolder(initialShowPermissionDialog: Boolean) {
    var showDrawer by mutableStateOf(false)
    var isSearchPageOpen by mutableStateOf(false)
    var pendingOpenPlaylistId by mutableStateOf<String?>(null)
    var activeDetailPlaylistId by mutableStateOf<String?>(null)
    var isLibrarySelectionMode by mutableStateOf(false)
    var selectedLibraryFilePaths by mutableStateOf(setOf<String>())
    var visibleSelectablePaths by mutableStateOf<List<String>>(emptyList())

    var showPermissionDialog by mutableStateOf(initialShowPermissionDialog)
    var showSystemLogs by mutableStateOf(false)
    var showHelpPanel by mutableStateOf(false)
    var showQueuePanel by mutableStateOf(false)
    var showSettingsModal by mutableStateOf(false)
    var settingsInitialSubPage by mutableStateOf(SettingsSubPage.ROOT)

    var showWarmupConfirmModal by mutableStateOf(false)
    var showWarmupHud by mutableStateOf(false)
    var warmupDacName by mutableStateOf("USB DAC")
    var isWarmingUpState by mutableStateOf(false)

    var showFolderPickerDialog by mutableStateOf(false)
    var showCreatePlaylistDialog by mutableStateOf(false)
    var playlistToRename by mutableStateOf<Playlist?>(null)
    var showSelectPlaylistDialog by mutableStateOf(false)
    var trackToAddForPlaylist by mutableStateOf<File?>(null)
    var selectedTracksForPlaylist by mutableStateOf<List<File>>(emptyList())

    var trackActionTarget by mutableStateOf<File?>(null)
    var trackOptionsOpenedFromNowPlaying by mutableStateOf(false)
    var initialMultiSelectFile by mutableStateOf<File?>(null)
    var trackDetailsTarget by mutableStateOf<File?>(null)
    var tracksToDelete by mutableStateOf<List<File>>(emptyList())

    var showPeqModal by mutableStateOf(false)
    var showSignalPathModal by mutableStateOf(false)
    var showVolumeModal by mutableStateOf(false)
    var pendingImportPeqEnableConfig by mutableStateOf<PeqConfiguration?>(null)

    fun clearLibrarySelection() {
        if (isLibrarySelectionMode || selectedLibraryFilePaths.isNotEmpty()) {
            isLibrarySelectionMode = false
            selectedLibraryFilePaths = emptySet()
        }
    }

    fun toggleSelectAllVisible() {
        val allSelected = visibleSelectablePaths.isNotEmpty() &&
            visibleSelectablePaths.all { it in selectedLibraryFilePaths }
        selectedLibraryFilePaths = if (allSelected) emptySet() else visibleSelectablePaths.toSet()
    }
}

@Composable
fun rememberAppModalStateHolder(initialShowPermissionDialog: Boolean): AppModalStateHolder {
    return remember { AppModalStateHolder(initialShowPermissionDialog) }
}
