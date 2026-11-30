package com.yuka.musicplayer.ui.views

import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@Immutable
internal sealed interface LibrarySongListEntry {
    val stableKey: String

    @Immutable
    data class GroupHeader(
        override val stableKey: String,
        val label: String,
        val fastScrollLabel: String
    ) : LibrarySongListEntry

    @Immutable
    data class TrackEntry(
        override val stableKey: String,
        val item: ScannedMusicItem,
        val subtitle: String,
        val sourceIndex: Int
    ) : LibrarySongListEntry
}

internal object LibrarySortPresentation {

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

    fun formatGroupKey(item: ScannedMusicItem, field: SortField): String {
        return when (field) {
            SortField.TITLE -> firstAlphaHeader(item.displayTitle.ifBlank { item.title })
            SortField.ALBUM -> item.album.trim().ifBlank { "Unknown Album" }
            SortField.ARTIST -> item.displayArtist.ifBlank { item.artist }.trim().ifBlank { "Unknown Artist" }
            SortField.ALBUM_ARTIST -> item.albumArtist.ifBlank { item.displayArtist.ifBlank { item.artist } }
                .trim().ifBlank { "Unknown Artist" }
            SortField.GENRE -> item.genre.trim().ifBlank { "Unknown Genre" }
            SortField.COMPOSER -> item.composer.trim().ifBlank { "Unknown Composer" }
            SortField.YEAR -> if (item.year > 0) item.year.toString() else "Unknown Year"
            SortField.TRACK_NUMBER -> when {
                item.trackNumber <= 0 -> "Unnumbered"
                item.trackNumber <= 9 -> "Tracks 1–9"
                else -> {
                    val bucket = (item.trackNumber / 10) * 10
                    "Tracks $bucket–${bucket + 9}"
                }
            }
            SortField.DURATION -> when {
                item.durationMs <= 0L -> "Unknown Duration"
                item.durationMs < 120_000L -> "Under 2 min"
                item.durationMs < 300_000L -> "2 – 5 min"
                else -> "Over 5 min"
            }
            SortField.SIZE -> {
                val mb = item.fileSize / (1024.0 * 1024.0)
                when {
                    item.fileSize <= 0L -> "Unknown Size"
                    mb < 20.0 -> "Under 20 MB"
                    mb < 50.0 -> "20 – 50 MB"
                    else -> "Over 50 MB"
                }
            }
            SortField.DATE_ADDED -> formatMonthBucket(item.dateAdded)
            SortField.DATE_MODIFIED -> formatMonthBucket(item.dateModified)
        }
    }

    fun formatTrackSortSubtitle(item: ScannedMusicItem, field: SortField): String {
        val artist = item.displayArtist.ifBlank { item.artist }.trim()
        val album = item.album.trim()
        val fallbackSub = item.secondaryMetadata.ifBlank {
            if (artist.isNotEmpty() && album.isNotEmpty()) "$artist • $album" else artist
        }
        return when (field) {
            SortField.TITLE, SortField.ARTIST -> fallbackSub
            SortField.ALBUM -> listOfNotNull(album.ifEmpty { "Unknown Album" }, artist.ifEmpty { null }).joinToString(" • ")
            SortField.ALBUM_ARTIST -> listOfNotNull(
                item.albumArtist.ifBlank { artist }.ifEmpty { "Unknown Artist" },
                album.ifEmpty { null }
            ).joinToString(" • ")
            SortField.GENRE -> listOfNotNull(
                item.genre.ifBlank { "Unknown Genre" },
                artist.ifEmpty { null }
            ).joinToString(" • ")
            SortField.COMPOSER -> listOfNotNull(
                item.composer.ifBlank { "Unknown Composer" },
                artist.ifEmpty { null }
            ).joinToString(" • ")
            SortField.TRACK_NUMBER -> {
                val trackTag = if (item.trackNumber > 0) "Track ${item.trackNumber}" else "Unnumbered"
                listOfNotNull(trackTag, album.ifEmpty { artist }.ifEmpty { null }).joinToString(" • ")
            }
            SortField.DURATION -> listOfNotNull(
                formatDurationClock(item.durationMs),
                artist.ifEmpty { null }
            ).joinToString(" • ")
            SortField.YEAR -> listOfNotNull(
                if (item.year > 0) item.year.toString() else "Unknown Year",
                artist.ifEmpty { null }
            ).joinToString(" • ")
            SortField.SIZE -> listOfNotNull(
                ScannedMusicItem.formatSizeShort(item.fileSize),
                artist.ifEmpty { null }
            ).joinToString(" • ")
            SortField.DATE_ADDED -> listOfNotNull(
                formatDateShort(item.dateAdded),
                artist.ifEmpty { null }
            ).joinToString(" • ")
            SortField.DATE_MODIFIED -> listOfNotNull(
                formatDateShort(item.dateModified),
                artist.ifEmpty { null }
            ).joinToString(" • ")
        }
    }

    fun formatFastScrollLabel(item: ScannedMusicItem, field: SortField): String {
        return when (field) {
            SortField.TITLE -> firstAlphaHeader(item.displayTitle.ifBlank { item.title })
            SortField.ARTIST -> firstAlphaHeader(item.displayArtist.ifBlank { item.artist.ifBlank { item.title } })
            SortField.ALBUM -> firstAlphaHeader(item.album.ifBlank { item.displayTitle })
            SortField.ALBUM_ARTIST -> firstAlphaHeader(item.albumArtist.ifBlank { item.displayArtist.ifBlank { item.displayTitle } })
            SortField.GENRE -> firstAlphaHeader(item.genre.ifBlank { item.displayTitle })
            SortField.COMPOSER -> firstAlphaHeader(item.composer.ifBlank { item.displayTitle })
            SortField.TRACK_NUMBER -> if (item.trackNumber > 0) "#${item.trackNumber}" else "#"
            SortField.DURATION -> if (item.durationMs > 0L) "${(item.durationMs / 60_000L).coerceAtLeast(1)}m" else "0m"
            SortField.YEAR -> if (item.year > 0) item.year.toString() else "—"
            SortField.SIZE -> {
                val mb = (item.fileSize / (1024L * 1024L))
                if (mb > 0L) "${mb}M" else "<1M"
            }
            SortField.DATE_ADDED -> formatYearOrDash(item.dateAdded)
            SortField.DATE_MODIFIED -> formatYearOrDash(item.dateModified)
        }
    }

    fun buildFlatLibraryEntries(
        items: List<ScannedMusicItem>,
        sortField: SortField
    ): List<LibrarySongListEntry> {
        if (items.isEmpty()) return emptyList()
        val entries = ArrayList<LibrarySongListEntry>(items.size + 32)
        var prevGroupKey: String? = null
        items.forEachIndexed { index, item ->
            val groupKey = formatGroupKey(item, sortField)
            if (index == 0 || groupKey != prevGroupKey) {
                entries.add(
                    LibrarySongListEntry.GroupHeader(
                        stableKey = "hdr_${sortField.name}_${entries.size}_$groupKey",
                        label = groupKey,
                        fastScrollLabel = formatFastScrollLabel(item, sortField)
                    )
                )
                prevGroupKey = groupKey
            }
            entries.add(
                LibrarySongListEntry.TrackEntry(
                    stableKey = item.filePath,
                    item = item,
                    subtitle = formatTrackSortSubtitle(item, sortField),
                    sourceIndex = index
                )
            )
        }
        return entries
    }

    private fun firstAlphaHeader(raw: String): String {
        val c = raw.trimStart().firstOrNull { it.isLetter() }?.uppercaseChar()
        return if (c != null) c.toString() else "#"
    }

    private fun toEpochMillis(rawTimestamp: Long): Long = when {
        rawTimestamp <= 0L -> 0L
        rawTimestamp < 10_000_000_000L -> rawTimestamp * 1000L
        else -> rawTimestamp
    }

    private fun formatMonthBucket(rawTimestamp: Long): String {
        val ms = toEpochMillis(rawTimestamp)
        if (ms <= 0L) return "Unknown Date"
        val bucketKey = ms / 1_800_000L
        return monthBucketCache.getOrPut(bucketKey) {
            synchronized(monthFormatLock) { monthFormatter.format(Date(ms)) }
        }
    }

    private fun formatDateShort(rawTimestamp: Long): String {
        val ms = toEpochMillis(rawTimestamp)
        if (ms <= 0L) return "Unknown Date"
        val bucketKey = ms / 1_800_000L
        return shortDateCache.getOrPut(bucketKey) {
            synchronized(shortDateLock) { shortDateFormatter.format(Date(ms)) }
        }
    }

    private fun formatYearOrDash(rawTimestamp: Long): String {
        val ms = toEpochMillis(rawTimestamp)
        if (ms <= 0L) return "—"
        val bucketKey = ms / 1_800_000L
        return yearCache.getOrPut(bucketKey) {
            synchronized(yearLock) { yearFormatter.format(Date(ms)) }
        }
    }

    private val monthBucketCache = ConcurrentHashMap<Long, String>(128)
    private val shortDateCache = ConcurrentHashMap<Long, String>(256)
    private val yearCache = ConcurrentHashMap<Long, String>(64)

    private val monthFormatLock = Any()
    private val monthFormatter = SimpleDateFormat("MMMM yyyy", Locale.US)

    private val shortDateLock = Any()
    private val shortDateFormatter = SimpleDateFormat("MMM d, yyyy", Locale.US)

    private val yearLock = Any()
    private val yearFormatter = SimpleDateFormat("yyyy", Locale.US)
}
