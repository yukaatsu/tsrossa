package com.yuka.musicplayer.ui.dialogs

import android.content.Context
import android.hardware.usb.UsbManager
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.BuildConfig
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.audio.PeqConfiguration
import com.yuka.musicplayer.audio.UserPeqPreset
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.RefusedTrackEntry
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.diagnostics.SystemLogsPanel
import com.yuka.musicplayer.update.AppUpdateManager
import com.yuka.musicplayer.update.DownloadState
import com.yuka.musicplayer.update.ReleaseInfo
import com.yuka.musicplayer.update.UpdateCheckState
import java.io.File

/**
 * Host component managing all modal bottom sheet panels in KewApp:
 * 1. System Logs
 * 2. User Guide / Help
 * 3. App Updates
 * 4. Permission Setup Onboarding
 * 5. Priority Queue & Upcoming
 * 6. Track Context Options
 */
@Composable
fun AppModalSheetsHost(
    context: Context,
    viewState: ViewState,
    audioEngine: AudioEngine,
    usbManager: UsbManager,
    isDacConnected: Boolean,
    isPlaying: Boolean,
    telemetry: com.yuka.musicplayer.ui.diagnostics.DacTelemetryState,
    dacIdentity: com.yuka.musicplayer.ui.diagnostics.ConnectedDacIdentity = com.yuka.musicplayer.ui.diagnostics.ConnectedDacIdentity(),
    isHardwareVolumeActive: Boolean = false,
    isHardwareVolumeSupported: Boolean = false,
    isHardwareVolumeEnabled: Boolean = false,
    currentVolume: Float = 1.0f,
    onVolumeChange: (Float) -> Unit = {},
    onToggleHardwareVolume: ((Boolean) -> Unit)? = null,
    isPeqEnabled: Boolean = false,
    isCompressorEnabled: Boolean = false,
    peqConfig: PeqConfiguration = PeqConfiguration(),
    userPeqPresets: List<UserPeqPreset> = emptyList(),
    compressorConfig: CompressorConfig = CompressorConfig(),
    usbBufferProfile: Int = 1,
    // Dialog visibility states
    showSystemLogs: Boolean,
    onDismissSystemLogs: () -> Unit,
    onOpenSystemLogs: () -> Unit = {},
    showSignalPathModal: Boolean = false,
    onDismissSignalPathModal: () -> Unit = {},
    onOpenSignalPath: () -> Unit = {},
    onTriggerDacWarmup: () -> Unit = {},
    showVolumeModal: Boolean = false,
    onDismissVolumeModal: () -> Unit = {},
    onOpenVolumeModal: () -> Unit = {},
    showHelpPanel: Boolean,
    onDismissHelpPanel: () -> Unit,
    showUpdatePanel: Boolean,
    onDismissUpdatePanel: () -> Unit,
    showDonationModal: Boolean = false,
    onDismissDonationModal: () -> Unit = {},
    showDiscordModal: Boolean = false,
    onDismissDiscordModal: () -> Unit = {},
    showPermissionDialog: Boolean,
    onDismissPermissionDialog: () -> Unit,
    isNotificationGranted: Boolean,
    isStorageGranted: Boolean,
    isAllFilesAccessGranted: Boolean = false,
    isBatteryOptimizationIgnored: Boolean = true,
    onRequestNotification: () -> Unit,
    onRequestStorage: () -> Unit,
    onRequestBasicStorage: () -> Unit = onRequestStorage,
    onRequestAllFilesAccess: () -> Unit = {},
    onRequestBatteryOptimization: () -> Unit = {},
    onCompletePermissions: () -> Unit,
    // Update states
    updateCheckState: UpdateCheckState,
    downloadState: DownloadState,
    onTriggerCheckUpdate: () -> Unit,
    onTriggerDownloadAndInstall: (ReleaseInfo) -> Unit,
    // Queue states
    showQueuePanel: Boolean,
    onDismissQueuePanel: () -> Unit,
    currentTrack: TrackInfo?,
    priorityQueue: List<File>,
    upcomingTracks: List<File>,
    onRemoveFromQueue: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSelectQueueTrack: (File) -> Unit,
    // Track options
    trackActionTarget: File?,
    onDismissTrackOptions: () -> Unit,
    playlistSet: Set<String>,
    onPlayTrackAction: (File, PlaybackSource) -> Unit,
    onPlayNextInQueue: (File) -> Unit,
    onAddToQueue: (File) -> Unit,
    onOpenAddToPlaylist: (File) -> Unit,
    onShowDetails: (File) -> Unit = {},
    onDeleteTrack: (File) -> Unit = {},
    onSelectMultiple: ((File) -> Unit)? = null,
    openedFromNowPlaying: Boolean = false,
    activePlaylistId: String? = null,
    onRemoveFromPlaylist: ((String, String) -> Unit)? = null,
    // Track Details Modal
    trackDetailsTarget: File? = null,
    onDismissTrackDetails: () -> Unit = {},
    // Confirm Delete Dialog
    tracksToDelete: List<File> = emptyList(),
    onDismissConfirmDelete: () -> Unit = {},
    onConfirmDeleteTracks: (List<File>) -> Unit = {},
    scannedItemsMap: Map<String, ScannedMusicItem> = emptyMap()
) {
    // 1. System Logs Panel
    CyberBottomSheet(
        visible = showSystemLogs,
        onDismissRequest = onDismissSystemLogs,
        maxHeightFraction = 0.84f
    ) {
        SystemLogsPanel(
            audioEngine = audioEngine,
            viewState = viewState,
            context = context,
            usbManager = usbManager,
            isDeviceWedged = telemetry.isDeviceWedged,
            isDacConnected = isDacConnected,
            isPlaying = isPlaying,
            sourceSampleRate = telemetry.sourceSampleRate,
            sourceBitDepth = telemetry.sourceBitDepth,
            outputSampleRate = telemetry.outputSampleRate,
            outputBitDepth = telemetry.outputBitDepth,
            uacVersion = telemetry.uacVersion,
            claimedInterfaces = telemetry.claimedInterfaces,
            isSampleRateUnverified = telemetry.isSampleRateUnverified,
            negotiatedSampleRate = telemetry.negotiatedSampleRate,
            recentErrorCount = telemetry.recentErrorCount,
            supportedSampleRates = telemetry.supportedSampleRates,
            supportedBitDepths = telemetry.supportedBitDepths,
            refusedTrackHistory = telemetry.refusedTrackHistory,
            isHardwareVolumeActive = isHardwareVolumeActive,
            isPeqEnabled = isPeqEnabled,
            isCompressorEnabled = isCompressorEnabled,
            isBitPerfectDirectPass = telemetry.isBitPerfectDirectPass,
            isGaplessReady = telemetry.isGaplessReady
        )
    }

    // 1.5. Interactive Signal Path Modal Sheet (Audio Info)
    SignalPathModalSheet(
        visible = showSignalPathModal,
        track = currentTrack,
        audioEngine = audioEngine,
        telemetry = telemetry,
        dacIdentity = dacIdentity,
        isDacConnected = isDacConnected,
        isPlaying = isPlaying,
        currentVolume = currentVolume,
        isHardwareVolumeActive = isHardwareVolumeActive,
        peqConfig = peqConfig,
        userPeqPresets = userPeqPresets,
        compressorConfig = compressorConfig,
        usbBufferProfile = usbBufferProfile,
        onOpenVolumeModal = {
            onDismissSignalPathModal()
            onOpenVolumeModal()
        },
        onInspectRawLogs = {
            onDismissSignalPathModal()
            onOpenSystemLogs()
        },
        onTriggerDacWarmup = {
            onDismissSignalPathModal()
            onTriggerDacWarmup()
        },
        onDismissRequest = onDismissSignalPathModal
    )

    // 1.6. Hoisted Volume Control Modal Sheet
    VolumeModalSheet(
        visible = showVolumeModal,
        currentVolume = currentVolume,
        isHardwareVolumeActive = isHardwareVolumeActive,
        isHardwareVolumeSupported = isHardwareVolumeSupported,
        isHardwareVolumeEnabled = isHardwareVolumeEnabled,
        onToggleHardwareVolume = onToggleHardwareVolume,
        onVolumeChange = onVolumeChange,
        onDismissRequest = onDismissVolumeModal
    )

    // 2. Help Panel
    CyberBottomSheet(
        visible = showHelpPanel,
        onDismissRequest = onDismissHelpPanel,
        maxHeightFraction = 0.72f
    ) {
        HelpPanel()
    }

    // 3. Update Panel
    CyberBottomSheet(
        visible = showUpdatePanel,
        onDismissRequest = onDismissUpdatePanel,
        maxHeightFraction = 0.62f,
        wrapHeight = true
    ) {
        UpdatePanel(
            currentVersion = BuildConfig.VERSION_NAME,
            updateCheckState = updateCheckState,
            downloadState = downloadState,
            onCheckForUpdate = onTriggerCheckUpdate,
            onDownloadAndInstall = onTriggerDownloadAndInstall,
            onInstallFile = { file -> AppUpdateManager.installApk(context, file) },
            onOpenPermissionSettings = { AppUpdateManager.openInstallPermissionSettings(context) },
            canInstallPackages = AppUpdateManager.canInstallPackages(context)
        )
    }

    // 3.5. Donation & Supporter Wall Panel
    CyberBottomSheet(
        visible = showDonationModal,
        onDismissRequest = onDismissDonationModal,
        maxHeightFraction = 0.82f
    ) {
        DonationModalPanel(
            context = context,
            onClose = onDismissDonationModal
        )
    }

    // 3.6. Discord Server & Bug Report Community Panel (#NOTE 1)
    CyberBottomSheet(
        visible = showDiscordModal,
        onDismissRequest = onDismissDiscordModal,
        maxHeightFraction = 0.82f
    ) {
        DiscordModalPanel(
            context = context,
            onClose = onDismissDiscordModal
        )
    }

    // 4. Permission Setup Onboarding Dialog
    CyberBottomSheet(
        visible = showPermissionDialog,
        onDismissRequest = onDismissPermissionDialog,
        maxHeightFraction = 0.78f
    ) {
        PermissionSetupDialog(
            isNotificationGranted = isNotificationGranted,
            isStorageGranted = isStorageGranted,
            isAllFilesAccessGranted = isAllFilesAccessGranted,
            isBatteryOptimizationIgnored = isBatteryOptimizationIgnored,
            onRequestNotification = onRequestNotification,
            onRequestStorage = onRequestStorage,
            onRequestBasicStorage = onRequestBasicStorage,
            onRequestAllFilesAccess = onRequestAllFilesAccess,
            onRequestBatteryOptimization = onRequestBatteryOptimization,
            onComplete = onCompletePermissions
        )
    }

    // 5. Queue Panel
    CyberBottomSheet(
        visible = showQueuePanel,
        onDismissRequest = onDismissQueuePanel,
        maxHeightFraction = 0.84f
    ) {
        QueuePanel(
            currentTrack = currentTrack,
            priorityQueue = priorityQueue,
            upcomingTracks = upcomingTracks,
            onRemoveFromQueue = onRemoveFromQueue,
            onClearQueue = onClearQueue,
            onSelectTrack = onSelectQueueTrack,
            scannedItemsMap = scannedItemsMap
        )
    }

    // 6. Track Options Bottom Sheet
    TrackOptionsBottomSheet(
        target = trackActionTarget,
        onDismissRequest = onDismissTrackOptions,
        playlistSet = playlistSet,
        viewState = viewState,
        onPlayTrack = onPlayTrackAction,
        onPlayNextInQueue = onPlayNextInQueue,
        onAddToQueue = onAddToQueue,
        onOpenAddToPlaylist = onOpenAddToPlaylist,
        onShowDetails = onShowDetails,
        onDeleteTrack = onDeleteTrack,
        onSelectMultiple = onSelectMultiple,
        openedFromNowPlaying = openedFromNowPlaying,
        activePlaylistId = activePlaylistId,
        onRemoveFromPlaylist = onRemoveFromPlaylist
    )

    // 7. Track Details Modal Sheet (Oto bi.xml 4-Tile Song Info)
    TrackDetailsModalSheet(
        target = trackDetailsTarget,
        scannedItem = trackDetailsTarget?.let { scannedItemsMap[it.absolutePath] },
        onDismissRequest = onDismissTrackDetails,
        onOpenSignalPath = onOpenSignalPath,
        onOpenSystemLogs = onOpenSystemLogs
    )

    // 8. Confirm Delete Dialog
    ConfirmDeleteDialog(
        visible = tracksToDelete.isNotEmpty(),
        tracksToDelete = tracksToDelete,
        onDismissRequest = onDismissConfirmDelete,
        onConfirmDelete = onConfirmDeleteTracks
    )
}
