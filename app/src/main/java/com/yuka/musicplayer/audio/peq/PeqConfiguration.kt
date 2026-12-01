package com.yuka.musicplayer.audio.peq

import androidx.compose.runtime.Immutable

@Immutable
data class PeqConfiguration(
    val enabled: Boolean = false,
    val preampDb: Float = 0.0f,
    val autoPreampEnabled: Boolean = true,
    val selectedPresetId: String = "flat",
    val bands: List<PeqBand> = createDefaultBands()
) {
    val effectivePreampDb: Float
        get() = if (autoPreampEnabled) {
            val hasAnyActiveBand = bands.any { it.enabled && kotlin.math.abs(it.gainDb) >= 0.05f }
            if (!hasAnyActiveBand) {
                0.0f // 100% Bit-Perfect unity when all bands are flat
            } else {
                val maxPeak = PeqEvaluator.calculateMaxBoost(bands)
                // Full 100% peak boost compensation + 1.0 dB minimum-phase IIR overshoot & True-Peak (ISP) headroom
                val rawPreamp = if (maxPeak > 0.05f) -(maxPeak + 1.0f) else -1.0f
                rawPreamp.coerceAtLeast(-24.0f)
            }
        } else {
            preampDb
        }

    companion object {
        val DEFAULT_FREQUENCIES = floatArrayOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
        )

        fun defaultQForBandIndex(idx: Int): Float = when (idx) {
            0, 9 -> 0.707f // Butterworth shelf (smooth tilt, zero ringing)
            else -> 1.41f  // True 1-octave Constant-Q (surgical bass/mid/treble separation, zero mid-bass mud)
        }

        fun createDefaultBands(): List<PeqBand> = DEFAULT_FREQUENCIES.mapIndexed { idx, freq ->
            PeqBand(
                index = idx,
                freqHz = freq,
                gainDb = 0.0f,
                q = defaultQForBandIndex(idx),
                filterType = when (idx) {
                    0 -> PeqFilterType.LOW_SHELF
                    9 -> PeqFilterType.HIGH_SHELF
                    else -> PeqFilterType.PEAKING
                },
                enabled = true
            )
        }
    }
}

@Immutable
data class PeqPreset(
    val id: String,
    val name: String,
    val bands: List<PeqBand>,
    val preampDb: Float = 0.0f
)

@Immutable
data class UserPeqPreset(
    val id: String,
    val name: String,
    val preampDb: Float = 0.0f,
    val autoPreampEnabled: Boolean = false,
    val bands: List<PeqBand> = PeqConfiguration.createDefaultBands(),
    val createdAt: Long = System.currentTimeMillis()
)

object PeqPresets {
    // Factory presets omitted per spec #NOTE 1; uses Reset Flat + UserPeqPreset save/export/import only.
    val ALL: List<PeqPreset> = emptyList()
}
