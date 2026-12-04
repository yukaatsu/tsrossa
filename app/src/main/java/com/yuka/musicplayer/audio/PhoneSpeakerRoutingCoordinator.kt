package com.yuka.musicplayer.audio

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioRecordingConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log

/**
 * Ensures other apps and OS sounds route to phone speaker/mic while USB DAC is exclusively owned
 * by tsrossa, keeping zero OS mixing on the direct libusb audio stream.
 */
object PhoneSpeakerRoutingCoordinator {
    private const val TAG = "PhoneSpeakerRouting"

    const val TYPE_BUILTIN_EARPIECE = PhoneSpeakerRoutingPolicy.TYPE_BUILTIN_EARPIECE
    const val TYPE_BUILTIN_SPEAKER = PhoneSpeakerRoutingPolicy.TYPE_BUILTIN_SPEAKER
    const val TYPE_WIRED_HEADSET = PhoneSpeakerRoutingPolicy.TYPE_WIRED_HEADSET
    const val TYPE_WIRED_HEADPHONES = PhoneSpeakerRoutingPolicy.TYPE_WIRED_HEADPHONES
    const val TYPE_BLUETOOTH_SCO = PhoneSpeakerRoutingPolicy.TYPE_BLUETOOTH_SCO
    const val TYPE_BLUETOOTH_A2DP = PhoneSpeakerRoutingPolicy.TYPE_BLUETOOTH_A2DP
    const val TYPE_USB_DEVICE = PhoneSpeakerRoutingPolicy.TYPE_USB_DEVICE
    const val TYPE_USB_ACCESSORY = PhoneSpeakerRoutingPolicy.TYPE_USB_ACCESSORY
    const val TYPE_USB_HEADSET = PhoneSpeakerRoutingPolicy.TYPE_USB_HEADSET
    const val TYPE_BLE_HEADSET = PhoneSpeakerRoutingPolicy.TYPE_BLE_HEADSET
    const val TYPE_BLE_SPEAKER = PhoneSpeakerRoutingPolicy.TYPE_BLE_SPEAKER
    const val MIN_ENFORCEMENT_INTERVAL_MS = PhoneSpeakerRoutingPolicy.MIN_ENFORCEMENT_INTERVAL_MS

    @Volatile
    private var isRoutingActive = false

    @Volatile
    private var previousSpeakerphoneState = false

    @Volatile
    private var didOverrideSpeakerphone = false

    @Volatile
    private var didOverrideCommunicationDevice = false

    @Volatile
    private var didOverrideAudioMode = false

    @Volatile
    private var isUsbRoutingDisabledCached = false

    @Volatile
    private var lastEnforcementTimeMs = 0L

    private var appContextRef: Context? = null
    private var registeredAudioManager: AudioManager? = null
    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }
    private var playbackCallback: AudioManager.AudioPlaybackCallback? = null
    private var recordingCallback: AudioManager.AudioRecordingCallback? = null
    private var modeChangedListener: AudioManager.OnModeChangedListener? = null

    @JvmStatic
    fun isUsbDeviceType(deviceType: Int): Boolean =
        PhoneSpeakerRoutingPolicy.isUsbDeviceType(deviceType)

    @JvmStatic
    fun selectPhoneSpeakerDeviceType(availableTypes: List<Int>): Int? =
        PhoneSpeakerRoutingPolicy.selectPhoneSpeakerDeviceType(availableTypes)

    @JvmStatic
    fun shouldIgnoreAudioFocusLossWhenDacConnected(isDacConnected: Boolean, focusChange: Int): Boolean =
        PhoneSpeakerRoutingPolicy.shouldIgnoreAudioFocusLossWhenDacConnected(isDacConnected, focusChange)

    @JvmStatic
    fun shouldAttemptAudioSystemReflection(sdkInt: Int): Boolean =
        PhoneSpeakerRoutingPolicy.shouldAttemptAudioSystemReflection(sdkInt)

    @JvmStatic
    fun shouldThrottleRoutingEnforcement(
        nowMs: Long,
        lastEnforcedMs: Long,
        minIntervalMs: Long = MIN_ENFORCEMENT_INTERVAL_MS
    ): Boolean = PhoneSpeakerRoutingPolicy.shouldThrottleRoutingEnforcement(nowMs, lastEnforcedMs, minIntervalMs)

    @JvmStatic
    fun shouldUseLegacySpeakerphoneFallback(
        sdkInt: Int,
        communicationDeviceApplied: Boolean,
        audioMode: Int
    ): Boolean = PhoneSpeakerRoutingPolicy.shouldUseLegacySpeakerphoneFallback(
        sdkInt = sdkInt,
        communicationDeviceApplied = communicationDeviceApplied,
        audioMode = audioMode
    )

    @JvmStatic
    fun shouldYieldToSystemCallMode(audioMode: Int): Boolean =
        PhoneSpeakerRoutingPolicy.shouldYieldToSystemCallMode(audioMode)

    @JvmStatic
    fun shouldActivateCommunicationModeFallback(
        sdkInt: Int,
        isUsbRoutingDisabledByOs: Boolean,
        currentAudioMode: Int
    ): Boolean = PhoneSpeakerRoutingPolicy.shouldActivateCommunicationModeFallback(
        sdkInt = sdkInt,
        isUsbRoutingDisabledByOs = isUsbRoutingDisabledByOs,
        currentAudioMode = currentAudioMode
    )

    fun isUsbAudioRoutingDisabledByOs(context: Context): Boolean = runCatching {
        Settings.Secure.getInt(
            context.applicationContext.contentResolver,
            "usb_audio_automatic_routing_disabled",
            0
        ) == 1
    }.getOrDefault(false)

    fun openDeveloperOptionsForUsbRouting(context: Context) {
        val candidates = listOf(
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val started = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (started) return
        }
    }

    @Synchronized
    fun onDacConnected(context: Context) {
        val appCtx = context.applicationContext
        val am = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        appContextRef = appCtx
        registeredAudioManager = am
        isRoutingActive = true
        lastEnforcementTimeMs = 0L
        isUsbRoutingDisabledCached = isUsbAudioRoutingDisabledByOs(appCtx)

        enforcePhoneSpeakerRouting(am, force = true)
        registerSystemActivityCallbacks(am, appCtx)
        Log.i(
            TAG,
            "Phone speaker coexistence activated (osUsbRoutingDisabled=$isUsbRoutingDisabledCached, modeFallback=$didOverrideAudioMode)."
        )
    }

    @Synchronized
    fun refreshOsRoutingState(context: Context) {
        val appCtx = context.applicationContext
        appContextRef = appCtx
        isUsbRoutingDisabledCached = isUsbAudioRoutingDisabledByOs(appCtx)
        val am = registeredAudioManager
            ?: (appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
        if (isRoutingActive && am != null) {
            enforcePhoneSpeakerRouting(am, force = true)
        }
    }

    @Synchronized
    fun onDacDisconnected(context: Context? = null) {
        val am = registeredAudioManager
            ?: (context?.applicationContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
        isRoutingActive = false
        lastEnforcementTimeMs = 0L
        unregisterSystemActivityCallbacks(am)
        if (am != null) {
            restoreDefaultRouting(am)
        }
        registeredAudioManager = null
        appContextRef = null
        Log.i(TAG, "USB DAC disconnected: restored default system audio routing.")
    }

    @Synchronized
    fun enforcePhoneSpeakerRouting(am: AudioManager?, force: Boolean = false) {
        if (am == null || !isRoutingActive) return
        val nowMs = System.currentTimeMillis()
        if (!force && shouldThrottleRoutingEnforcement(nowMs, lastEnforcementTimeMs)) {
            return
        }
        lastEnforcementTimeMs = nowMs
        appContextRef?.let { isUsbRoutingDisabledCached = isUsbAudioRoutingDisabledByOs(it) }

        if (isUsbRoutingDisabledCached) {
            if (didOverrideAudioMode || didOverrideCommunicationDevice || didOverrideSpeakerphone) {
                restoreDefaultRouting(am)
            }
            return
        }

        if (shouldYieldToSystemCallMode(am.mode)) {
            return
        }

        try {
            if (shouldActivateCommunicationModeFallback(
                    sdkInt = Build.VERSION.SDK_INT,
                    isUsbRoutingDisabledByOs = isUsbRoutingDisabledCached,
                    currentAudioMode = am.mode
                ) && am.mode == AudioManager.MODE_NORMAL
            ) {
                am.mode = AudioManager.MODE_IN_COMMUNICATION
                didOverrideAudioMode = true
            }

            var commDeviceReady = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val commDevices = am.availableCommunicationDevices
                val targetType = selectPhoneSpeakerDeviceType(commDevices.map { it.type })
                val targetDevice = targetType?.let { t -> commDevices.firstOrNull { it.type == t } }
                if (targetDevice != null) {
                    if (am.communicationDevice?.id == targetDevice.id) {
                        commDeviceReady = true
                    } else if (am.setCommunicationDevice(targetDevice)) {
                        didOverrideCommunicationDevice = true
                        commDeviceReady = true
                    }
                }
            }

            if (shouldUseLegacySpeakerphoneFallback(Build.VERSION.SDK_INT, commDeviceReady, am.mode)) {
                @Suppress("DEPRECATION")
                if (!didOverrideSpeakerphone) {
                    previousSpeakerphoneState = am.isSpeakerphoneOn
                    didOverrideSpeakerphone = true
                }
                @Suppress("DEPRECATION")
                if (!am.isSpeakerphoneOn) {
                    am.isSpeakerphoneOn = true
                }
            }

            LegacyAudioSystemReflector.applyForceSpeaker(enable = true)
        } catch (t: Throwable) {
            Log.w(TAG, "enforcePhoneSpeakerRouting warning: ${t.message}")
        }
    }

    private fun restoreDefaultRouting(am: AudioManager) {
        try {
            LegacyAudioSystemReflector.applyForceSpeaker(enable = false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && didOverrideCommunicationDevice) {
                am.clearCommunicationDevice()
                didOverrideCommunicationDevice = false
            }
            if (didOverrideAudioMode) {
                if (am.mode == AudioManager.MODE_IN_COMMUNICATION) {
                    am.mode = AudioManager.MODE_NORMAL
                }
                didOverrideAudioMode = false
            }
            if (didOverrideSpeakerphone) {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = previousSpeakerphoneState
                didOverrideSpeakerphone = false
            }
        } catch (t: Throwable) {
            Log.w(TAG, "restoreDefaultRouting warning: ${t.message}")
        }
    }

    private fun registerSystemActivityCallbacks(am: AudioManager, appContext: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && playbackCallback == null) {
                val pbCb = object : AudioManager.AudioPlaybackCallback() {
                    override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                        if (isRoutingActive && !configs.isNullOrEmpty()) {
                            enforcePhoneSpeakerRouting(am, force = false)
                        }
                    }
                }
                playbackCallback = pbCb
                am.registerAudioPlaybackCallback(pbCb, mainHandler)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && recordingCallback == null) {
                val recCb = object : AudioManager.AudioRecordingCallback() {
                    override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
                        if (isRoutingActive && !configs.isNullOrEmpty()) {
                            enforcePhoneSpeakerRouting(am, force = false)
                        }
                    }
                }
                recordingCallback = recCb
                am.registerAudioRecordingCallback(recCb, mainHandler)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && modeChangedListener == null) {
                val modeListener = AudioManager.OnModeChangedListener { newMode ->
                    if (shouldYieldToSystemCallMode(newMode)) {
                        didOverrideAudioMode = false
                        didOverrideCommunicationDevice = false
                    } else if (newMode == AudioManager.MODE_NORMAL && isRoutingActive && !isUsbRoutingDisabledCached) {
                        enforcePhoneSpeakerRouting(am, force = false)
                    }
                }
                modeChangedListener = modeListener
                am.addOnModeChangedListener(appContext.mainExecutor, modeListener)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to register audio activity callbacks: ${t.message}")
        }
    }

    private fun unregisterSystemActivityCallbacks(am: AudioManager?) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                playbackCallback?.let { am?.unregisterAudioPlaybackCallback(it) }
            }
            playbackCallback = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                recordingCallback?.let { am?.unregisterAudioRecordingCallback(it) }
            }
            recordingCallback = null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                modeChangedListener?.let { am?.removeOnModeChangedListener(it) }
            }
            modeChangedListener = null
        } catch (_: Throwable) {}
    }
}
