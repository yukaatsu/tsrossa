package com.yuka.musicplayer.ui.state

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.DacVolumeState
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.PeqPreferencesHelper
import com.yuka.musicplayer.audio.peq.UserPeqPreset
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.CompressorPreferencesHelper
import com.yuka.musicplayer.audio.compressor.CompressorPresets
import com.yuka.musicplayer.audio.compressor.SavedCustomCompressorProfile

internal fun shouldPromptDspModeSwitchPolicy(
    wasModuleEnabled: Boolean,
    willEnableModule: Boolean,
    isHardwareVolumeEnabled: Boolean
): Boolean = !wasModuleEnabled && willEnableModule && isHardwareVolumeEnabled

/**
 * Coordinates Parametric EQ and Dynamics Compressor preference mutations, native engine sync,
 * and HW -> Universal 64-bit DSP consent gating.
 */
internal class DspSettingsController(
    private val context: Context,
    private val sharedPref: SharedPreferences,
    private val audioEngine: AudioEngine,
    private val dacVolumeState: DacVolumeState,
    private val getPeqConfig: () -> PeqConfiguration,
    private val setPeqConfig: (PeqConfiguration) -> Unit,
    private val getUserPeqPresets: () -> List<UserPeqPreset>,
    private val setUserPeqPresets: (List<UserPeqPreset>) -> Unit,
    private val getCompressorConfig: () -> CompressorConfig,
    private val setCompressorConfig: (CompressorConfig) -> Unit,
    private val setSavedCustomCompressorProfile: (SavedCustomCompressorProfile?) -> Unit,
    private val setPendingPeqConfig: (PeqConfiguration?) -> Unit,
    private val setPendingCompConfig: (CompressorConfig?) -> Unit
) {
    fun updatePeqConfig(newConfig: PeqConfiguration) {
        val current = getPeqConfig()
        if (shouldPromptDspModeSwitchPolicy(current.enabled, newConfig.enabled, dacVolumeState.isHardwareVolumeEnabled)) {
            setPendingPeqConfig(newConfig)
        } else {
            setPeqConfig(newConfig)
            PeqPreferencesHelper.save(sharedPref, newConfig)
            PeqPreferencesHelper.applyToEngine(audioEngine, newConfig)
        }
    }

    fun confirmPendingPeqEnable(targetConfig: PeqConfiguration?) {
        setPendingPeqConfig(null)
        if (targetConfig != null) {
            dacVolumeState.applyVolumeModeAtomic(false)
            setPeqConfig(targetConfig)
            PeqPreferencesHelper.save(sharedPref, targetConfig)
            PeqPreferencesHelper.applyToEngine(audioEngine, targetConfig)
        }
    }

    fun updateCompressorConfig(newCompConfig: CompressorConfig) {
        val current = getCompressorConfig()
        if (shouldPromptDspModeSwitchPolicy(current.enabled, newCompConfig.enabled, dacVolumeState.isHardwareVolumeEnabled)) {
            setPendingCompConfig(newCompConfig)
        } else {
            val clamped = newCompConfig.clamped()
            setCompressorConfig(clamped)
            CompressorPreferencesHelper.save(sharedPref, clamped)
            CompressorPreferencesHelper.applyToEngine(audioEngine, clamped)
        }
    }

    fun confirmPendingCompressorEnable(targetConfig: CompressorConfig?) {
        setPendingCompConfig(null)
        if (targetConfig != null) {
            val clamped = targetConfig.clamped()
            dacVolumeState.applyVolumeModeAtomic(false)
            setCompressorConfig(clamped)
            CompressorPreferencesHelper.save(sharedPref, clamped)
            CompressorPreferencesHelper.applyToEngine(audioEngine, clamped)
        }
    }

    fun saveCustomCompressorProfile(customName: String) {
        val current = getCompressorConfig()
        val saved = CompressorPreferencesHelper.saveCustomProfile(sharedPref, customName, current)
        setSavedCustomCompressorProfile(saved)
        val updatedActive = current.copy(selectedPresetId = CompressorPresets.CUSTOM_ID).clamped()
        setCompressorConfig(updatedActive)
        CompressorPreferencesHelper.save(sharedPref, updatedActive)
        CompressorPreferencesHelper.applyToEngine(audioEngine, updatedActive)
        Toast.makeText(context, "Custom Dynamics '${saved.name}' saved", Toast.LENGTH_SHORT).show()
    }

    fun deleteCustomCompressorProfile() {
        CompressorPreferencesHelper.clearSavedCustomProfile(sharedPref)
        setSavedCustomCompressorProfile(null)
        Toast.makeText(context, "Saved Custom Dynamics profile cleared", Toast.LENGTH_SHORT).show()
    }

    fun saveUserPeqPreset(name: String, overwriteId: String?) {
        val current = getPeqConfig()
        val (updatedList, saved) = PeqPreferencesHelper.saveOrUpdateUserPreset(
            prefs = sharedPref,
            name = name,
            config = current,
            overwritePresetId = overwriteId
        )
        setUserPeqPresets(updatedList)
        val updatedConfig = current.copy(selectedPresetId = saved.id)
        setPeqConfig(updatedConfig)
        PeqPreferencesHelper.save(sharedPref, updatedConfig)
        Toast.makeText(context, "Preset '${saved.name}' saved", Toast.LENGTH_SHORT).show()
    }

    fun deleteUserPeqPreset(presetId: String) {
        val presets = getUserPeqPresets()
        val deletedName = presets.find { it.id == presetId }?.name ?: "Preset"
        val updatedList = PeqPreferencesHelper.deleteUserPreset(sharedPref, presetId)
        setUserPeqPresets(updatedList)
        val current = getPeqConfig()
        if (current.selectedPresetId == presetId) {
            val updatedConfig = current.copy(selectedPresetId = "custom")
            setPeqConfig(updatedConfig)
            PeqPreferencesHelper.save(sharedPref, updatedConfig)
        }
        Toast.makeText(context, "Preset '$deletedName' deleted", Toast.LENGTH_SHORT).show()
    }

    fun importUserPeqPresetsText(rawText: String): Int {
        val (updatedList, newlyImported) = PeqPreferencesHelper.importUserPresets(sharedPref, rawText)
        if (newlyImported.isEmpty()) {
            Toast.makeText(context, "Invalid PEQ preset code format", Toast.LENGTH_SHORT).show()
            return 0
        }
        setUserPeqPresets(updatedList)
        val active = newlyImported.first()
        val current = getPeqConfig()
        val updatedConfig = current.copy(
            enabled = true,
            selectedPresetId = active.id,
            preampDb = active.preampDb,
            autoPreampEnabled = active.autoPreampEnabled,
            bands = active.bands
        )
        if (shouldPromptDspModeSwitchPolicy(current.enabled, true, dacVolumeState.isHardwareVolumeEnabled)) {
            val savedOffConfig = updatedConfig.copy(enabled = false)
            setPeqConfig(savedOffConfig)
            PeqPreferencesHelper.save(sharedPref, savedOffConfig)
            setPendingPeqConfig(updatedConfig)
        } else {
            setPeqConfig(updatedConfig)
            PeqPreferencesHelper.save(sharedPref, updatedConfig)
            PeqPreferencesHelper.applyToEngine(audioEngine, updatedConfig)
        }
        Toast.makeText(context, "Imported ${newlyImported.size} preset(s) ('${active.name}')", Toast.LENGTH_SHORT).show()
        return newlyImported.size
    }
}
