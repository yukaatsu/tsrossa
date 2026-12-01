package com.yuka.musicplayer.ui.views

import com.yuka.musicplayer.model.ScannedMusicItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import com.yuka.musicplayer.ui.views.library.LibraryFilterAndFolderState

class LibraryFilterAndFolderStateTest {

    private fun track(
        path: String,
        artist: String = "",
        album: String = "",
        genre: String = "",
        year: Int = 0,
        format: String = "FLAC"
    ) = ScannedMusicItem(
        file = File(path),
        isSupported = true,
        formatLabel = format,
        title = File(path).nameWithoutExtension,
        artist = artist,
        album = album,
        genre = genre,
        year = year
    )

    @Test
    fun `filterAndRankAllSongs applies unknown fallbacks consistently across all 5 categories`() {
        val items = listOf(
            track("/m/a.flac", artist = "Aimer", genre = "J-Pop", album = "Sun", year = 2020, format = "FLAC"),
            track("/m/b.wav", artist = "", genre = "", album = "", year = 0, format = "WAV")
        )

        val unknownFiltered = LibraryFilterAndFolderState.filterAndRankAllSongs(
            scannedItems = items,
            searchQuery = "",
            filterArtist = "Unknown Artist",
            filterGenre = "Unknown Genre",
            filterAlbum = "Unknown Album",
            filterYear = "Unknown Year",
            filterFormat = "WAV"
        )
        assertEquals(listOf("/m/b.wav"), unknownFiltered.map { it.filePath })
    }

    @Test
    fun `isInsideSubfolder and buildBreadcrumbs handle root and nested paths`() {
        val root = File("/storage/emulated/0/Music")
        val nested = File("/storage/emulated/0/Music/Rock/Live")

        assertFalse(LibraryFilterAndFolderState.isInsideSubfolder(root, root))
        assertTrue(LibraryFilterAndFolderState.isInsideSubfolder(root, nested))
        assertEquals(
            listOf(root, File("/storage/emulated/0/Music/Rock"), nested),
            LibraryFilterAndFolderState.buildBreadcrumbs(root, nested)
        )
        assertEquals(
            File("/storage/emulated/0/Music/Rock"),
            LibraryFilterAndFolderState.resolveParentOrRoot(root, nested)
        )
        assertEquals(root, LibraryFilterAndFolderState.resolveParentOrRoot(root, File("/storage/emulated/0")))
    }

    @Test
    fun `computeFilterFacetCounts returns descending counts`() {
        val items = listOf(
            track("/m/1.flac", format = "FLAC"),
            track("/m/2.flac", format = "FLAC"),
            track("/m/3.wav", format = "WAV")
        )

        val facets = LibraryFilterAndFolderState.computeFilterFacetCounts(items, "Format")
        assertEquals(listOf("FLAC" to 2, "WAV" to 1), facets)
    }
}
