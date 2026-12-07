package com.yuka.musicplayer.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.player.QuickMixResult
import com.yuka.musicplayer.ui.views.settings.SettingsSubPage
import java.io.File

@Stable
sealed interface LibraryBrowseDestination {
    data object ArtistsRoot : LibraryBrowseDestination
    data class ArtistDetail(
        val artistKey: String,
        val returnTo: LibraryBrowseDestination? = null
    ) : LibraryBrowseDestination
    data object AlbumsRoot : LibraryBrowseDestination
    data class AlbumDetail(
        val albumKey: String,
        val returnTo: LibraryBrowseDestination? = null
    ) : LibraryBrowseDestination
    data object SongsRoot : LibraryBrowseDestination
    data object FoldersRoot : LibraryBrowseDestination
    data object PlaylistsRoot : LibraryBrowseDestination
}

internal fun resolveBrowseBackDestination(
    current: LibraryBrowseDestination?
): LibraryBrowseDestination? = when (current) {
    is LibraryBrowseDestination.ArtistDetail -> current.returnTo
    is LibraryBrowseDestination.AlbumDetail -> current.returnTo
    LibraryBrowseDestination.ArtistsRoot,
    LibraryBrowseDestination.AlbumsRoot,
    LibraryBrowseDestination.SongsRoot,
    LibraryBrowseDestination.FoldersRoot,
    LibraryBrowseDestination.PlaylistsRoot,
    null -> null
}

/**
 * Retains the last active overlay destination while AnimatedVisibility runs its exit
 * transition so closing direct AlbumDetail/ArtistDetail overlays never flashes the full root grid.
 */
internal fun resolveRenderedBrowseDestination(
    isOverlayVisible: Boolean,
    liveDestination: LibraryBrowseDestination?,
    retainedDestination: LibraryBrowseDestination?
): LibraryBrowseDestination? = if (isOverlayVisible) liveDestination else retainedDestination

internal enum class PlaylistBackAction {
    RETURN_TO_ORIGIN,
    BACK_TO_OVERVIEW
}

internal fun resolvePlaylistDetailBackAction(returnToOrigin: Boolean): PlaylistBackAction =
    if (returnToOrigin) PlaylistBackAction.RETURN_TO_ORIGIN else PlaylistBackAction.BACK_TO_OVERVIEW

@Stable
data class PendingPlaylistTrackRemoval(
    val playlistId: String,
    val playlistName: String,
    val trackPaths: List<String>,
    val displayLabel: String
)

@Stable
class AppModalStateHolder(initialShowPermissionDialog: Boolean) {
    var showDrawer by mutableStateOf(false)
    var isSearchPageOpen by mutableStateOf(false)
    var activeBrowseOverlay by mutableStateOf<LibraryBrowseDestination?>(null)
    var embeddedArtistDetailKey by mutableStateOf<String?>(null)
    var embeddedAlbumDetailKey by mutableStateOf<String?>(null)
    var pendingOpenPlaylistId by mutableStateOf<String?>(null)
    var activeDetailPlaylistId by mutableStateOf<String?>(null)
    var playlistDetailReturnToOrigin by mutableStateOf(false)
    var playlistTabReselectNonce by mutableIntStateOf(0)
    var isLibrarySelectionMode by mutableStateOf(false)
    var selectedLibraryFilePaths by mutableStateOf(setOf<String>())
    var visibleSelectablePaths by mutableStateOf<List<String>>(emptyList())

    var showPermissionDialog by mutableStateOf(initialShowPermissionDialog)
    var showSystemLogs by mutableStateOf(false)
    var showHelpPanel by mutableStateOf(false)
    var showQueuePanel by mutableStateOf(false)
    var isNowPlayingLyricsVisible by mutableStateOf(false)
    var showSettingsModal by mutableStateOf(false)
    var showStatisticsModal by mutableStateOf(false)
    var settingsInitialSubPage by mutableStateOf(SettingsSubPage.ROOT)

    var showWarmupConfirmModal by mutableStateOf(false)
    var showWarmupHud by mutableStateOf(false)
    var warmupDacName by mutableStateOf("USB DAC")
    var isWarmingUpState by mutableStateOf(false)

    var showFolderPickerDialog by mutableStateOf(false)
    var showCreatePlaylistDialog by mutableStateOf(false)
    var playlistToRename by mutableStateOf<Playlist?>(null)
    var playlistToClear by mutableStateOf<Playlist?>(null)
    var playlistToDeleteConfirm by mutableStateOf<Playlist?>(null)
    var pendingPlaylistTrackRemoval by mutableStateOf<PendingPlaylistTrackRemoval?>(null)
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
    var showQuickMixSheet by mutableStateOf(false)
    var activeQuickMix by mutableStateOf<QuickMixResult?>(null)
    var quickMixSeedCounter by mutableIntStateOf(0)

    fun clearLibrarySelection() {
        if (isLibrarySelectionMode || selectedLibraryFilePaths.isNotEmpty()) {
            isLibrarySelectionMode = false
            selectedLibraryFilePaths = emptySet()
        }
    }

    fun enterLibrarySelectionWith(filePath: String) {
        if (filePath.isBlank()) return
        isLibrarySelectionMode = true
        selectedLibraryFilePaths = setOf(filePath)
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
