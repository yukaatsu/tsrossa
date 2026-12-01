package com.yuka.musicplayer.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LibraryCatalogIndexerTest {

    private fun item(
        path: String,
        artist: String,
        albumArtist: String = "",
        album: String = "",
        trackNumber: Int = 0,
        year: Int = 2024,
        isSupported: Boolean = true
    ): ScannedMusicItem = ScannedMusicItem(
        file = File(path),
        isSupported = isSupported,
        formatLabel = "FLAC",
        title = path.substringAfterLast('/'),
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        trackNumber = trackNumber,
        year = year,
        displayTitle = path.substringAfterLast('/'),
        displayArtist = artist
    )

    @Test
    fun indexer_mergesBmthCollaborationsFiltersUnsupportedAndBuildsAppearsOn() {
        val items = listOf(
            item("/music/a/1.flac", artist = "Bring Me The Horizon", album = "Post Human", trackNumber = 1),
            item("/music/a/2.flac", artist = "Bring Me the Horizon, AURORA", albumArtist = "Bring Me the Horizon", album = "Post Human", trackNumber = 2),
            item("/music/b/1.flac", artist = "AURORA", album = "What Happened To The Heart?", trackNumber = 1),
            item("/music/c/noise.mp3", artist = "", album = "", isSupported = false)
        )

        val catalog = buildLibraryCatalogProjection(items)

        // Unsupported file must not create a fake "Unknown Artist" entry
        assertFalse(catalog.artistByKey.containsKey("unknown artist"))
        assertEquals(2, catalog.artists.size)

        val bmth = catalog.artistByKey["bring me the horizon"]
        assertNotNull(bmth)
        assertEquals(2, bmth!!.trackCount)
        assertEquals(1, bmth.albumCount)

        // AURORA appears on BMTH's track because AURORA also exists as a primary artist
        val aurora = catalog.artistByKey["aurora"]
        assertNotNull(aurora)
        assertEquals(1, aurora!!.trackCount)
        assertEquals(1, aurora.appearsOnTracks.size)
        assertEquals("/music/a/2.flac", aurora.appearsOnTracks.first().filePath)
    }

    @Test
    fun indexer_preservesVariousArtistsCompilationAlbumsWithoutPollutingArtistsDirectory() {
        val items = listOf(
            item("/music/ost/03.flac", artist = "Artist Gamma", albumArtist = "Various Artists", album = "Anime OST", trackNumber = 3),
            item("/music/ost/01.flac", artist = "Artist Alpha", albumArtist = "Various Artists", album = "Anime OST", trackNumber = 1),
            item("/music/ost/02.flac", artist = "Artist Beta", albumArtist = "Various Artists", album = "Anime OST", trackNumber = 2)
        )

        val catalog = buildLibraryCatalogProjection(items)

        assertFalse(catalog.artistByKey.containsKey("various artists"))
        assertEquals(3, catalog.artists.size)
        assertEquals(1, catalog.albums.size)

        val ost = catalog.albums.first()
        assertTrue(ost.isCompilation)
        assertEquals("Various Artists", ost.artistName)
        assertEquals(listOf(1, 2, 3), ost.tracks.map { it.trackNumber })
    }
}
