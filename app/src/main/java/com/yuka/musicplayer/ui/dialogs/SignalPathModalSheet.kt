package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.UserPeqPreset
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.glyphs.GlyphInfo
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.diagnostics.ConnectedDacIdentity
import com.yuka.musicplayer.ui.diagnostics.DacTelemetryState
import com.yuka.musicplayer.ui.diagnostics.LiveSignalPathSnapshot
import com.yuka.musicplayer.ui.dialogs.signalpath.SignalPathBottomSummaryCards
import com.yuka.musicplayer.ui.dialogs.signalpath.SignalPathCastHeroCard
import com.yuka.musicplayer.ui.dialogs.signalpath.SignalPathDecoderNode
import com.yuka.musicplayer.ui.dialogs.signalpath.SignalPathDisconnectedCard
import com.yuka.musicplayer.ui.dialogs.signalpath.SignalPathHeader
import com.yuka.musicplayer.ui.dialogs.signalpath.SignalPathOutputDeviceNode
import com.yuka.musicplayer.ui.dialogs.signalpath.SignalPathProcessingSection
import com.yuka.musicplayer.ui.dialogs.signalpath.SignalPathSourceNode
import com.yuka.musicplayer.ui.dialogs.signalpath.SignalPathTransportNode
import com.yuka.musicplayer.ui.dialogs.signalpath.SignalPathVolumeNode
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant

/**
 * Interactive Poweramp-style vertical Signal Path modal sheet using Material You (M3) tokens.
 * Snapshot collection runs off-UI in [com.yuka.musicplayer.ui.diagnostics.SignalPathSnapshotCollector];
 * snapshot reads are scoped inside leaf composables to avoid full-sheet recomposition at 10 Hz.
 */
@Composable
fun SignalPathModalSheet(
    visible: Boolean,
    track: TrackInfo?,
    liveSnapshotProvider: () -> LiveSignalPathSnapshot?,
    telemetry: DacTelemetryState,
    dacIdentity: ConnectedDacIdentity,
    isDacConnected: Boolean,
    isPlaying: Boolean,
    currentVolume: Float,
    isHardwareVolumeActive: Boolean,
    peqConfig: PeqConfiguration,
    userPeqPresets: List<UserPeqPreset>,
    compressorConfig: CompressorConfig,
    usbBufferProfile: Int,
    onOpenVolumeModal: () -> Unit,
    onInspectRawLogs: () -> Unit,
    onTriggerDacWarmup: () -> Unit = {},
    onDismissRequest: () -> Unit
) {
    CyberBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        maxHeightFraction = 0.88f
    ) {
        if (track == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No track loaded",
                    color = m3OnSurfaceVariant(),
                    fontFamily = ModernSansFont,
                    fontSize = 14.sp
                )
            }
        } else {
            val snapshotProvider = remember(liveSnapshotProvider) {
                { liveSnapshotProvider() ?: LiveSignalPathSnapshot.EMPTY }
            }
            val hasLiveSnapshotProvider = remember(liveSnapshotProvider) {
                { liveSnapshotProvider() != null }
            }
            val scrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SignalPathHeader(
                    track = track,
                    telemetry = telemetry,
                    isDacConnected = isDacConnected,
                    isPlaying = isPlaying,
                    fallbackHwActive = isHardwareVolumeActive,
                    snapshotProvider = snapshotProvider,
                    hasLiveSnapshotProvider = hasLiveSnapshotProvider
                )

                SignalPathCastHeroCard(
                    track = track,
                    dacIdentity = dacIdentity,
                    telemetry = telemetry,
                    isDacConnected = isDacConnected,
                    isPlaying = isPlaying,
                    fallbackHwActive = isHardwareVolumeActive,
                    snapshotProvider = snapshotProvider,
                    hasLiveSnapshotProvider = hasLiveSnapshotProvider,
                    onTriggerDacWarmup = onTriggerDacWarmup
                )

                SignalPathSourceNode(
                    track = track,
                    telemetry = telemetry,
                    isDacConnected = isDacConnected,
                    snapshotProvider = snapshotProvider
                )

                SignalPathDecoderNode(
                    track = track,
                    telemetry = telemetry,
                    usbBufferProfile = usbBufferProfile,
                    isDacConnected = isDacConnected,
                    isPlaying = isPlaying,
                    fallbackHwActive = isHardwareVolumeActive,
                    snapshotProvider = snapshotProvider,
                    hasLiveSnapshotProvider = hasLiveSnapshotProvider
                )

                if (!isDacConnected) {
                    SignalPathDisconnectedCard()
                } else {
                    SignalPathProcessingSection(
                        telemetry = telemetry,
                        fallbackHwActive = isHardwareVolumeActive,
                        peqConfig = peqConfig,
                        userPeqPresets = userPeqPresets,
                        compressorConfig = compressorConfig,
                        snapshotProvider = snapshotProvider,
                        hasLiveSnapshotProvider = hasLiveSnapshotProvider
                    )

                    SignalPathVolumeNode(
                        currentVolume = currentVolume,
                        telemetry = telemetry,
                        fallbackHwActive = isHardwareVolumeActive,
                        onAdjustClick = onOpenVolumeModal,
                        snapshotProvider = snapshotProvider,
                        hasLiveSnapshotProvider = hasLiveSnapshotProvider
                    )

                    SignalPathTransportNode(
                        track = track,
                        telemetry = telemetry,
                        isPlaying = isPlaying,
                        fallbackHwActive = isHardwareVolumeActive,
                        snapshotProvider = snapshotProvider,
                        hasLiveSnapshotProvider = hasLiveSnapshotProvider
                    )

                    SignalPathOutputDeviceNode(
                        dacIdentity = dacIdentity,
                        telemetry = telemetry,
                        fallbackHwActive = isHardwareVolumeActive,
                        snapshotProvider = snapshotProvider,
                        hasLiveSnapshotProvider = hasLiveSnapshotProvider
                    )
                }

                SignalPathBottomSummaryCards(
                    track = track,
                    telemetry = telemetry,
                    isDacConnected = isDacConnected,
                    isPlaying = isPlaying,
                    currentVolume = currentVolume,
                    fallbackHwActive = isHardwareVolumeActive,
                    snapshotProvider = snapshotProvider,
                    hasLiveSnapshotProvider = hasLiveSnapshotProvider
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    OtoTonalButton(
                        text = "Inspect Raw Logs",
                        onClick = onInspectRawLogs,
                        height = 42.dp,
                        leadingIcon = {
                            GlyphInfo(color = LocalAccentColor.current, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
