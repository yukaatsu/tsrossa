package com.yuka.musicplayer.audio

import android.os.Build
import java.lang.reflect.Method

/**
 * Best-effort Android 8–9 (`API < 29`) fallback forcing non-USB media/system routing to speaker.
 * Never invoked on `API >= 29` to respect Non-SDK restrictions and avoid ART denial noise.
 */
internal object LegacyAudioSystemReflector {

    private const val FOR_COMMUNICATION = 0
    private const val FOR_MEDIA = 1
    private const val FOR_RECORD = 2
    private const val FOR_SYSTEM = 4
    private const val FORCE_NONE = 0
    private const val FORCE_SPEAKER = 1

    @Volatile
    private var reflectionUnavailable = false
    private var cachedSetForceUseMethod: Method? = null

    fun applyForceSpeaker(enable: Boolean) {
        if (!PhoneSpeakerRoutingPolicy.shouldAttemptAudioSystemReflection(Build.VERSION.SDK_INT) ||
            reflectionUnavailable
        ) {
            return
        }
        try {
            val setForceUse = cachedSetForceUseMethod ?: run {
                val audioSystemClass = Class.forName("android.media.AudioSystem")
                audioSystemClass.getDeclaredMethod(
                    "setForceUse",
                    Int::class.javaPrimitiveType,
                    Int::class.javaPrimitiveType
                ).apply {
                    isAccessible = true
                    cachedSetForceUseMethod = this
                }
            }
            val targetConfig = if (enable) FORCE_SPEAKER else FORCE_NONE
            setForceUse.invoke(null, FOR_COMMUNICATION, targetConfig)
            setForceUse.invoke(null, FOR_MEDIA, targetConfig)
            setForceUse.invoke(null, FOR_SYSTEM, targetConfig)
            setForceUse.invoke(null, FOR_RECORD, FORCE_NONE)
        } catch (_: Throwable) {
            // Permanently disable reflection after first failure so VM never logs repeated denials.
            reflectionUnavailable = true
            cachedSetForceUseMethod = null
        }
    }
}
