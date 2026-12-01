package com.yuka.musicplayer.ui.app

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.peq.PeqPreferencesHelper
import com.yuka.musicplayer.player.PlaybackStateHolder
import com.yuka.musicplayer.ui.state.shouldPromptDspModeSwitchPolicy
import com.yuka.musicplayer.update.AppUpdateManager
import com.yuka.musicplayer.update.DownloadState
import com.yuka.musicplayer.update.ReleaseInfo
import com.yuka.musicplayer.update.UpdateCheckState
import com.yuka.musicplayer.util.TrackDeleteHelper
import kotlinx.coroutines.launch
import java.io.File
import com.yuka.musicplayer.BuildConfig

@Stable
class AppExternalActionsController(
    val updateCheckStateProvider: () -> UpdateCheckState,
    val downloadStateProvider: () -> DownloadState,
    val triggerCheckUpdate: () -> Unit,
    val triggerDownloadAndInstall: (ReleaseInfo) -> Unit,
    val requestConfirmDeleteTracks: (List<File>) -> Unit,
    val requestExportPeqJson: (String, String) -> Unit,
    val requestImportPeqJson: () -> Unit
)

@Composable
fun rememberAppExternalActionsController(
    context: Context,
    sharedPref: SharedPreferences,
    audioEngine: AudioEngine,
    playbackState: PlaybackStateHolder,
    settingsState: AppSettingsStateHolder,
    modalState: AppModalStateHolder,
    isHardwareVolumeEnabled: Boolean
): AppExternalActionsController {
    val coroutineScope = rememberCoroutineScope()
    var updateCheckState by remember { mutableStateOf<UpdateCheckState>(UpdateCheckState.Idle) }
    var downloadState by remember { mutableStateOf<DownloadState>(DownloadState.Idle) }
    var pendingDeleteFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var pendingPeqExportJson by remember { mutableStateOf<String?>(null) }

    val deleteIntentSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val confirmed = pendingDeleteFiles
            pendingDeleteFiles = emptyList()
            playbackState.handleTracksDeleted(confirmed)
            modalState.clearLibrarySelection()
        } else {
            pendingDeleteFiles = emptyList()
            Toast.makeText(context, "Track deletion cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    val exportPeqJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null && pendingPeqExportJson != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(pendingPeqExportJson!!.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "PEQ preset file saved", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to save preset file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
        pendingPeqExportJson = null
    }

    val importPeqJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val rawText = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader().use { it.readText() }
                } ?: ""
                val (updatedList, newlyImported) = PeqPreferencesHelper.importUserPresets(sharedPref, rawText)
                if (newlyImported.isNotEmpty()) {
                    settingsState.userPeqPresets = updatedList
                    val active = newlyImported.first()
                    val updatedConfig = settingsState.peqConfig.copy(
                        enabled = true,
                        selectedPresetId = active.id,
                        preampDb = active.preampDb,
                        autoPreampEnabled = active.autoPreampEnabled,
                        bands = active.bands
                    )
                    if (shouldPromptDspModeSwitchPolicy(
                            wasModuleEnabled = settingsState.peqConfig.enabled,
                            willEnableModule = true,
                            isHardwareVolumeEnabled = isHardwareVolumeEnabled
                        )
                    ) {
                        val savedOffConfig = updatedConfig.copy(enabled = false)
                        settingsState.peqConfig = savedOffConfig
                        PeqPreferencesHelper.save(sharedPref, savedOffConfig)
                        modalState.pendingImportPeqEnableConfig = updatedConfig
                    } else {
                        settingsState.peqConfig = updatedConfig
                        PeqPreferencesHelper.save(sharedPref, updatedConfig)
                        PeqPreferencesHelper.applyToEngine(audioEngine, updatedConfig)
                    }
                    Toast.makeText(context, "Imported ${newlyImported.size} preset(s) ('${active.name}')", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Unrecognized PEQ preset file format", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to read file: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        val autoCheck = sharedPref.getBoolean("auto_check_update", true)
        if (autoCheck) {
            updateCheckState = UpdateCheckState.Checking
            updateCheckState = AppUpdateManager.checkForUpdates(BuildConfig.VERSION_NAME)
        }
    }

    val triggerCheckUpdate: () -> Unit = {
        coroutineScope.launch {
            updateCheckState = UpdateCheckState.Checking
            updateCheckState = AppUpdateManager.checkForUpdates(BuildConfig.VERSION_NAME)
        }
    }

    val triggerDownloadAndInstall: (ReleaseInfo) -> Unit = { release ->
        coroutineScope.launch {
            downloadState = DownloadState.Downloading(0f, 0L, release.apkSize)
            val result = AppUpdateManager.downloadApk(
                context = context,
                downloadUrl = release.apkDownloadUrl,
                expectedSize = release.apkSize,
                onProgress = { progress, downloaded, total ->
                    downloadState = DownloadState.Downloading(progress, downloaded, total)
                }
            )
            result.onSuccess { apkFile ->
                downloadState = DownloadState.ReadyToInstall(apkFile)
                AppUpdateManager.installApk(context, apkFile)
            }.onFailure { err ->
                downloadState = DownloadState.Error(err.message ?: "Download failed")
            }
        }
    }

    val requestConfirmDeleteTracks: (List<File>) -> Unit = { files ->
        modalState.tracksToDelete = emptyList()
        val result = TrackDeleteHelper.deleteTracks(context, files)
        if (result.immediatelyDeletedFiles.isNotEmpty()) {
            playbackState.handleTracksDeleted(result.immediatelyDeletedFiles)
            modalState.clearLibrarySelection()
        }
        if (result.pendingIntentSender != null) {
            pendingDeleteFiles = result.pendingFilesForPrompt
            try {
                val request = IntentSenderRequest.Builder(result.pendingIntentSender).build()
                deleteIntentSenderLauncher.launch(request)
            } catch (e: Exception) {
                android.util.Log.e("KewApp", "Failed to launch delete request", e)
            }
        } else if (result.immediatelyDeletedFiles.isEmpty()) {
            Toast.makeText(context, "Unable to delete selected track(s)", Toast.LENGTH_SHORT).show()
        }
    }

    return remember {
        AppExternalActionsController(
            updateCheckStateProvider = { updateCheckState },
            downloadStateProvider = { downloadState },
            triggerCheckUpdate = triggerCheckUpdate,
            triggerDownloadAndInstall = triggerDownloadAndInstall,
            requestConfirmDeleteTracks = requestConfirmDeleteTracks,
            requestExportPeqJson = { jsonContent, suggestedFileName ->
                pendingPeqExportJson = jsonContent
                exportPeqJsonLauncher.launch(suggestedFileName)
            },
            requestImportPeqJson = {
                importPeqJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
            }
        )
    }
}
