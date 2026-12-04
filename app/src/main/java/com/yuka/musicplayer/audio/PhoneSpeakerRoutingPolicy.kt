package com.yuka.musicplayer.audio

import android.media.AudioManager
import android.os.Build

/**
 * Pure JVM-testable device selection, focus-loss coexistence, reflection gating,
 * and throttle rules for [PhoneSpeakerRoutingCoordinator].
 */
internal object PhoneSpeakerRoutingPolicy {

    const val TYPE_BUILTIN_EARPIECE = 1
    const val TYPE_BUILTIN_SPEAKER = 2
    const val TYPE_WIRED_HEADSET = 3
    const val TYPE_WIRED_HEADPHONES = 4
    const val TYPE_BLUETOOTH_SCO = 7
    const val TYPE_BLUETOOTH_A2DP = 8
    const val TYPE_USB_DEVICE = 11
    const val TYPE_USB_ACCESSORY = 12
    const val TYPE_USB_HEADSET = 22
    const val TYPE_BLE_HEADSET = 26
    const val TYPE_BLE_SPEAKER = 27
    const val MIN_ENFORCEMENT_INTERVAL_MS = 500L

    fun isUsbDeviceType(deviceType: Int): Boolean =
        deviceType == TYPE_USB_DEVICE ||
            deviceType == TYPE_USB_HEADSET ||
            deviceType == TYPE_USB_ACCESSORY

    fun selectPhoneSpeakerDeviceType(availableTypes: List<Int>): Int? {
        val nonUsb = availableTypes.filterNot { isUsbDeviceType(it) }
        if (nonUsb.isEmpty()) return null
        val priority = listOf(
            TYPE_BUILTIN_SPEAKER,
            TYPE_BLUETOOTH_SCO,
            TYPE_BLE_HEADSET,
            TYPE_BLUETOOTH_A2DP,
            TYPE_BLE_SPEAKER,
            TYPE_WIRED_HEADSET,
            TYPE_WIRED_HEADPHONES,
            TYPE_BUILTIN_EARPIECE
        )
        for (type in priority) {
            if (nonUsb.contains(type)) return type
        }
        return nonUsb.first()
    }

    fun shouldIgnoreAudioFocusLossWhenDacConnected(isDacConnected: Boolean, focusChange: Int): Boolean {
        if (isDacConnected) return true
        return focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK
    }

    /**
     * Skips hidden `AudioSystem.setForceUse` reflection on API 29+ where Non-SDK checks block it.
     */
    fun shouldAttemptAudioSystemReflection(sdkInt: Int): Boolean =
        sdkInt < Build.VERSION_CODES.Q

    fun shouldThrottleRoutingEnforcement(
        nowMs: Long,
        lastEnforcedMs: Long,
        minIntervalMs: Long = MIN_ENFORCEMENT_INTERVAL_MS
    ): Boolean {
        if (lastEnforcedMs <= 0L) return false
        val elapsed = nowMs - lastEnforcedMs
        return elapsed >= 0L && elapsed < minIntervalMs
    }

    fun shouldUseLegacySpeakerphoneFallback(
        sdkInt: Int,
        communicationDeviceApplied: Boolean,
        audioMode: Int
    ): Boolean {
        if (sdkInt < Build.VERSION_CODES.S) return true
        if (!communicationDeviceApplied) return true
        return audioMode != AudioManager.MODE_NORMAL
    }

    /**
     * Returns true when a real cellular/VoIP phone call or incoming ringtone owns audio mode,
     * so tsrossa never overrides communication routing during active calls.
     */
    fun shouldYieldToSystemCallMode(audioMode: Int): Boolean =
        audioMode == AudioManager.MODE_IN_CALL || audioMode == AudioManager.MODE_RINGTONE

    /**
     * Android 10–16 blocks hidden `AudioSystem.setForceUse` and ignores `setCommunicationDevice(SPEAKER)`
     * while `mode == MODE_NORMAL`. Entering `MODE_IN_COMMUNICATION` is therefore needed as a compatibility
     * fallback whenever the user has not yet enabled OS `Disable USB audio routing`.
     */
    fun shouldActivateCommunicationModeFallback(
        sdkInt: Int,
        isUsbRoutingDisabledByOs: Boolean,
        currentAudioMode: Int
    ): Boolean {
        if (isUsbRoutingDisabledByOs) return false
        if (shouldYieldToSystemCallMode(currentAudioMode)) return false
        return sdkInt >= Build.VERSION_CODES.Q &&
            (currentAudioMode == AudioManager.MODE_NORMAL ||
                currentAudioMode == AudioManager.MODE_IN_COMMUNICATION)
    }
}
