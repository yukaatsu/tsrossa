package com.yuka.musicplayer.data.stats

import androidx.compose.runtime.Immutable

enum class StatsTimeRange(val label: String, val cutoffDays: Int?) {
    ALL_TIME("All Time", null),
    DAYS_30("30 Days", 30),
    DAYS_7("7 Days", 7)
}

@Immutable
data class TrackStatEntry(
    val filePath: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumKey: String,
    val primaryArtistKey: String,
    val playCount: Int,
    val totalListenMs: Long,
    val lastPlayedAtMs: Long
)

@Immutable
data class AlbumStatEntry(
    val albumKey: String,
    val albumName: String,
    val artistName: String,
    val playCount: Int,
    val totalListenMs: Long,
    val coverTrackPath: String,
    val lastPlayedAtMs: Long
)

@Immutable
data class ArtistStatEntry(
    val primaryArtistKey: String,
    val artistName: String,
    val playCount: Int,
    val totalListenMs: Long,
    val coverTrackPath: String,
    val lastPlayedAtMs: Long
)

@Immutable
data class DacStatEntry(
    val dacKey: String,
    val displayName: String,
    val vid: Int,
    val pid: Int,
    val sessionCount: Int,
    val trackPlays: Int,
    val totalListenMs: Long,
    val lastUsedAtMs: Long
)

@Immutable
data class DailyListeningBar(
    val dayLabel: String,
    val listenMs: Long,
    val plays: Int,
    val dayStartMs: Long
)

@Immutable
data class TimeOfDayBucket(
    val bucketLabel: String,
    val listenMs: Long
)

@Immutable
data class FormatDistributionEntry(
    val formatLabel: String,
    val sessionCount: Int,
    val listenMs: Long,
    val isHiRes: Boolean
)

internal data class SessionTelemetrySample(
    val startedAtMs: Long,
    val listenedMs: Long,
    val countedPlay: Int,
    val completed: Boolean,
    val formatLabel: String,
    val sampleRateHz: Int,
    val bitDepth: Int
)

@Immutable
data class PlaybackStatsSnapshot(
    val timeRange: StatsTimeRange = StatsTimeRange.ALL_TIME,
    val totalPlays: Int = 0,
    val totalListenMs: Long = 0L,
    val topTracks: List<TrackStatEntry> = emptyList(),
    val topAlbums: List<AlbumStatEntry> = emptyList(),
    val topArtists: List<ArtistStatEntry> = emptyList(),
    val topDacs: List<DacStatEntry> = emptyList(),
    val firstSeenMap: Map<String, Long> = emptyMap(),
    val recentlyPlayedPaths: List<String> = emptyList(),
    val isEmpty: Boolean = true,
    val completedPlays: Int = 0,
    val totalSessions: Int = 0,
    val activeStreakDays: Int = 0,
    val uniqueTracksPlayed: Int = 0,
    val uniqueArtistsPlayed: Int = 0,
    val dailyListeningBars: List<DailyListeningBar> = emptyList(),
    val timeOfDayBuckets: List<TimeOfDayBucket> = emptyList(),
    val formatBreakdown: List<FormatDistributionEntry> = emptyList()
) {
    companion object {
        val EMPTY = PlaybackStatsSnapshot()
    }
}

/**
 * Pure play-counting rule:
 * Counts 1 play if the track completed naturally or if the listener heard at least
 * `min(30_000 ms, max(5_000 ms, durationMs * 0.5))` of active playback.
 */
internal fun shouldCountAsPlay(
    listenedMs: Long,
    durationMs: Long,
    completed: Boolean
): Boolean {
    if (completed) return true
    val safeDuration = durationMs.coerceAtLeast(0L)
    val halfDurationThreshold = (safeDuration * 0.5).toLong().coerceAtLeast(5_000L)
    val requiredMs = minOf(30_000L, halfDurationThreshold)
    return listenedMs >= requiredMs
}

internal fun formatListeningDuration(totalMs: Long): String {
    val safeMs = totalMs.coerceAtLeast(0L)
    val totalMinutes = safeMs / 60_000L
    if (totalMinutes <= 0L) {
        val totalSeconds = safeMs / 1_000L
        return if (totalSeconds <= 0L) "0m" else "< 1m"
    }
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) "${hours}h ${minutes}m" else "${minutes}m"
}

/**
 * Pure computation for updating `library_first_seen` timestamps:
 * - On initial seed when [existingPaths] is empty, records each file's `lastModified` (or [nowMs] if <= 0).
 * - On subsequent scans, preserves every existing row untouched and inserts only genuinely new files at [nowMs].
 */
internal fun computeFirstSeenUpserts(
    filesWithLastMod: List<Pair<String, Long>>,
    existingPaths: Set<String>,
    nowMs: Long
): List<Pair<String, Long>> {
    if (filesWithLastMod.isEmpty()) return emptyList()
    val isInitialSeed = existingPaths.isEmpty()
    val upserts = ArrayList<Pair<String, Long>>()
    val seenInput = HashSet<String>(filesWithLastMod.size)
    for ((path, lastMod) in filesWithLastMod) {
        if (path.isBlank() || !seenInput.add(path)) continue
        if (path in existingPaths) continue
        val ts = if (isInitialSeed && lastMod > 0L) lastMod else nowMs
        upserts.add(path to ts)
    }
    return upserts
}

private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

internal fun computeDailyListeningBars(
    samples: List<SessionTelemetrySample>,
    nowMs: Long,
    daysCount: Int = 7,
    zoneOffsetMs: Long = java.util.TimeZone.getDefault().getOffset(nowMs).toLong()
): List<DailyListeningBar> {
    if (daysCount <= 0) return emptyList()
    val todayEpochDay = Math.floorDiv(nowMs + zoneOffsetMs, ONE_DAY_MS)
    val startEpochDay = todayEpochDay - (daysCount - 1)
    val dayListenMs = LongArray(daysCount)
    val dayPlays = IntArray(daysCount)

    samples.forEach { sample ->
        val dayIdx = (Math.floorDiv(sample.startedAtMs + zoneOffsetMs, ONE_DAY_MS) - startEpochDay).toInt()
        if (dayIdx in 0 until daysCount) {
            dayListenMs[dayIdx] += sample.listenedMs.coerceAtLeast(0L)
            dayPlays[dayIdx] += sample.countedPlay.coerceAtLeast(0)
        }
    }

    val weekdayNames = arrayOf("Thu", "Fri", "Sat", "Sun", "Mon", "Tue", "Wed") // Epoch day 0 = 1970-01-01 (Thu)
    return List(daysCount) { idx ->
        val epochDay = startEpochDay + idx
        val labelIdx = Math.floorMod(epochDay, 7L).toInt()
        val label = if (idx == daysCount - 1) "Today" else weekdayNames[labelIdx]
        DailyListeningBar(
            dayLabel = label,
            listenMs = dayListenMs[idx],
            plays = dayPlays[idx],
            dayStartMs = epochDay * ONE_DAY_MS - zoneOffsetMs
        )
    }
}

internal fun computeActiveStreakDays(
    activeEpochDays: Set<Long>,
    todayEpochDay: Long
): Int {
    if (activeEpochDays.isEmpty()) return 0
    var cursor = when {
        todayEpochDay in activeEpochDays -> todayEpochDay
        (todayEpochDay - 1L) in activeEpochDays -> todayEpochDay - 1L
        else -> return 0
    }
    var streak = 0
    while (cursor in activeEpochDays) {
        streak++
        cursor--
    }
    return streak
}

internal fun computeTimeOfDayBuckets(
    samples: List<SessionTelemetrySample>,
    zoneOffsetMs: Long = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong()
): List<TimeOfDayBucket> {
    var morningMs = 0L
    var afternoonMs = 0L
    var eveningMs = 0L
    var nightMs = 0L
    samples.forEach { sample ->
        val ms = sample.listenedMs.coerceAtLeast(0L)
        if (ms <= 0L) return@forEach
        val localMs = sample.startedAtMs + zoneOffsetMs
        val hour = Math.floorDiv(Math.floorMod(localMs, ONE_DAY_MS), 3_600_000L).toInt()
        when (hour) {
            in 5..11 -> morningMs += ms
            in 12..16 -> afternoonMs += ms
            in 17..21 -> eveningMs += ms
            else -> nightMs += ms
        }
    }
    return listOf(
        TimeOfDayBucket("Morning", morningMs),
        TimeOfDayBucket("Afternoon", afternoonMs),
        TimeOfDayBucket("Evening", eveningMs),
        TimeOfDayBucket("Night", nightMs)
    )
}

internal fun computeFormatDistribution(
    samples: List<SessionTelemetrySample>
): List<FormatDistributionEntry> {
    if (samples.isEmpty()) return emptyList()
    data class Acc(var count: Int = 0, var listenMs: Long = 0L, var isHiRes: Boolean = false)
    val grouped = LinkedHashMap<String, Acc>()
    samples.forEach { sample ->
        val label = normalizeAudioFormatBucket(sample.formatLabel, sample.sampleRateHz, sample.bitDepth)
        val hiRes = sample.bitDepth >= 24 || sample.sampleRateHz > 48_000
        val acc = grouped.getOrPut(label) { Acc(isHiRes = hiRes) }
        acc.count += 1
        acc.listenMs += sample.listenedMs.coerceAtLeast(0L)
        if (hiRes) acc.isHiRes = true
    }
    return grouped.entries
        .map { (label, acc) ->
            FormatDistributionEntry(
                formatLabel = label,
                sessionCount = acc.count,
                listenMs = acc.listenMs,
                isHiRes = acc.isHiRes
            )
        }
        .sortedWith(compareByDescending<FormatDistributionEntry> { it.listenMs }.thenByDescending { it.sessionCount })
}

private fun normalizeAudioFormatBucket(rawFormat: String, sampleRateHz: Int, bitDepth: Int): String {
    val upper = rawFormat.trim().uppercase()
    return when {
        upper.contains("DSD") || upper.contains("DSF") || upper.contains("DFF") -> "DSD"
        upper.contains("FLAC") && (bitDepth >= 24 || sampleRateHz > 48_000) -> "Hi-Res FLAC"
        upper.contains("FLAC") -> "FLAC"
        upper.contains("ALAC") -> "ALAC"
        upper.contains("WAV") || upper.contains("AIFF") -> "PCM / WAV"
        upper.contains("AAC") || upper.contains("M4A") -> "AAC"
        upper.contains("OGG") || upper.contains("OPUS") -> "Opus / OGG"
        upper.contains("MP3") -> "MP3"
        upper.isNotEmpty() -> upper.substringBefore(' ').take(10)
        bitDepth >= 24 || sampleRateHz > 48_000 -> "Hi-Res"
        else -> "Lossy / Other"
    }
}
