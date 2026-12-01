package com.yuka.musicplayer.ui.diagnostics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.RefusedTrackEntry
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.TerminalFont
import com.yuka.musicplayer.ui.theme.TerminalGray
import com.yuka.musicplayer.ui.theme.m3OnSurface

@Composable
internal fun StorageDiagnosticsSection(storage: StorageDiagnosticsSnapshot) {
    LogSectionHeader("STORAGE & LIBRARY SCANNER")
    val accent = LocalAccentColor.current
    val musicRoot = storage.musicRoot
    val isBasicGranted = storage.isBasicPermissionGranted
    val isAllFilesGranted = storage.isAllFilesAccessGranted
    val scanDiag = storage.scanDiagnostics

    LogItem("Music Root", if (musicRoot.length > 30) "..." + musicRoot.takeLast(28) else musicRoot)
    LogItem("Basic Permission", if (isBasicGranted) "GRANTED" else "RESTRICTED", if (isBasicGranted) accent else Color.Red)
    LogItem("All Files Access", if (isAllFilesGranted) "GRANTED (FUSE Bypass)" else "NOT GRANTED", if (isAllFilesGranted) accent else TerminalGray)
    if (scanDiag != null) {
        LogItem("Last Scan Found", "${scanDiag.totalDiscovered} tracks (${scanDiag.elapsedMs}ms)")
        LogItem("Scan Breakdown", "L1:${scanDiag.layer1WalkCount} L2-Sync:${scanDiag.layer2ReindexTriggered} L3-MS:+${scanDiag.layer3MediaStoreAdded} L4-SAF:+${scanDiag.layer4SafBridgeAdded}")
    } else {
        LogItem("Last Scan Status", "No scan recorded yet")
    }
}

@Composable
internal fun HardwareDiagnosticsSection(
    dacName: String,
    isDacConnected: Boolean,
    isDeviceWedged: Boolean,
    uacVersion: Int,
    claimedInterfaces: String,
    supportedSampleRates: String,
    supportedBitDepths: String,
    onReconnectDac: () -> Unit
) {
    LogSectionHeader("DEVICE & HARDWARE")
    val accent = LocalAccentColor.current
    LogItem("DAC Model", dacName)
    when {
        isDeviceWedged -> LogItem("USB Status", "ERROR / WEDGED", Color.Red)
        isDacConnected -> {
            LogItem("USB Status", "ACTIVE (Exclusive)", accent)
            LogItem("Driver Engine", "libusb UAC2 (Native)")
            LogItem("UAC Protocol", "UAC$uacVersion")
            LogItem("Claimed Ifaces", if (claimedInterfaces.isNotEmpty()) claimedInterfaces else "--")
            val formattedRates = if (supportedSampleRates.isNotEmpty()) {
                supportedSampleRates.split(",").mapNotNull { it.trim().toIntOrNull() }
                    .map { if (it % 1000 == 0) "${it / 1000}k" else "${it / 1000.0}k" }
                    .joinToString(", ")
            } else "--"
            LogMultilineItem("Supported Rates", formattedRates, accent)
            LogItem("Supported Bit", if (supportedBitDepths.isNotEmpty()) supportedBitDepths else "--", accent)
        }
        else -> {
            LogItem("USB Status", "DISCONNECTED", TerminalGray)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "[ INITIALIZE / RECONNECT DAC ]",
                color = accent,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clickable(onClick = onReconnectDac)
                    .padding(vertical = 4.dp, horizontal = 4.dp)
            )
        }
    }
}

@Composable
internal fun SignalPathDiagnosticsSection(
    isDacConnected: Boolean,
    isPlaying: Boolean,
    sourceSampleRate: Int,
    sourceBitDepth: Int,
    outputSampleRate: Int,
    outputBitDepth: Int,
    negotiatedSampleRate: Int,
    isSampleRateUnverified: Boolean,
    recentErrorCount: Int
) {
    LogSectionHeader("SIGNAL PATH")
    val accent = LocalAccentColor.current
    if (isPlaying) {
        LogItem("Stream State", "PLAYING", accent)
        val srcStr = if (sourceSampleRate > 0) "$sourceBitDepth-Bit / ${sourceSampleRate / 1000.0} kHz" else "--"
        val outStr = if (outputSampleRate > 0) "$outputBitDepth-Bit / ${outputSampleRate / 1000.0} kHz" else "--"
        LogItem("Input Stream", srcStr)
        LogItem("DAC Output", outStr)

        val srState = evaluateSampleRateTransmission(
            isPlaying = isPlaying,
            sourceSampleRate = sourceSampleRate,
            outputSampleRate = outputSampleRate,
            isSampleRateUnverified = isSampleRateUnverified
        )
        val transmissionLabel = resolveTransmissionUiLabel(
            sourceSampleRate = sourceSampleRate,
            outputSampleRate = outputSampleRate,
            isSampleRateUnverified = isSampleRateUnverified,
            isPlaying = isPlaying
        )
        val transmissionColor = when (srState) {
            SampleRateTransmissionState.NO_STREAM -> TerminalGray
            SampleRateTransmissionState.UNKNOWN_INSUFFICIENT_DATA,
            SampleRateTransmissionState.UNKNOWN_UNVERIFIED_CLOCK -> accent
            SampleRateTransmissionState.BIT_PERFECT -> Color(0xFF55FF55)
            SampleRateTransmissionState.RESAMPLED -> Color(0xFFFF5555)
        }
        LogItem("Transmission", transmissionLabel, transmissionColor)

        val bdState = evaluateBitDepthPath(sourceBitDepth, outputBitDepth)
        val bitDepthLabel = resolveBitDepthUiLabel(sourceBitDepth, outputBitDepth)
        val bitDepthColor = when (bdState) {
            BitDepthPathState.UNKNOWN,
            BitDepthPathState.DOWNCONVERTED -> accent
            BitDepthPathState.NATIVE_EXACT,
            BitDepthPathState.LOSSLESS_CONTAINER -> Color(0xFF55FF55)
        }
        LogItem("Bit Depth Path", bitDepthLabel, bitDepthColor)

        val rateText = if (isSampleRateUnverified) {
            "${negotiatedSampleRate / 1000.0} kHz (Unverified)"
        } else {
            "${negotiatedSampleRate / 1000.0} kHz"
        }
        LogItem("Hardware Clock", rateText, if (isSampleRateUnverified) accent else Color.Unspecified)
        LogItem("I/O Error Count", "$recentErrorCount", if (recentErrorCount == 0) Color.Unspecified else Color.Red)
    } else {
        LogItem("Stream State", "STOPPED / STANDBY", TerminalGray)
        if (isDacConnected && negotiatedSampleRate > 0) {
            LogItem("Last Active Clock", "${negotiatedSampleRate / 1000.0} kHz", TerminalGray)
        }
        LogItem("I/O Error Count", "$recentErrorCount", if (recentErrorCount == 0) TerminalGray else Color.Red)
    }
}

@Composable
internal fun EngineConfigSection(
    outputBitDepth: Int,
    isGaplessReady: Boolean,
    isHardwareVolumeActive: Boolean,
    isBitPerfectDirectPass: Boolean,
    isPeqEnabled: Boolean,
    isCompressorEnabled: Boolean
) {
    LogSectionHeader("ENGINE CONFIGURATION")
    val accent = LocalAccentColor.current
    LogItem("RAM Playback", "ACTIVE (Zero Jitter)", accent)
    LogItem(
        "Gapless Engine",
        if (isGaplessReady) "READY (Next Track Pre-Buffered)" else "IDLE (No Next Track Buffered)",
        if (isGaplessReady) accent else TerminalGray
    )
    LogItem(
        "Volume Engine",
        if (isHardwareVolumeActive) {
            if (outputBitDepth > 0) "HYBRID HARDWARE UAC (${outputBitDepth}-BIT)" else "HYBRID HARDWARE UAC"
        } else {
            "UNIVERSAL 64-BIT DSP"
        },
        accent
    )
    LogItem(
        "DSP Pipeline",
        resolveDspPipelineStatusLabel(
            isBitPerfectDirectPass = isBitPerfectDirectPass,
            isPeqEnabled = isPeqEnabled,
            isCompressorEnabled = isCompressorEnabled,
            isHardwareVolumeActive = isHardwareVolumeActive
        ),
        accent
    )
}

@Composable
internal fun UsbAuditSection(
    isDacConnected: Boolean,
    javaAudit: String,
    nativeAudit: String
) {
    LogSectionHeader("USB HARDWARE & AUDIT")
    val accent = LocalAccentColor.current
    Text(
        text = "FRAMEWORK (JAVA) LOG:",
        color = accent,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = TerminalFont,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
    Text(
        text = javaAudit,
        color = m3OnSurface(),
        fontSize = 9.sp,
        lineHeight = 13.sp,
        fontFamily = TerminalFont,
        modifier = Modifier.padding(bottom = 6.dp)
    )

    Text(
        text = "ENGINE (LIBUSB) LOG:",
        color = accent,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = TerminalFont,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
    Text(
        text = if (nativeAudit.isNotEmpty()) nativeAudit else "No native events recorded.",
        color = if (isDacConnected) m3OnSurface() else Color(0xFFFF8888),
        fontSize = 9.sp,
        lineHeight = 13.sp,
        fontFamily = TerminalFont,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}

@Composable
internal fun RefusedTracksSection(refusedTrackHistory: List<RefusedTrackEntry>) {
    if (refusedTrackHistory.isEmpty()) return
    LogSectionHeader("REFUSED TRACKS (${refusedTrackHistory.size})")
    refusedTrackHistory.forEachIndexed { index, track ->
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(
                text = "${index + 1}. \"${track.filename}\"",
                color = m3OnSurface(),
                fontFamily = TerminalFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "   Format: ${track.bitDepth}-Bit / ${track.sampleRate / 1000.0} kHz",
                color = TerminalGray,
                fontFamily = TerminalFont,
                fontSize = 10.sp
            )
            Text(
                text = "   Reason: ${track.reason}",
                color = Color.Red,
                fontFamily = TerminalFont,
                fontSize = 10.sp
            )
        }
    }
}
