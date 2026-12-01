package com.yuka.musicplayer.ui.views.library

import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.SortField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class LibrarySortPresentationTest {

    private fun item(
        title: String = "Brave Shine",
        artist: String = "Aimer",
        album: String = "Dawn",
        year: Int = 2015,
        durationMs: Long = 232_000L,
        fileSize: Long = 28L * 1024L * 1024L,
        trackNumber: Int = 3,
        genre: String = "J-Pop",
        dateAdded: Long = 1_710_000_000L
    ): ScannedMusicItem = ScannedMusicItem(
        file = File("/music/$title.flac"),
        isSupported = true,
        formatLabel = "FLAC",
        title = title,
        displayTitle = title,
        artist = artist,
        displayArtist = artist,
        album = album,
        year = year,
        durationMs = durationMs,
        fileSize = fileSize,
        trackNumber = trackNumber,
        genre = genre,
        dateAdded = dateAdded,
        dateModified = dateAdded
    )

    @Test
    fun formatGroupKey_handlesAllTwelveSortFieldsCleanly() {
        val track = item()
        assertEquals("B", LibrarySortPresentation.formatGroupKey(track, SortField.TITLE))
        assertEquals("Dawn", LibrarySortPresentation.formatGroupKey(track, SortField.ALBUM))
        assertEquals("Aimer", LibrarySortPresentation.formatGroupKey(track, SortField.ARTIST))
        assertEquals("2015", LibrarySortPresentation.formatGroupKey(track, SortField.YEAR))
        assertEquals("2 – 5 min", LibrarySortPresentation.formatGroupKey(track, SortField.DURATION))
        assertEquals("20 – 50 MB", LibrarySortPresentation.formatGroupKey(track, SortField.SIZE))
        assertEquals("Tracks 1–9", LibrarySortPresentation.formatGroupKey(track, SortField.TRACK_NUMBER))
        assertEquals("J-Pop", LibrarySortPresentation.formatGroupKey(track, SortField.GENRE))
    }

    @Test
    fun formatTrackSortSubtitle_neverEmitsFlacCodecString() {
        val track = item()
        for (field in SortField.entries) {
            val subtitle = LibrarySortPresentation.formatTrackSortSubtitle(track, field)
            assertFalse("Subtitle for $field must not contain FLAC: $subtitle", subtitle.contains("FLAC", ignoreCase = true))
        }
        assertEquals("3:52 • Aimer", LibrarySortPresentation.formatTrackSortSubtitle(track, SortField.DURATION))
        assertEquals("2015 • Aimer", LibrarySortPresentation.formatTrackSortSubtitle(track, SortField.YEAR))
        assertEquals("28.0 MB • Aimer", LibrarySortPresentation.formatTrackSortSubtitle(track, SortField.SIZE))
    }

    @Test
    fun formatFastScrollLabel_adaptsToNumericAndAlphaFields() {
        val track = item()
        assertEquals("B", LibrarySortPresentation.formatFastScrollLabel(track, SortField.TITLE))
        assertEquals("2015", LibrarySortPresentation.formatFastScrollLabel(track, SortField.YEAR))
        assertEquals("3m", LibrarySortPresentation.formatFastScrollLabel(track, SortField.DURATION))
        assertEquals("28M", LibrarySortPresentation.formatFastScrollLabel(track, SortField.SIZE))
        assertEquals("#3", LibrarySortPresentation.formatFastScrollLabel(track, SortField.TRACK_NUMBER))
    }

    @Test
    fun buildFlatLibraryEntries_preservesOrderCountsUniqueKeysAndSourceIndices() {
        val trackA = item(title = "Alpha", artist = "Aimer")
        val trackB = item(title = "Aurora", artist = "Aimer")
        val trackC = item(title = "Brave", artist = "Lia")
        val items = listOf(trackA, trackB, trackC)

        val entries = LibrarySortPresentation.buildFlatLibraryEntries(items, SortField.TITLE)

        // Expected: Header("A"), Track(0), Track(1), Header("B"), Track(2)
        assertEquals(5, entries.size)
        val headerA = entries[0] as LibrarySongListEntry.GroupHeader
        assertEquals("A", headerA.label)
        assertEquals("A", headerA.fastScrollLabel)

        val entry0 = entries[1] as LibrarySongListEntry.TrackEntry
        val entry1 = entries[2] as LibrarySongListEntry.TrackEntry
        assertEquals(0, entry0.sourceIndex)
        assertEquals(1, entry1.sourceIndex)
        assertEquals(trackA.filePath, entry0.item.filePath)
        assertEquals(trackB.filePath, entry1.item.filePath)

        val headerB = entries[3] as LibrarySongListEntry.GroupHeader
        assertEquals("B", headerB.label)
        assertEquals("B", headerB.fastScrollLabel)

        val entry2 = entries[4] as LibrarySongListEntry.TrackEntry
        assertEquals(2, entry2.sourceIndex)
        assertEquals(trackC.filePath, entry2.item.filePath)

        val uniqueKeys = entries.map { it.stableKey }.toSet()
        assertEquals(entries.size, uniqueKeys.size)
    }

    @Test
    fun createWithPrecomputedDisplay_omitsBreadcrumbAndUnknownAlbumInSecondaryMetadata() {
        val noAlbumItem = ScannedMusicItem.createWithPrecomputedDisplay(
            file = File("/music/Artist/Folder/track.flac"),
            isSupported = true,
            formatLabel = "FLAC",
            breadcrumb = "Artist / Folder",
            title = "Song Name",
            artist = "Real Artist",
            album = "Unknown Album",
            albumArtist = "Ignored Album Artist",
            genre = "",
            trackNumber = 1,
            durationMs = 120_000L,
            year = 2024,
            composer = "",
            fileSize = 1024L,
            dateAdded = 1L,
            dateModified = 1L
        )
        assertEquals("Real Artist", noAlbumItem.secondaryMetadata)
    }
}
