package com.yuka.musicplayer.ui.dialogs

import android.content.Context
import android.hardware.usb.UsbManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.UserPeqPreset
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.diagnostics.AppLogsSection
import com.yuka.musicplayer.ui.diagnostics.ConnectedDacIdentity
import com.yuka.musicplayer.ui.diagnostics.DacTelemetryState
import com.yuka.musicplayer.ui.diagnostics.DiagnosticReportInput
import com.yuka.musicplayer.ui.diagnostics.DiagnosticsExportController
import com.yuka.musicplayer.ui.diagnostics.DiagnosticsSnapshotLoader
import com.yuka.musicplayer.ui.diagnostics.SignalPathSnapshotCollector
import com.yuka.musicplayer.ui.diagnostics.StorageDiagnosticsSnapshot
import com.yuka.musicplayer.ui.diagnostics.SystemLogsPanel
import com.yuka.musicplayer.ui.diagnostics.UsbAuditTraces
import kotlinx.coroutines.launch

@Immutable
data class AudioDiagnosticsSheetsState(
    val viewState: ViewState,
    val audioEngine: AudioEngine,
    val usbManager: UsbManager,
    val isDacConnected: Boolean,
    val isPlaying: Boolean,
    val currentTrack: TrackInfo?,
    val telemetry: DacTelemetryState,
    val dacIdentity: ConnectedDacIdentity = ConnectedDacIdentity(),
    val isHardwareVolumeActive: Boolean,
    val isHardwareVolumeSupported: Boolean,
    val isHardwareVolumeEnabled: Boolean,
    val currentVolume: Float,
    val onVolumeChange: (Float) -> Unit,
    val onToggleHardwareVolume: (Boolean) -> Unit,
    val isPeqEnabled: Boolean,
    val isCompressorEnabled: Boolean,
    val peqConfig: PeqConfiguration,
    val userPeqPresets: List<UserPeqPreset>,
    val compressorConfig: CompressorConfig,
    val usbBufferProfile: Int,
    val showSystemLogs: Boolean,
    val onDismissSystemLogs: () -> Unit,
    val onOpenSystemLogs: () -> Unit = {},
    val showSignalPathModal: Boolean = false,
    val onDismissSignalPathModal: () -> Unit = {},
    val onOpenSignalPath: () -> Unit = {},
    val onTriggerDacWarmup: () -> Unit = {},
    val showVolumeModal: Boolean = false,
    val onDismissVolumeModal: () -> Unit = {},
    val onOpenVolumeModal: () -> Unit = {}
)

@Composable
internal fun AudioDiagnosticsSheetsHost(
    context: Context,
    state: AudioDiagnosticsSheetsState
) {
    val liveSignalPathState = SignalPathSnapshotCollector.rememberLiveSnapshotState(
        audioEngine = state.audioEngine,
        visible = state.showSignalPathModal,
        isDacConnected = state.isDacConnected,
        isPlaying = state.isPlaying,
        trackKey = state.currentTrack?.file?.absolutePath
    )

    CyberBottomSheet(
        visible = state.showSystemLogs,
        onDismissRequest = state.onDismissSystemLogs,
        maxHeightFraction = 0.84f
    ) {
        val exportScope = rememberCoroutineScope()
        var dacName by remember { mutableStateOf("External USB DAC") }
        var storageSnapshot by remember { mutableStateOf(StorageDiagnosticsSnapshot()) }
        var usbTraces by remember { mutableStateOf(UsbAuditTraces()) }

        LaunchedEffect(state.showSystemLogs, state.isDacConnected, state.viewState) {
            if (!state.showSystemLogs) return@LaunchedEffect
            dacName = DiagnosticsSnapshotLoader.resolveDacProductName(state.usbManager, state.isDacConnected)
            storageSnapshot = DiagnosticsSnapshotLoader.loadStorageSnapshot(context)
            usbTraces = DiagnosticsSnapshotLoader.loadUsbAuditTraces(state.audioEngine)
        }

        val buildReportInput: () -> DiagnosticReportInput = {
            DiagnosticReportInput(
                dacName = dacName,
                isDacConnected = state.isDacConnected,
                isDeviceWedged = state.telemetry.isDeviceWedged,
                uacVersion = state.telemetry.uacVersion,
                claimedInterfaces = state.telemetry.claimedInterfaces,
                isPlaying = state.isPlaying && state.isDacConnected,
                sourceBitDepth = state.telemetry.sourceBitDepth,
                sourceSampleRate = state.telemetry.sourceSampleRate,
                outputBitDepth = state.telemetry.outputBitDepth,
                outputSampleRate = state.telemetry.outputSampleRate,
                negotiatedSampleRate = state.telemetry.negotiatedSampleRate,
                isSampleRateUnverified = state.telemetry.isSampleRateUnverified,
                recentErrorCount = state.telemetry.recentErrorCount,
                supportedSampleRates = state.telemetry.supportedSampleRates,
                supportedBitDepths = state.telemetry.supportedBitDepths,
                refusedTrackHistory = state.telemetry.refusedTrackHistory,
                includeLogcat = true,
                isPeqEnabled = state.isPeqEnabled,
                isCompressorEnabled = state.isCompressorEnabled,
                isHardwareVolumeActive = state.isHardwareVolumeActive,
                isBitPerfectDirectPass = state.telemetry.isBitPerfectDirectPass,
                isGaplessReady = state.telemetry.isGaplessReady
            )
        }

        SystemLogsPanel(
            dacName = dacName,
            storageSnapshot = storageSnapshot,
            javaAudit = usbTraces.javaTrace.ifEmpty { "Reading framework trace..." },
            nativeAudit = usbTraces.nativeAudit.ifEmpty { "Loading USB diagnostic..." },
            isDeviceWedged = state.telemetry.isDeviceWedged,
            isDacConnected = state.isDacConnected,
            isPlaying = state.isPlaying,
            sourceSampleRate = state.telemetry.sourceSampleRate,
            sourceBitDepth = state.telemetry.sourceBitDepth,
            outputSampleRate = state.telemetry.outputSampleRate,
            outputBitDepth = state.telemetry.outputBitDepth,
            uacVersion = state.telemetry.uacVersion,
            claimedInterfaces = state.telemetry.claimedInterfaces,
            isSampleRateUnverified = state.telemetry.isSampleRateUnverified,
            negotiatedSampleRate = state.telemetry.negotiatedSampleRate,
            recentErrorCount = state.telemetry.recentErrorCount,
            supportedSampleRates = state.telemetry.supportedSampleRates,
            supportedBitDepths = state.telemetry.supportedBitDepths,
            refusedTrackHistory = state.telemetry.refusedTrackHistory,
            isHardwareVolumeActive = state.isHardwareVolumeActive,
            isPeqEnabled = state.isPeqEnabled,
            isCompressorEnabled = state.isCompressorEnabled,
            isBitPerfectDirectPass = state.telemetry.isBitPerfectDirectPass,
            isGaplessReady = state.telemetry.isGaplessReady,
            onCopyReport = {
                exportScope.launch {
                    DiagnosticsExportController.copyReportToClipboard(context, buildReportInput(), state.audioEngine)
                }
            },
            onShareReport = {
                exportScope.launch {
                    DiagnosticsExportController.shareReportFile(context, buildReportInput(), state.audioEngine)
                }
            },
            onReconnectDac = { DiagnosticsSnapshotLoader.triggerDacReconnect() },
            logsContent = { AppLogsSection(context = context) }
        )
    }

    SignalPathModalSheet(
        visible = state.showSignalPathModal,
        track = state.currentTrack,
        liveSnapshotProvider = { liveSignalPathState.value },
        telemetry = state.telemetry,
        dacIdentity = state.dacIdentity,
        isDacConnected = state.isDacConnected,
        isPlaying = state.isPlaying,
        currentVolume = state.currentVolume,
        isHardwareVolumeActive = state.isHardwareVolumeActive,
        peqConfig = state.peqConfig,
        userPeqPresets = state.userPeqPresets,
        compressorConfig = state.compressorConfig,
        usbBufferProfile = state.usbBufferProfile,
        onOpenVolumeModal = {
            state.onDismissSignalPathModal()
            state.onOpenVolumeModal()
        },
        onInspectRawLogs = {
            state.onDismissSignalPathModal()
            state.onOpenSystemLogs()
        },
        onTriggerDacWarmup = {
            state.onDismissSignalPathModal()
            state.onTriggerDacWarmup()
        },
        onDismissRequest = state.onDismissSignalPathModal
    )

    VolumeModalSheet(
        visible = state.showVolumeModal,
        currentVolume = state.currentVolume,
        isHardwareVolumeActive = state.isHardwareVolumeActive,
        isHardwareVolumeSupported = state.isHardwareVolumeSupported,
        isHardwareVolumeEnabled = state.isHardwareVolumeEnabled,
        onToggleHardwareVolume = state.onToggleHardwareVolume,
        onVolumeChange = state.onVolumeChange,
        onDismissRequest = state.onDismissVolumeModal
    )
}
