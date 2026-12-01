package com.yuka.musicplayer.ui.dialogs

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.update.AppUpdateManager
import com.yuka.musicplayer.update.DownloadState
import com.yuka.musicplayer.update.ReleaseInfo
import com.yuka.musicplayer.update.UpdateCheckState
import com.yuka.musicplayer.BuildConfig

@Immutable
data class AppInfoAndOnboardingSheetsState(
    val showHelpPanel: Boolean,
    val onDismissHelpPanel: () -> Unit,
    val showUpdatePanel: Boolean,
    val onDismissUpdatePanel: () -> Unit,
    val showDonationModal: Boolean = false,
    val onDismissDonationModal: () -> Unit = {},
    val showDiscordModal: Boolean = false,
    val onDismissDiscordModal: () -> Unit = {},
    val showPermissionDialog: Boolean,
    val onDismissPermissionDialog: () -> Unit,
    val isNotificationGranted: Boolean,
    val isStorageGranted: Boolean,
    val isAllFilesAccessGranted: Boolean,
    val isBatteryOptimizationIgnored: Boolean,
    val onRequestNotification: () -> Unit,
    val onRequestStorage: () -> Unit,
    val onRequestBasicStorage: () -> Unit = onRequestStorage,
    val onRequestAllFilesAccess: () -> Unit = {},
    val onRequestBatteryOptimization: () -> Unit = {},
    val onCompletePermissions: () -> Unit,
    val updateCheckState: UpdateCheckState,
    val downloadState: DownloadState,
    val onTriggerCheckUpdate: () -> Unit,
    val onTriggerDownloadAndInstall: (ReleaseInfo) -> Unit
)

@Composable
internal fun AppInfoAndOnboardingSheetsHost(
    context: Context,
    state: AppInfoAndOnboardingSheetsState
) {
    CyberBottomSheet(
        visible = state.showHelpPanel,
        onDismissRequest = state.onDismissHelpPanel,
        maxHeightFraction = 0.72f
    ) {
        HelpPanel()
    }

    CyberBottomSheet(
        visible = state.showUpdatePanel,
        onDismissRequest = state.onDismissUpdatePanel,
        maxHeightFraction = 0.62f,
        wrapHeight = true
    ) {
        UpdatePanel(
            currentVersion = BuildConfig.VERSION_NAME,
            updateCheckState = state.updateCheckState,
            downloadState = state.downloadState,
            onCheckForUpdate = state.onTriggerCheckUpdate,
            onDownloadAndInstall = state.onTriggerDownloadAndInstall,
            onInstallFile = { file -> AppUpdateManager.installApk(context, file) },
            onOpenPermissionSettings = { AppUpdateManager.openInstallPermissionSettings(context) },
            canInstallPackages = AppUpdateManager.canInstallPackages(context)
        )
    }

    CyberBottomSheet(
        visible = state.showDonationModal,
        onDismissRequest = state.onDismissDonationModal,
        maxHeightFraction = 0.82f
    ) {
        DonationModalPanel(
            context = context,
            onClose = state.onDismissDonationModal
        )
    }

    CyberBottomSheet(
        visible = state.showDiscordModal,
        onDismissRequest = state.onDismissDiscordModal,
        maxHeightFraction = 0.82f
    ) {
        DiscordModalPanel(
            context = context,
            onClose = state.onDismissDiscordModal
        )
    }

    CyberBottomSheet(
        visible = state.showPermissionDialog,
        onDismissRequest = state.onDismissPermissionDialog,
        maxHeightFraction = 0.78f
    ) {
        PermissionSetupDialog(
            isNotificationGranted = state.isNotificationGranted,
            isStorageGranted = state.isStorageGranted,
            isAllFilesAccessGranted = state.isAllFilesAccessGranted,
            isBatteryOptimizationIgnored = state.isBatteryOptimizationIgnored,
            onRequestNotification = state.onRequestNotification,
            onRequestStorage = state.onRequestStorage,
            onRequestBasicStorage = state.onRequestBasicStorage,
            onRequestAllFilesAccess = state.onRequestAllFilesAccess,
            onRequestBatteryOptimization = state.onRequestBatteryOptimization,
            onComplete = state.onCompletePermissions
        )
    }
}
