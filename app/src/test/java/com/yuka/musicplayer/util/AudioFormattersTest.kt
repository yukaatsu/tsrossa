package com.yuka.musicplayer.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioFormattersTest {

    @Test
    fun formatSampleRateKhz_handlesIntegerFractionalAndZeroRates() {
        assertEquals("48 kHz", AudioFormatters.formatSampleRateKhz(48_000))
        assertEquals("44.1 kHz", AudioFormatters.formatSampleRateKhz(44_100))
        assertEquals("192 kHz", AudioFormatters.formatSampleRateKhz(192_000))
        assertEquals("—", AudioFormatters.formatSampleRateKhz(0))
        assertEquals("0 kHz", AudioFormatters.formatSampleRateKhz(0, zeroPlaceholder = "0 kHz"))
    }

    @Test
    fun formatDurationClockAndPadded_formatMinutesAndHoursCorrectly() {
        assertEquals("0:00", AudioFormatters.formatDurationClock(0L))
        assertEquals("3:05", AudioFormatters.formatDurationClock(185_000L))
        assertEquals("1:02:03", AudioFormatters.formatDurationClock(3_723_000L))

        assertEquals("--:--", AudioFormatters.formatDurationPadded(0L))
        assertEquals("03:05", AudioFormatters.formatDurationPadded(185_000L))
        assertEquals("1:02:03", AudioFormatters.formatDurationPadded(3_723_000L))
    }

    @Test
    fun formatFileSizeShort_formatsBytesKilobytesAndMegabytes() {
        assertEquals("0 B", AudioFormatters.formatFileSizeShort(0L))
        assertEquals("512 KB", AudioFormatters.formatFileSizeShort(512L * 1024L, mbDecimals = 1, kbDecimals = 0))
        assertEquals("512.0 KB", AudioFormatters.formatFileSizeShort(512L * 1024L, mbDecimals = 2, kbDecimals = 1))
        assertEquals("2.5 MB", AudioFormatters.formatFileSizeShort((2.5 * 1024 * 1024).toLong(), mbDecimals = 1, kbDecimals = 0))
        assertEquals("2.50 MB", AudioFormatters.formatFileSizeShort((2.5 * 1024 * 1024).toLong(), mbDecimals = 2, kbDecimals = 1))
    }

    @Test
    fun formatDbReadout_formatsInfiniteZeroPositiveAndNegativeDb() {
        assertEquals("-∞ dB", AudioFormatters.formatDbReadout(Float.NEGATIVE_INFINITY))
        assertEquals("-∞ dB", AudioFormatters.formatDbReadout(-130f))
        assertEquals("0.0 dB", AudioFormatters.formatDbReadout(0.02f))
        assertEquals("+3.5 dB", AudioFormatters.formatDbReadout(3.5f, showPositivePlus = true))
        assertEquals("3.5 dB", AudioFormatters.formatDbReadout(3.5f, showPositivePlus = false))
        assertEquals("-6.2 dB", AudioFormatters.formatDbReadout(-6.2f))
    }
}
