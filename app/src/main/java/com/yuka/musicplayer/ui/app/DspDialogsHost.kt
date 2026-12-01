package com.yuka.musicplayer.ui.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.DacVolumeState
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.UserPeqPreset
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.SavedCustomCompressorProfile
import com.yuka.musicplayer.player.PlaybackStateHolder
import com.yuka.musicplayer.ui.dialogs.peq.ParametricEqModalSheet
import com.yuka.musicplayer.ui.dialogs.PeqDspSwitchNoticeDialog
import com.yuka.musicplayer.ui.state.DspSettingsController
import com.yuka.musicplayer.ui.state.rememberCompressorGainDbFlow
import com.yuka.musicplayer.ui.state.shouldPromptDspModeSwitchPolicy

internal fun shouldPromptDspModeSwitch(
    wasModuleEnabled: Boolean,
    willEnableModule: Boolean,
    isHardwareVolumeEnabled: Boolean
): Boolean = shouldPromptDspModeSwitchPolicy(wasModuleEnabled, willEnableModule, isHardwareVolumeEnabled)

internal fun shouldPromptPeqDspSwitch(
    wasPeqEnabled: Boolean,
    willEnablePeq: Boolean,
    isHardwareVolumeEnabled: Boolean
): Boolean = shouldPromptDspModeSwitchPolicy(wasPeqEnabled, willEnablePeq, isHardwareVolumeEnabled)

@Composable
internal fun DspDialogsHost(
    context: Context,
    audioEngine: AudioEngine,
    sharedPref: SharedPreferences,
    playbackState: PlaybackStateHolder,
    dacVolumeState: DacVolumeState,
    isDacConnected: Boolean,
    showPeqModal: Boolean,
    onDismissPeqModal: () -> Unit,
    pendingPeqEnableConfig: PeqConfiguration?,
    onPendingPeqEnableConfigChange: (PeqConfiguration?) -> Unit,
    peqConfig: PeqConfiguration,
    onPeqConfigChange: (PeqConfiguration) -> Unit,
    userPeqPresets: List<UserPeqPreset>,
    onUserPeqPresetsChange: (List<UserPeqPreset>) -> Unit,
    compressorConfig: CompressorConfig,
    onCompressorConfigChange: (CompressorConfig) -> Unit,
    savedCustomCompressorProfile: SavedCustomCompressorProfile?,
    onSavedCustomCompressorProfileChange: (SavedCustomCompressorProfile?) -> Unit,
    onExportJsonFileRequest: (String, String) -> Unit,
    onImportJsonFileRequest: () -> Unit
) {
    val localPendingPeqState = remember { mutableStateOf<PeqConfiguration?>(null) }
    val activePendingPeqConfig = pendingPeqEnableConfig ?: localPendingPeqState.value
    val setPendingPeqConfig: (PeqConfiguration?) -> Unit = { cfg ->
        localPendingPeqState.value = cfg
        onPendingPeqEnableConfigChange(cfg)
    }
    val pendingCompEnableConfigState = remember { mutableStateOf<CompressorConfig?>(null) }

    val controller = remember(
        context, sharedPref, audioEngine, dacVolumeState,
        peqConfig, userPeqPresets, compressorConfig
    ) {
        DspSettingsController(
            context = context,
            sharedPref = sharedPref,
            audioEngine = audioEngine,
            dacVolumeState = dacVolumeState,
            getPeqConfig = { peqConfig },
            setPeqConfig = onPeqConfigChange,
            getUserPeqPresets = { userPeqPresets },
            setUserPeqPresets = onUserPeqPresetsChange,
            getCompressorConfig = { compressorConfig },
            setCompressorConfig = onCompressorConfigChange,
            setSavedCustomCompressorProfile = onSavedCustomCompressorProfileChange,
            setPendingPeqConfig = setPendingPeqConfig,
            setPendingCompConfig = { pendingCompEnableConfigState.value = it }
        )
    }

    val compressorGainDbFlow = rememberCompressorGainDbFlow(
        audioEngine = audioEngine,
        visible = showPeqModal,
        isEnabled = compressorConfig.enabled
    )

    ParametricEqModalSheet(
        visible = showPeqModal,
        config = peqConfig,
        userPresets = userPeqPresets,
        compressorConfig = compressorConfig,
        savedCustomCompressorProfile = savedCustomCompressorProfile,
        compressorGainDbFlow = compressorGainDbFlow,
        onConfigChange = controller::updatePeqConfig,
        onCompressorConfigChange = controller::updateCompressorConfig,
        onSaveCustomCompressorProfile = controller::saveCustomCompressorProfile,
        onDeleteCustomCompressorProfile = controller::deleteCustomCompressorProfile,
        onSaveUserPreset = controller::saveUserPeqPreset,
        onDeleteUserPreset = controller::deleteUserPeqPreset,
        onImportPresetsText = controller::importUserPeqPresetsText,
        onExportJsonFileRequest = onExportJsonFileRequest,
        onImportJsonFileRequest = onImportJsonFileRequest,
        onDismissRequest = onDismissPeqModal
    )

    PeqDspSwitchNoticeDialog(
        visible = activePendingPeqConfig != null && dacVolumeState.isHardwareVolumeEnabled,
        title = "Switch to Universal 64-Bit DSP?",
        subtitle = "Parametric EQ Activation Consent",
        message = "Enabling Parametric Equalizer (PEQ) will switch the audio output pipeline to Universal 64-Bit DSP mode so 10-band biquad filters can be processed with 64-bit floating-point precision.\n\nDo you want to switch to Universal 64-Bit DSP and enable PEQ?",
        confirmText = "Yes",
        cancelText = "No",
        onConfirm = { controller.confirmPendingPeqEnable(activePendingPeqConfig) },
        onDismissRequest = { setPendingPeqConfig(null) }
    )

    PeqDspSwitchNoticeDialog(
        visible = pendingCompEnableConfigState.value != null && dacVolumeState.isHardwareVolumeEnabled,
        title = "Switch to Universal 64-Bit DSP?",
        subtitle = "Dynamics Compressor Activation Consent",
        message = "Enabling Dynamics Compressor will switch the audio output pipeline to Universal 64-Bit DSP mode so dual-slope dynamics and 64-bit lookahead limiting can run cleanly.\n\nDo you want to switch to Universal 64-Bit DSP and enable Dynamics?",
        confirmText = "Yes",
        cancelText = "No",
        onConfirm = { controller.confirmPendingCompressorEnable(pendingCompEnableConfigState.value) },
        onDismissRequest = { pendingCompEnableConfigState.value = null }
    )

    PeqDspSwitchNoticeDialog(
        visible = dacVolumeState.showPeqDspNoticeDialog &&
            activePendingPeqConfig == null &&
            pendingCompEnableConfigState.value == null,
        message = dacVolumeState.peqDspNoticeMessage,
        onDismissRequest = { dacVolumeState.showPeqDspNoticeDialog = false }
    )

    LaunchedEffect(isDacConnected) {
        if (isDacConnected && playbackState.showDacRequiredNoticeDialog) {
            playbackState.showDacRequiredNoticeDialog = false
        }
    }

    PeqDspSwitchNoticeDialog(
        visible = playbackState.showDacRequiredNoticeDialog && !isDacConnected,
        title = "Connect a USB DAC",
        subtitle = "Audio device needed",
        message = "Plug in your USB DAC or dongle to start playing music.",
        confirmText = "OK",
        onDismissRequest = { playbackState.showDacRequiredNoticeDialog = false }
    )
}
