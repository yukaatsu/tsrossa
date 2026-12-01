package com.yuka.musicplayer.ui.app

import android.content.Context
import android.hardware.usb.UsbManager
import androidx.compose.runtime.Composable
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.DacVolumeState
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.player.LibraryStateHolder
import com.yuka.musicplayer.player.PlaybackStateHolder
import com.yuka.musicplayer.ui.diagnostics.DacTelemetryState
import com.yuka.musicplayer.ui.dialogs.AppInfoAndOnboardingSheetsState
import com.yuka.musicplayer.ui.dialogs.AppModalActionHandler
import com.yuka.musicplayer.ui.dialogs.AudioDiagnosticsSheetsState
import com.yuka.musicplayer.ui.dialogs.TrackAndQueueSheetsState
import com.yuka.musicplayer.util.AppPermissionState
import java.io.File

internal data class AppSheetBundles(
    val diagnostics: AudioDiagnosticsSheetsState,
    val onboarding: AppInfoAndOnboardingSheetsState,
    val trackAndQueue: TrackAndQueueSheetsState
)

@Composable
internal fun buildAppSheetBundles(
    audioEngine: AudioEngine,
    usbManager: UsbManager,
    viewState: ViewState,
    navigateToTab: (ViewState) -> Unit,
    libraryState: LibraryStateHolder,
    playbackState: PlaybackStateHolder,
    dacConnection: DacConnectionStateHolder,
    dacVolume: DacVolumeState,
    telemetry: DacTelemetryState,
    settingsState: AppSettingsStateHolder,
    modalState: AppModalStateHolder,
    welcomeModalCycle: WelcomeModalCycleState,
    permState: AppPermissionState,
    modalActionHandler: AppModalActionHandler,
    externalActions: AppExternalActionsController,
    upcomingTracks: List<File>,
    queueRevealFractionProvider: (() -> Float)? = null,
    isQueueDragging: Boolean = false,
    triggerDacWarmupConfirm: () -> Unit
): AppSheetBundles {
    val diagnostics = AudioDiagnosticsSheetsState(
        viewState = viewState,
        audioEngine = audioEngine,
        usbManager = usbManager,
        isDacConnected = dacConnection.isDacConnected,
        isPlaying = playbackState.isPlaying,
        currentTrack = playbackState.currentTrack,
        telemetry = telemetry,
        dacIdentity = dacConnection.connectedDacIdentity,
        isHardwareVolumeActive = dacVolume.isHardwareVolumeActive,
        isHardwareVolumeSupported = dacVolume.isHardwareVolumeSupported,
        isHardwareVolumeEnabled = dacVolume.isHardwareVolumeEnabled,
        currentVolume = dacVolume.currentVolume,
        onVolumeChange = dacVolume.onVolumeChange,
        onToggleHardwareVolume = dacVolume.onToggleHardwareVolume,
        isPeqEnabled = settingsState.peqConfig.enabled,
        isCompressorEnabled = settingsState.compressorConfig.enabled,
        peqConfig = settingsState.peqConfig,
        userPeqPresets = settingsState.userPeqPresets,
        compressorConfig = settingsState.compressorConfig,
        usbBufferProfile = settingsState.usbBufferProfile,
        showSystemLogs = modalState.showSystemLogs,
        onDismissSystemLogs = { modalState.showSystemLogs = false },
        onOpenSystemLogs = { modalState.showSystemLogs = true },
        showSignalPathModal = modalState.showSignalPathModal,
        onDismissSignalPathModal = { modalState.showSignalPathModal = false },
        onOpenSignalPath = { modalState.showSignalPathModal = true },
        onTriggerDacWarmup = triggerDacWarmupConfirm,
        showVolumeModal = modalState.showVolumeModal,
        onDismissVolumeModal = { modalState.showVolumeModal = false },
        onOpenVolumeModal = { modalState.showVolumeModal = true }
    )

    val onboarding = AppInfoAndOnboardingSheetsState(
        showHelpPanel = modalState.showHelpPanel,
        onDismissHelpPanel = { modalState.showHelpPanel = false },
        showUpdatePanel = welcomeModalCycle.showUpdatePanel,
        onDismissUpdatePanel = welcomeModalCycle.onDismissUpdatePanel,
        showDonationModal = welcomeModalCycle.showDonationModal,
        onDismissDonationModal = welcomeModalCycle.onDismissDonationModal,
        showDiscordModal = welcomeModalCycle.showDiscordModal,
        onDismissDiscordModal = welcomeModalCycle.onDismissDiscordModal,
        showPermissionDialog = modalState.showPermissionDialog,
        onDismissPermissionDialog = {
            if (permState.isStorageGranted) {
                modalActionHandler.onCompletePermissions()
                if (!libraryState.isMusicDirectoryConfigured) {
                    modalState.showFolderPickerDialog = true
                }
            }
        },
        isNotificationGranted = permState.isNotificationGranted,
        isStorageGranted = permState.isStorageGranted,
        isAllFilesAccessGranted = permState.isAllFilesAccessGranted,
        isBatteryOptimizationIgnored = permState.isBatteryOptimizationIgnored,
        onRequestNotification = permState.requestNotificationPermission,
        onRequestStorage = permState.requestStoragePermission,
        onRequestBasicStorage = permState.requestStoragePermission,
        onRequestAllFilesAccess = permState.requestAllFilesAccessPermission,
        onRequestBatteryOptimization = permState.requestBatteryOptimizationPermission,
        onCompletePermissions = modalActionHandler::onCompletePermissions,
        updateCheckState = externalActions.updateCheckStateProvider(),
        downloadState = externalActions.downloadStateProvider(),
        onTriggerCheckUpdate = externalActions.triggerCheckUpdate,
        onTriggerDownloadAndInstall = externalActions.triggerDownloadAndInstall
    )

    val trackAndQueue = TrackAndQueueSheetsState(
        viewState = viewState,
        showQueuePanel = modalState.showQueuePanel,
        queueRevealFractionProvider = queueRevealFractionProvider,
        isQueueDragging = isQueueDragging,
        onDismissQueuePanel = { modalState.showQueuePanel = false },
        currentTrack = playbackState.currentTrack,
        priorityQueue = playbackState.priorityQueue,
        upcomingTracks = upcomingTracks,
        scannedItemsMap = libraryState.scannedItemsMap,
        onRemoveFromQueue = modalActionHandler::onRemoveFromQueue,
        onClearQueue = modalActionHandler::onClearQueue,
        onSelectQueueTrack = modalActionHandler::onSelectQueueTrack,
        trackActionTarget = modalState.trackActionTarget,
        onDismissTrackOptions = {
            modalState.trackActionTarget = null
            modalState.trackOptionsOpenedFromNowPlaying = false
        },
        playlistSet = libraryState.playlistSet,
        onPlayTrackAction = modalActionHandler::onPlayTrackAction,
        onPlayNextInQueue = modalActionHandler::onPlayNextInQueue,
        onAddToQueue = modalActionHandler::onAddToQueue,
        onOpenAddToPlaylist = { file ->
            modalState.trackActionTarget = null
            modalState.trackOptionsOpenedFromNowPlaying = false
            modalState.trackToAddForPlaylist = file
            modalState.selectedTracksForPlaylist = emptyList()
            modalState.showSelectPlaylistDialog = true
        },
        onSelectMultiple = { file ->
            modalState.trackActionTarget = null
            modalState.trackOptionsOpenedFromNowPlaying = false
            modalState.enterLibrarySelectionWith(file.absolutePath)
        },
        onShowDetails = { file ->
            modalState.trackActionTarget = null
            modalState.trackOptionsOpenedFromNowPlaying = false
            modalState.trackDetailsTarget = file
        },
        onDeleteTrack = { file ->
            modalState.trackActionTarget = null
            modalState.trackOptionsOpenedFromNowPlaying = false
            modalState.tracksToDelete = listOf(file)
        },
        openedFromNowPlaying = modalState.trackOptionsOpenedFromNowPlaying,
        activePlaylistId = if (viewState == ViewState.PLAYLIST && !modalState.isSearchPageOpen && modalState.activeBrowseOverlay == null) {
            modalState.activeDetailPlaylistId
        } else null,
        isSearchOpen = modalState.isSearchPageOpen,
        isBrowseOverlayOpen = modalState.activeBrowseOverlay != null,
        onRemoveFromPlaylist = { playlistId, path ->
            modalState.trackActionTarget = null
            modalState.trackOptionsOpenedFromNowPlaying = false
            val pl = libraryState.allPlaylists.firstOrNull { it.id == playlistId }
            val item = libraryState.scannedItemsMap[path]
            val label = item?.displayTitle?.takeIf { it.isNotBlank() }
                ?: item?.title?.takeIf { it.isNotBlank() }
                ?: File(path).nameWithoutExtension.ifBlank { File(path).name }
            modalState.pendingPlaylistTrackRemoval = PendingPlaylistTrackRemoval(
                playlistId = playlistId,
                playlistName = pl?.name ?: "Playlist",
                trackPaths = listOf(path),
                displayLabel = label
            )
        },
        trackDetailsTarget = modalState.trackDetailsTarget,
        onDismissTrackDetails = { modalState.trackDetailsTarget = null },
        onOpenSignalPath = { modalState.showSignalPathModal = true },
        onOpenSystemLogs = { modalState.showSystemLogs = true },
        tracksToDelete = modalState.tracksToDelete,
        onDismissConfirmDelete = { modalState.tracksToDelete = emptyList() },
        onConfirmDeleteTracks = externalActions.requestConfirmDeleteTracks
    )

    return AppSheetBundles(diagnostics = diagnostics, onboarding = onboarding, trackAndQueue = trackAndQueue)
}
