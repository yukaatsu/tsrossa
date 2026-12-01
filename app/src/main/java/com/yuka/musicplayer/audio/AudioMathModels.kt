package com.yuka.musicplayer.audio

import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure Kotlin mathematical models mirroring the C++ audio DSP and UAC volume/feedback logic.
 * Headless and unit-testable without loading libkewmobile.so.
 */
object AudioMathModels {

    /**
     * Converts a normalized linear UI volume slider [0f..1f] to a perceptual dB value.
     * - 100% (1.00) ->  0.00 dB (Bit-Perfect)
     * -  10% (0.10) -> -40.98 dB
     * -   5% (0.05) -> -44.45 dB (Safe quiet floor)
     * -   0% (0.00) -> -Infinity (Mute)
     */
    @JvmStatic
    fun sliderToPerceptualDb(slider: Float): Float {
        if (slider <= 0.0f) return Float.NEGATIVE_INFINITY
        if (slider >= 1.0f) return 0.0f
        val complement = 1.0f - slider
        return -48.0f * complement * sqrt(complement)
    }

    @JvmStatic
    fun computePerceptualDb(slider: Double): Double {
        if (slider <= 0.0001) return -120.0
        if (slider >= 0.9999) return 0.0
        val inv = 1.0 - slider
        return -48.0 * inv * sqrt(inv)
    }

    @JvmStatic
    fun sliderToLinearGain(slider: Float): Float {
        if (slider <= 0.0f) return 0.0f
        if (slider >= 1.0f) return 1.0f
        val db = sliderToPerceptualDb(slider)
        return 10.0.pow(db / 20.0).toFloat()
    }

    data class UacVolumeRange(val minDb: Short, val maxDb: Short, val resDb: Short)

    @JvmStatic
    fun sanitizeUacVolumeRange(minDb: Short, maxDb: Short, resDb: Short): UacVolumeRange {
        val minInt = minDb.toInt()
        val maxInt = maxDb.toInt()
        val isValid = (minInt < maxInt) && ((maxInt - minInt) >= (6 * 256))
        return if (isValid) {
            val step = if (resDb <= 0) 256.toShort() else resDb
            UacVolumeRange(minDb, maxDb, step)
        } else {
            // Safe standard fallback: -64 dB to 0 dB, step 1 dB
            UacVolumeRange((-16384).toShort(), 0.toShort(), 256.toShort())
        }
    }

    @JvmStatic
    fun quantizeHardwareVolumeTarget(
        slider: Float,
        minDb: Short,
        maxDb: Short,
        resDb: Short,
        preferHardwareVolume: Boolean
    ): Short {
        if (!preferHardwareVolume) {
            return maxDb
        }
        if (slider <= 0.0f) {
            return minDb
        }
        val desiredDb = sliderToPerceptualDb(slider)
        var rawTarget = maxDb.toInt() + (desiredDb * 256.0f).roundToInt()
        val step = if (resDb > 0) resDb.toInt() else 1
        if (step > 1) {
            rawTarget = ((rawTarget - maxDb.toInt()) / step) * step + maxDb.toInt()
        }
        if (rawTarget < minDb.toInt()) rawTarget = minDb.toInt()
        if (rawTarget > maxDb.toInt()) rawTarget = maxDb.toInt()
        return rawTarget.toShort()
    }

    /**
     * Calculates residual software attenuation to complement hardware attenuation.
     * When hardware volume is active, hardware attenuates by [appliedHardwareDb].
     * The residual dB is (desiredDb - appliedHardwareDb).
     * If residual dB < -0.05 dB, returns linear gain 10^(residualDb / 20.0).
     * Otherwise returns 1.0f (exact bit-perfect unity).
     */
    @JvmStatic
    fun computeResidualGain(slider: Float, appliedHardwareDb: Float): Float {
        if (slider <= 0.0f) return 0.0f
        if (slider >= 1.0f) return 1.0f
        val desiredDb = sliderToPerceptualDb(slider)
        val residualDb = desiredDb - appliedHardwareDb
        return if (residualDb < -0.05f) {
            10.0.pow(residualDb / 20.0).toFloat()
        } else {
            1.0f
        }
    }

    /**
     * Pure-math mirror of C++ `should_prefer_high_precision_altsetting()`:
     * promotes 16-bit PCM to a 24/32-bit USB container whenever PEQ, Compressor,
     * Universal 64-Bit DSP attenuation, or Hybrid Hardware UAC residual software trim is active.
     */
    @JvmStatic
    fun shouldPreferHighPrecisionAltSetting(
        slider: Float,
        preferHardwareVolume: Boolean,
        isHardwareVolumeSupported: Boolean,
        minDb: Short,
        maxDb: Short,
        resDb: Short,
        peqEffective: Boolean,
        compEffective: Boolean
    ): Boolean {
        if (peqEffective || compEffective) return true
        if (slider >= 0.999f || slider <= 0.0f) return false
        if (!preferHardwareVolume || !isHardwareVolumeSupported) return true
        val sanitized = sanitizeUacVolumeRange(minDb, maxDb, resDb)
        val qTarget = quantizeHardwareVolumeTarget(
            slider = slider,
            minDb = sanitized.minDb,
            maxDb = sanitized.maxDb,
            resDb = sanitized.resDb,
            preferHardwareVolume = true
        )
        val appliedHwDb = (qTarget.toInt() - sanitized.maxDb.toInt()) / 256.0f
        val residualDb = sliderToPerceptualDb(slider) - appliedHwDb
        return residualDb < -0.05f
    }

    /**
     * Pure-math mirror of C++ `decode_uac_feedback_q16()` for JVM unit verification.
     * Decodes UAC1 (10.14) / UAC2 (16.16) explicit feedback payloads with ALSA quirk
     * normalization and strict +-1.5% sanity bounds. Returns null if invalid/out-of-range.
     */
    @JvmStatic
    fun decodeUacFeedbackQ16(
        payload: ByteArray,
        uacVersion: Int,
        sampleRate: Int,
        usbFramesPerSec: Int
    ): Long? {
        if (payload.size < 3 || sampleRate <= 0 || usbFramesPerSec <= 0) return null
        val nomQ16 = (sampleRate.toLong() shl 16) / usbFramesPerSec.toLong()
        if (nomQ16 <= 0L) return null
        val minQ16 = (nomQ16 * 985L) / 1000L
        val maxQ16 = (nomQ16 * 1015L) / 1000L

        val b0 = payload[0].toLong() and 0xFFL
        val b1 = payload[1].toLong() and 0xFFL
        val b2 = payload[2].toLong() and 0xFFL
        val raw: Long = if (payload.size >= 4 && uacVersion == 2) {
            val b3 = payload[3].toLong() and 0xFFL
            b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        } else {
            (b0 or (b1 shl 8) or (b2 shl 16)) shl 2
        }

        val candidates = longArrayOf(raw, raw shl 2, raw shl 3, raw ushr 3)
        for (c in candidates) {
            if (c in minQ16..maxQ16) return c
        }
        return null
    }

    /**
     * Pure-Kotlin mirror of C++ `DynamicsCompressor::computeStaticGainDb` & clamping bounds
     * (used for real-time UI Transfer Curve Canvas and headless JVM verification).
     */
    @JvmStatic
    fun evaluateCompressorStaticGainDb(
        inDb: Double,
        downThresholdDb: Double,
        downRatio: Double,
        upThresholdDb: Double,
        upRatio: Double,
        maxUpwardBoostDb: Double,
        floorThresholdDb: Double,
        kneeDb: Double,
        makeupGainDb: Double = 0.0,
        includeMakeup: Boolean = false
    ): Double {
        val downThresh = downThresholdDb.coerceIn(-40.0, 0.0)
        val downRat = downRatio.coerceIn(1.0, 20.0)
        val upThresh = upThresholdDb.coerceIn(-54.0, minOf(downThresh, -6.0))
        val upRat = upRatio.coerceIn(1.0, 10.0)
        val maxUp = maxUpwardBoostDb.coerceIn(0.0, 12.0)
        val floorThresh = floorThresholdDb.coerceIn(-80.0, minOf(upThresh - 6.0, -30.0))
        val knee = kneeDb.coerceIn(0.0, 12.0)
        val makeup = makeupGainDb.coerceIn(-6.0, 12.0)

        var downGainDb = 0.0
        if (downRat > 1.001) {
            val halfW = 0.5 * knee
            val sd = 1.0 - (1.0 / downRat)
            downGainDb = when {
                inDb <= downThresh - halfW -> 0.0
                inDb >= downThresh + halfW || knee <= 0.01 -> -(inDb - downThresh) * sd
                else -> {
                    val u = inDb - downThresh + halfW
                    -(sd * u * u) / (2.0 * knee)
                }
            }
        }

        var upGainDb = 0.0
        if (upRat > 1.001 && maxUp > 0.01) {
            val halfW = 0.5 * knee
            val su = 1.0 - (1.0 / upRat)
            val upRawDb = when {
                inDb >= upThresh + halfW -> 0.0
                inDb <= upThresh - halfW || knee <= 0.01 -> (upThresh - inDb) * su
                else -> {
                    val v = upThresh + halfW - inDb
                    (su * v * v) / (2.0 * knee)
                }
            }
            val upCapped = minOf(upRawDb, maxUp)
            val wg = 6.0
            val gateFactor = when {
                inDb <= floorThresh -> 0.0
                inDb >= floorThresh + wg -> 1.0
                else -> {
                    val t = (inDb - floorThresh) / wg
                    t * t * (3.0 - 2.0 * t)
                }
            }
            upGainDb = upCapped * gateFactor
        }

        val baseGain = downGainDb + upGainDb
        return if (includeMakeup) baseGain + makeup else baseGain
    }
}
