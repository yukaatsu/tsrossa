package com.yuka.musicplayer.data.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackStatsMathTest {

    @Test
    fun shouldCountAsPlay_handlesShortLongSkipAndNaturalCompletion() {
        // Quick skip (< 5s): must NOT count
        assertFalse(shouldCountAsPlay(listenedMs = 4_000L, durationMs = 180_000L, completed = false))
        assertFalse(shouldCountAsPlay(listenedMs = 4_999L, durationMs = 8_000L, completed = false))

        // Short track (8s): min threshold is max(5s, 4s) = 5s
        assertTrue(shouldCountAsPlay(listenedMs = 5_000L, durationMs = 8_000L, completed = false))

        // Medium track (40s): 50% = 20s (< 30s), so 20s counts while 19s does not
        assertFalse(shouldCountAsPlay(listenedMs = 19_000L, durationMs = 40_000L, completed = false))
        assertTrue(shouldCountAsPlay(listenedMs = 20_000L, durationMs = 40_000L, completed = false))

        // Normal 3-minute track (180s): capped at 30s threshold
        assertFalse(shouldCountAsPlay(listenedMs = 29_500L, durationMs = 180_000L, completed = false))
        assertTrue(shouldCountAsPlay(listenedMs = 30_000L, durationMs = 180_000L, completed = false))

        // Natural track completion always counts regardless of short duration
        assertTrue(shouldCountAsPlay(listenedMs = 1_500L, durationMs = 1_500L, completed = true))
    }

    @Test
    fun formatListeningDuration_formatsZeroSecondsMinutesAndHours() {
        assertEquals("0m", formatListeningDuration(0L))
        assertEquals("< 1m", formatListeningDuration(42_000L))
        assertEquals("1m", formatListeningDuration(60_000L))
        assertEquals("45m", formatListeningDuration(45L * 60_000L))
        assertEquals("4h 12m", formatListeningDuration((4L * 60L + 12L) * 60_000L))
    }

    @Test
    fun computeFirstSeenUpserts_preservesExistingTimestampsAndSeedsInitialLastMod() {
        // 1. Initial seed on empty table uses file.lastModified()
        val initialSeed = computeFirstSeenUpserts(
            filesWithLastMod = listOf(
                "/music/a.flac" to 1_700_000_000_000L,
                "/music/b.flac" to 1_700_000_100_000L
            ),
            existingPaths = emptySet(),
            nowMs = 1_750_000_000_000L
        )
        assertEquals(
            listOf(
                "/music/a.flac" to 1_700_000_000_000L,
                "/music/b.flac" to 1_700_000_100_000L
            ),
            initialSeed
        )

        // 2. Subsequent scan keeps existing files untouched and stamps only newly added files with nowMs
        val incrementalScan = computeFirstSeenUpserts(
            filesWithLastMod = listOf(
                "/music/a.flac" to 1_700_000_000_000L,
                "/music/b.flac" to 1_710_000_000_000L,
                "/music/new_single.flac" to 1_690_000_000_000L // old mtime on newly copied file
            ),
            existingPaths = setOf("/music/a.flac", "/music/b.flac"),
            nowMs = 1_750_000_500_000L
        )
        assertEquals(
            listOf("/music/new_single.flac" to 1_750_000_500_000L),
            incrementalScan
        )
    }

    @Test
    fun computeDailyBarsStreakRhythmAndFormatDistribution_aggregateSessionsAccurately() {
        val dayMs = 24L * 60L * 60L * 1000L
        val nowMs = 100L * dayMs + 20L * 3_600_000L // Day 100 at 20:00 UTC
        val samples = listOf(
            SessionTelemetrySample(nowMs - 2 * dayMs, 120_000L, 1, true, "FLAC 24/96", 96000, 24),
            SessionTelemetrySample(nowMs - 1 * dayMs, 180_000L, 1, true, "FLAC 16/44", 44100, 16),
            SessionTelemetrySample(nowMs, 240_000L, 1, false, "MP3 320", 44100, 16)
        )

        val bars = computeDailyListeningBars(samples, nowMs = nowMs, daysCount = 7, zoneOffsetMs = 0L)
        assertEquals(7, bars.size)
        assertEquals("Today", bars.last().dayLabel)
        assertEquals(240_000L, bars.last().listenMs)

        val streak = computeActiveStreakDays(setOf(98L, 99L, 100L), todayEpochDay = 100L)
        assertEquals(3, streak)
        assertEquals(2, computeActiveStreakDays(setOf(98L, 99L), todayEpochDay = 100L))
        assertEquals(0, computeActiveStreakDays(setOf(97L), todayEpochDay = 100L))

        val rhythm = computeTimeOfDayBuckets(samples, zoneOffsetMs = 0L)
        val evening = rhythm.first { it.bucketLabel == "Evening" }
        assertEquals(540_000L, evening.listenMs)

        val formats = computeFormatDistribution(samples)
        assertTrue(formats.any { it.formatLabel == "Hi-Res FLAC" && it.isHiRes })
        assertTrue(formats.any { it.formatLabel == "FLAC" && !it.isHiRes })
        assertTrue(formats.any { it.formatLabel == "MP3" && !it.isHiRes })
    }
}
