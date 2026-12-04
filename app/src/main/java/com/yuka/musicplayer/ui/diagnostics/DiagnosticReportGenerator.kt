package com.yuka.musicplayer.ui.diagnostics

import android.content.Context
import android.os.Build
import com.yuka.musicplayer.core.logging.AppLogEntry
import com.yuka.musicplayer.core.logging.AppLogger
import com.yuka.musicplayer.model.RefusedTrackEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.yuka.musicplayer.BuildConfig

data class DiagnosticReportInput(
    val dacName: String,
    val isDacConnected: Boolean,
    val isDeviceWedged: Boolean,
    val uacVersion: Int,
    val claimedInterfaces: String,
    val isPlaying: Boolean,
    val sourceBitDepth: Int,
    val sourceSampleRate: Int,
    val outputBitDepth: Int,
    val outputSampleRate: Int,
    val negotiatedSampleRate: Int,
    val isSampleRateUnverified: Boolean,
    val recentErrorCount: Int,
    val supportedSampleRates: String,
    val supportedBitDepths: String,
    val refusedTrackHistory: List<RefusedTrackEntry>,
    val includeLogcat: Boolean = true,
    val isPeqEnabled: Boolean = false,
    val isCompressorEnabled: Boolean = false,
    val isHardwareVolumeActive: Boolean = false,
    val isBitPerfectDirectPass: Boolean = false,
    val isGaplessReady: Boolean = false,
    val storageSnapshot: StorageDiagnosticsSnapshot? = null,
    val javaTrace: String = "",
    val nativeAudit: String = "",
    val appLogs: List<AppLogEntry> = emptyList(),
    val logcatLines: List<String> = emptyList()
)

/**
 * Context-free, I/O-free diagnostic report formatter.
 */
fun formatDiagnosticReport(input: DiagnosticReportInput): String {
    val sb = StringBuilder()
    sb.appendLine("=== TSROSSA AUDIO ENGINE DIAGNOSTICS ===")
    sb.appendLine("App Version: ${BuildConfig.VERSION_NAME}")
    sb.appendLine("Device Model: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
    sb.appendLine("Timestamp: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
    sb.appendLine()

    // 1. Storage & Library Scanner State
    sb.appendLine("[STORAGE & LIBRARY SCANNER]")
    val storage = input.storageSnapshot
    if (storage != null) {
        sb.appendLine("Basic Media Access: ${if (storage.isBasicPermissionGranted) "GRANTED" else "RESTRICTED"}")
        sb.appendLine("All Files Access (MANAGE_EXTERNAL_STORAGE): ${if (storage.isAllFilesAccessGranted) "GRANTED (FUSE .nomedia Bypass Active)" else "NOT GRANTED"}")
        sb.appendLine("Configured Music Root: ${storage.musicRoot}")
        sb.appendLine("Root Status: exists=${storage.rootExists}, isDir=${storage.rootIsDirectory}, canRead=${storage.rootCanRead}, hasNomedia=${storage.rootHasNomedia}")
        sb.appendLine("SAF Tree URI: ${storage.treeUri}")
        sb.appendLine("Ancestor .nomedia Blocks: ${if (storage.ancestorNomediaBlocks.isEmpty()) "None" else storage.ancestorNomediaBlocks.joinToString()}")
        val scanDiag = storage.scanDiagnostics
        if (scanDiag != null) {
            sb.appendLine("Last Scan Diagnostics: Root=${scanDiag.rootPath}, Total=${scanDiag.totalDiscovered}, Duration=${scanDiag.elapsedMs}ms")
            sb.appendLine("  L1(FUSE Direct)=${scanDiag.layer1WalkCount}, L2(MediaStore Sync Triggered)=${scanDiag.layer2ReindexTriggered} (Post-L2=${scanDiag.layer2AfterReindexCount}), L3(MediaStore Query Added)=${scanDiag.layer3MediaStoreAdded}, L4(SAF Document Bridge Added)=${scanDiag.layer4SafBridgeAdded}")
        }
    } else {
        sb.appendLine("Storage context unavailable")
    }
    sb.appendLine()

    // 2. Device & Hardware
    sb.appendLine("[DEVICE & HARDWARE]")
    sb.appendLine("DAC Model: ${input.dacName}")
    val usbStatus = if (input.isDeviceWedged) "ERROR / WEDGED" else if (input.isDacConnected) "ACTIVE (Exclusive UAC${input.uacVersion})" else "DISCONNECTED"
    sb.appendLine("USB Status: $usbStatus")
    if (input.isDacConnected && !input.isDeviceWedged) {
        sb.appendLine("Driver Engine: libusb UAC2 (Native)")
        sb.appendLine("UAC Protocol: UAC${input.uacVersion}")
    }
    sb.appendLine("Claimed Ifaces: ${if (input.claimedInterfaces.isNotEmpty()) input.claimedInterfaces else "--"}")
    if (input.isDacConnected) {
        sb.appendLine("Supported Rates: ${if (input.supportedSampleRates.isNotEmpty()) input.supportedSampleRates else "--"}")
        sb.appendLine("Supported Bits: ${if (input.supportedBitDepths.isNotEmpty()) input.supportedBitDepths else "--"}")
    }
    sb.appendLine()

    // 3. Signal Path
    sb.appendLine("[SIGNAL PATH]")
    val effectivePlaying = input.isPlaying && input.isDacConnected
    sb.appendLine("Stream State: ${if (effectivePlaying) "PLAYING" else "STOPPED / STANDBY"}")
    if (effectivePlaying) {
        sb.appendLine("Input Stream: ${input.sourceBitDepth}-Bit / ${input.sourceSampleRate / 1000.0} kHz")
        sb.appendLine("DAC Output: ${input.outputBitDepth}-Bit / ${input.outputSampleRate / 1000.0} kHz")
        val transmissionStatus = resolveTransmissionReportStatus(
            sourceSampleRate = input.sourceSampleRate,
            outputSampleRate = input.outputSampleRate,
            isSampleRateUnverified = input.isSampleRateUnverified,
            isPlaying = effectivePlaying
        )
        val bitDepthStatus = resolveBitDepthReportStatus(
            sourceBitDepth = input.sourceBitDepth,
            outputBitDepth = input.outputBitDepth
        )
        sb.appendLine("Transmission: $transmissionStatus")
        sb.appendLine("Bit Depth Path: $bitDepthStatus")
        val rateText = if (input.isSampleRateUnverified) "${input.negotiatedSampleRate / 1000.0} kHz (Unverified)" else "${input.negotiatedSampleRate / 1000.0} kHz"
        sb.appendLine("Hardware Clock: $rateText")
    } else if (input.isDacConnected && input.negotiatedSampleRate > 0) {
        sb.appendLine("Last Active Clock: ${input.negotiatedSampleRate / 1000.0} kHz")
    }
    sb.appendLine("I/O Error Count: ${input.recentErrorCount}")
    sb.appendLine()

    // 4. Engine Configuration
    sb.appendLine("[ENGINE CONFIGURATION]")
    sb.appendLine("RAM Playback: ACTIVE (Zero Jitter)")
    sb.appendLine(
        "Gapless Engine: " +
            if (input.isGaplessReady) "READY (Next Track Pre-Buffered)" else "IDLE (No Next Track Buffered)"
    )
    val dspStatusLabel = resolveDspPipelineStatusLabel(
        isBitPerfectDirectPass = input.isBitPerfectDirectPass,
        isPeqEnabled = input.isPeqEnabled,
        isCompressorEnabled = input.isCompressorEnabled,
        isHardwareVolumeActive = input.isHardwareVolumeActive
    )
    sb.appendLine("DSP Pipeline: $dspStatusLabel")
    sb.appendLine()

    // 5. USB Hardware & Audit
    sb.appendLine("[USB HARDWARE & AUDIT]")
    sb.appendLine("--- Framework (Java) Trace ---")
    sb.appendLine(input.javaTrace)
    sb.appendLine()
    sb.appendLine("--- Engine (libusb) Trace ---")
    sb.appendLine(if (input.nativeAudit.isNotEmpty()) input.nativeAudit else "No native events recorded.")
    if (input.refusedTrackHistory.isNotEmpty()) {
        sb.appendLine()
        sb.appendLine("--- Refused Tracks (${input.refusedTrackHistory.size}) ---")
        input.refusedTrackHistory.forEachIndexed { i, t ->
            sb.appendLine("${i + 1}. \"${t.filename}\" (${t.bitDepth}-Bit / ${t.sampleRate / 1000.0} kHz) -> Reason: ${t.reason}")
        }
    }

    // 6. Logcat
    if (input.includeLogcat) {
        sb.appendLine()
        sb.appendLine("[LOGCAT]")
        sb.appendLine("--- Application Event Logs (ALL: ${input.appLogs.size} events) ---")
        if (input.appLogs.isNotEmpty()) {
            input.appLogs.forEach { entry ->
                sb.appendLine(entry.formattedLine())
            }
        } else {
            sb.appendLine("No application event logs recorded.")
        }
        if (input.logcatLines.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("--- Process Logcat Output (${input.logcatLines.size} lines) ---")
            input.logcatLines.forEach { line ->
                sb.appendLine(line)
            }
        }
    }

    sb.appendLine("=========================================")
    return sb.toString()
}

/**
 * Backward-compatible wrapper retained for existing unit tests calling `generateDiagnosticReport(...)`.
 */
fun generateDiagnosticReport(
    dacName: String,
    isDacConnected: Boolean,
    isDeviceWedged: Boolean,
    uacVersion: Int,
    claimedInterfaces: String,
    isPlaying: Boolean,
    sourceBitDepth: Int,
    sourceSampleRate: Int,
    outputBitDepth: Int,
    outputSampleRate: Int,
    negotiatedSampleRate: Int,
    isSampleRateUnverified: Boolean,
    recentErrorCount: Int,
    supportedSampleRates: String,
    supportedBitDepths: String,
    refusedTrackHistory: List<RefusedTrackEntry>,
    includeLogcat: Boolean = true,
    isPeqEnabled: Boolean = false,
    isCompressorEnabled: Boolean = false,
    isHardwareVolumeActive: Boolean = false,
    isBitPerfectDirectPass: Boolean = false,
    isGaplessReady: Boolean = false,
    appLogs: List<AppLogEntry> = AppLogger.entries.value,
    logcatLines: List<String> = emptyList(),
    @Suppress("UNUSED_PARAMETER") context: Context? = null
): String {
    return formatDiagnosticReport(
        DiagnosticReportInput(
            dacName = dacName,
            isDacConnected = isDacConnected,
            isDeviceWedged = isDeviceWedged,
            uacVersion = uacVersion,
            claimedInterfaces = claimedInterfaces,
            isPlaying = isPlaying,
            sourceBitDepth = sourceBitDepth,
            sourceSampleRate = sourceSampleRate,
            outputBitDepth = outputBitDepth,
            outputSampleRate = outputSampleRate,
            negotiatedSampleRate = negotiatedSampleRate,
            isSampleRateUnverified = isSampleRateUnverified,
            recentErrorCount = recentErrorCount,
            supportedSampleRates = supportedSampleRates,
            supportedBitDepths = supportedBitDepths,
            refusedTrackHistory = refusedTrackHistory,
            includeLogcat = includeLogcat,
            isPeqEnabled = isPeqEnabled,
            isCompressorEnabled = isCompressorEnabled,
            isHardwareVolumeActive = isHardwareVolumeActive,
            isBitPerfectDirectPass = isBitPerfectDirectPass,
            isGaplessReady = isGaplessReady,
            storageSnapshot = null,
            javaTrace = "",
            nativeAudit = "",
            appLogs = appLogs,
            logcatLines = logcatLines
        )
    )
}
