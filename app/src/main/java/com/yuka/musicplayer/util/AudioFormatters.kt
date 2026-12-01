package com.yuka.musicplayer.util

import java.util.Locale
import kotlin.math.abs

/**
 * Shared pure-Kotlin formatters for sample rates, track durations, file sizes, and gain dB readouts.
 */
object AudioFormatters {

    fun formatSampleRateKhz(hz: Int, zeroPlaceholder: String = "—"): String {
        if (hz <= 0) return zeroPlaceholder
        return if (hz % 1000 == 0) {
            "${hz / 1000} kHz"
        } else {
            String.format(Locale.US, "%.1f kHz", hz / 1000.0)
        }
    }

    /**
     * Compact `M:SS` or `H:MM:SS` readout used in library rows and list summaries.
     */
    fun formatDurationClock(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    /**
     * Fixed-width `MM:SS` (or `H:MM:SS` if >= 1 hour) readout used in track details and scrubbers.
     */
    fun formatDurationPadded(durationMs: Long, emptyPlaceholder: String = "--:--"): String {
        if (durationMs <= 0L) return emptyPlaceholder
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSizeShort(
        bytes: Long,
        mbDecimals: Int = 1,
        kbDecimals: Int = 0
    ): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.${mbDecimals}f MB", mb)
        } else {
            String.format(Locale.US, "%.${kbDecimals}f KB", kb)
        }
    }

    fun formatFileSizeMb(bytes: Long, decimals: Int = 1): String {
        val mb = (bytes.coerceAtLeast(0L)) / 1048576.0
        return String.format(Locale.US, "%.${decimals}f MB", mb)
    }

    fun formatDbReadout(db: Float, showPositivePlus: Boolean = true): String {
        if (!db.isFinite() || db <= -120f) return "-∞ dB"
        if (abs(db) < 0.05f) return "0.0 dB"
        return if (db > 0f && showPositivePlus) {
            String.format(Locale.US, "+%.1f dB", db)
        } else {
            String.format(Locale.US, "%.1f dB", db)
        }
    }
}
