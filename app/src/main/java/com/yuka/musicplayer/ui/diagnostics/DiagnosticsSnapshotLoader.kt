package com.yuka.musicplayer.ui.diagnostics

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.audio.UsbAudioController
import com.yuka.musicplayer.core.prefs.AppPreferences
import com.yuka.musicplayer.util.scanner.AudioDiscoveryEngine
import com.yuka.musicplayer.util.checkStoragePermission
import com.yuka.musicplayer.util.isAllFilesAccessGranted
import com.yuka.musicplayer.util.scanner.ScanDiagnosticsSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Immutable
data class StorageDiagnosticsSnapshot(
    val musicRoot: String = "(Unconfigured)",
    val treeUri: String = "(None)",
    val isBasicPermissionGranted: Boolean = false,
    val isAllFilesAccessGranted: Boolean = false,
    val rootExists: Boolean = false,
    val rootIsDirectory: Boolean = false,
    val rootCanRead: Boolean = false,
    val rootHasNomedia: Boolean = false,
    val ancestorNomediaBlocks: List<String> = emptyList(),
    val scanDiagnostics: ScanDiagnosticsSummary? = null
)

@Immutable
data class UsbAuditTraces(
    val javaTrace: String = "",
    val nativeAudit: String = ""
)

/**
 * Loads storage, permission, USB DAC identity, and trace diagnostics on [Dispatchers.IO]
 * so Composables remain pure renderers without direct disk/prefs/hardware access.
 */
object DiagnosticsSnapshotLoader {

    suspend fun loadStorageSnapshot(context: Context): StorageDiagnosticsSnapshot =
        withContext(Dispatchers.IO) {
            val kewSp = AppPreferences.get(context)
            val legacySp = context.getSharedPreferences("music_player_prefs", Context.MODE_PRIVATE)
            val scanDiag = AudioDiscoveryEngine.lastScanDiagnostics
            val musicRoot = resolveConfiguredMusicRootPath(
                kewPrefsRoot = kewSp.getString("music_root_directory", null),
                legacyPrefsRoot = legacySp.getString("music_root_directory", null),
                legacyTreePath = legacySp.getString("music_root_tree_path", null)
                    ?: kewSp.getString("music_root_tree_path", null),
                lastScanRootPath = scanDiag?.rootPath
            )
            val treeUri = legacySp.getString("music_root_tree_uri", null)
                ?: kewSp.getString("music_root_tree_uri", null)
                ?: "(None)"
            val isBasicGranted = checkStoragePermission(context)
            val isAllFilesGranted = isAllFilesAccessGranted(context)
            val rootFile = File(musicRoot)
            val exists = rootFile.exists()
            val blockingNomedia = if (exists) {
                AudioDiscoveryEngine.findBlockingNomediaFiles(rootFile)
            } else {
                emptyList()
            }

            StorageDiagnosticsSnapshot(
                musicRoot = musicRoot,
                treeUri = treeUri,
                isBasicPermissionGranted = isBasicGranted,
                isAllFilesAccessGranted = isAllFilesGranted,
                rootExists = exists,
                rootIsDirectory = rootFile.isDirectory,
                rootCanRead = rootFile.canRead(),
                rootHasNomedia = exists && File(rootFile, ".nomedia").exists(),
                ancestorNomediaBlocks = blockingNomedia,
                scanDiagnostics = scanDiag
            )
        }

    suspend fun resolveDacProductName(
        usbManager: UsbManager,
        isDacConnected: Boolean
    ): String = withContext(Dispatchers.IO) {
        val devices = runCatching { usbManager.deviceList.values }.getOrNull() ?: emptyList()
        val audioDevice = devices.find { device ->
            var hasAudioInterface = false
            for (i in 0 until device.interfaceCount) {
                if (device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_AUDIO) {
                    hasAudioInterface = true
                    break
                }
            }
            hasAudioInterface
        }
        audioDevice?.productName ?: if (isDacConnected) "USB Audio Device" else "No DAC Attached"
    }

    suspend fun loadUsbAuditTraces(audioEngine: AudioEngine = AudioPlayerManager.audioEngine): UsbAuditTraces =
        withContext(Dispatchers.IO) {
            val nativeAudit = try {
                audioEngine.getLastUsbDiagnostic()
            } catch (e: Exception) {
                "Error: ${e.message}"
            }
            val javaAudit = UsbAudioController.getTrace()
            UsbAuditTraces(javaTrace = javaAudit, nativeAudit = nativeAudit)
        }

    fun triggerDacReconnect() {
        AudioPlayerManager.usbAudioController.scanAndRequestPermission()
    }
}
