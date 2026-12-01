package com.yuka.musicplayer.ui.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import com.yuka.musicplayer.core.prefs.AppPreferences
import com.yuka.musicplayer.player.LibraryStateHolder
import com.yuka.musicplayer.ui.dialogs.AppInfoAndOnboardingSheetsState
import com.yuka.musicplayer.ui.dialogs.AppModalSheetsHost
import com.yuka.musicplayer.ui.dialogs.AudioDiagnosticsSheetsState
import com.yuka.musicplayer.ui.dialogs.folder.FolderPickerDialog
import com.yuka.musicplayer.ui.dialogs.TrackAndQueueSheetsState
import com.yuka.musicplayer.ui.dialogs.WarmupConfirmDialog
import com.yuka.musicplayer.ui.dialogs.WarmupHudDialog
import com.yuka.musicplayer.util.scanner.AudioDiscoveryEngine

@Composable
internal fun FolderAndHardwareDialogsHost(
    context: Context,
    sharedPref: SharedPreferences,
    libraryState: LibraryStateHolder,
    diagnostics: AudioDiagnosticsSheetsState,
    onboarding: AppInfoAndOnboardingSheetsState,
    trackAndQueue: TrackAndQueueSheetsState,
    showWarmupConfirmModal: Boolean,
    onDismissWarmupConfirm: () -> Unit,
    onConfirmWarmup: (String) -> Unit,
    showWarmupHud: Boolean,
    warmupDacName: String,
    onWarmupFinished: () -> Unit,
    showFolderPickerDialog: Boolean,
    onDismissFolderPickerDialog: () -> Unit
) {
    WarmupConfirmDialog(
        visible = showWarmupConfirmModal,
        dacName = warmupDacName,
        onDismissRequest = onDismissWarmupConfirm,
        onConfirm = {
            onDismissWarmupConfirm()
            onConfirmWarmup(warmupDacName)
        }
    )

    WarmupHudDialog(
        visible = showWarmupHud,
        dacName = warmupDacName,
        onWarmupFinished = onWarmupFinished
    )

    AppModalSheetsHost(
        context = context,
        diagnostics = diagnostics,
        onboarding = onboarding,
        trackAndQueue = trackAndQueue
    )

    FolderPickerDialog(
        visible = showFolderPickerDialog,
        currentPath = libraryState.musicRootDirectory,
        onDismissRequest = onDismissFolderPickerDialog,
        onSelectDirectory = { dir ->
            val canonDir = AudioDiscoveryEngine.canonicalizeFile(dir)
            libraryState.isMusicDirectoryConfigured = true
            libraryState.musicRootDirectory = canonDir
            val existingTree = sharedPref.getString(AppPreferences.KEY_MUSIC_ROOT_TREE_URI, null)
            val treePath = sharedPref.getString(AppPreferences.KEY_MUSIC_ROOT_TREE_PATH, null)
            val editor = sharedPref.edit()
                .putString(AppPreferences.KEY_MUSIC_ROOT_DIRECTORY, canonDir.absolutePath)
                .putBoolean("music_directory_configured", true)

            if (existingTree != null && treePath != null && treePath != canonDir.absolutePath) {
                editor.remove(AppPreferences.KEY_MUSIC_ROOT_TREE_URI)
                editor.remove(AppPreferences.KEY_MUSIC_ROOT_TREE_PATH)
            }
            editor.apply()
            onDismissFolderPickerDialog()
            libraryState.triggerFullRescan()
        }
    )
}
