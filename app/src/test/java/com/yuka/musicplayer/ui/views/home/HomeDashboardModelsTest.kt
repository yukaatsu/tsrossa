package com.yuka.musicplayer.ui.views.home

import com.yuka.musicplayer.data.stats.AlbumStatEntry
import com.yuka.musicplayer.data.stats.DacStatEntry
import com.yuka.musicplayer.data.stats.PlaybackStatsSnapshot
import com.yuka.musicplayer.data.stats.TrackStatEntry
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.buildLibraryCatalogProjection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class HomeDashboardModelsTest {

    private fun fakeTrack(
        path: String,
        name: String,
        album: String = "Test Album",
        artist: String = "Test Artist",
        sampleRateHz: Int = 44100,
        bitDepth: Int = 16,
        formatLabel: String = "FLAC",
        dateAdded: Long = 100L,
        isSupported: Boolean = true
    ): ScannedMusicItem = ScannedMusicItem(
        file = File(path),
        isSupported = isSupported,
        formatLabel = formatLabel,
        title = name,
        displayTitle = name,
        artist = artist,
        displayArtist = artist,
        album = album,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        dateAdded = dateAdded,
        filePath = path,
        parentPath = File(path).parent ?: ""
    )

    @Test
    fun buildHomeFeaturedTracks_prioritizesHiResAndRespectsLimit() {
        val cd = fakeTrack("/music/cd.flac", "cd", sampleRateHz = 44100, bitDepth = 16, dateAdded = 900L)
        val hires = fakeTrack("/music/hires.flac", "hires", sampleRateHz = 96000, bitDepth = 24, dateAdded = 100L)
        val unsupported = fakeTrack("/music/bad.bin", "bad", isSupported = false, sampleRateHz = 192000, bitDepth = 24)

        val featured = buildHomeFeaturedTracks(listOf(cd, unsupported, hires), maxItems = 5)
        assertEquals(1, featured.size)
        assertEquals("hires", featured.first().title)
    }

    @Test
    fun buildHomeRecentTracks_sortsByDateAddedDescending() {
        val old = fakeTrack("/music/old.flac", "old", dateAdded = 10L)
        val newest = fakeTrack("/music/new.flac", "new", dateAdded = 500L)
        val recent = buildHomeRecentTracks(listOf(old, newest), maxItems = 4)
        assertEquals(listOf("new", "old"), recent.map { it.title })
    }

    @Test
    fun buildHomeAlbumGroups_groupsTracksAndFallsBackGracefullyWhenNoAlbumTag() {
        val a1 = fakeTrack("/music/t1.flac", "t1", album = "Blue Note", artist = "Miles", dateAdded = 1L)
        val a2 = fakeTrack("/music/t2.flac", "t2", album = "Blue Note", artist = "Miles", dateAdded = 2L)
        val untagged = fakeTrack("/music/t3.flac", "t3", album = "", artist = "Indie Solo", dateAdded = 3L)

        val groups = buildHomeAlbumGroups(listOf(a1, a2, untagged), maxItems = 10)
        assertEquals(2, groups.size)
        assertEquals("Blue Note", groups[0].albumName)
        assertEquals(2, groups[0].trackCount)
        assertEquals("Indie Solo", groups[1].albumName)
        assertEquals(1, groups[1].trackCount)
    }

    @Test
    fun buildHomeBentoState_aggregatesCountsQuickMixRecentAlbumsAndPinnedPlaylists() {
        val items = listOf(
            fakeTrack("/music/JPOP/t1.flac", "Idol", album = "The Book", artist = "YOASOBI", sampleRateHz = 96000, bitDepth = 24, dateAdded = 300L),
            fakeTrack("/music/JPOP/t2.flac", "Racing", album = "The Book", artist = "YOASOBI", sampleRateHz = 44100, bitDepth = 16, dateAdded = 200L),
            fakeTrack("/music/Jazz/t3.flac", "So What", album = "Kind of Blue", artist = "Miles Davis", dateAdded = 400L),
            fakeTrack("/music/Jazz/ignored.exe", "Bad", isSupported = false, dateAdded = 999L)
        )
        val playlists = listOf(
            Playlist(id = "p1", name = "Daily Mix", trackPaths = listOf("/music/JPOP/t1.flac"), isPinned = false),
            Playlist(id = "p2", name = "Favorites", trackPaths = listOf("/music/Jazz/t3.flac", "/music/JPOP/t2.flac"), isPinned = true)
        )

        val bento = buildHomeBentoState(scannedItems = items, playlists = playlists)
        assertEquals(3, bento.totalSongs)
        assertEquals(2, bento.folderCount)
        assertEquals(2, bento.playlistCount)
        assertEquals(1, bento.quickMixTracks.size) // hi-res prioritized cleanly
        assertEquals(listOf("So What", "Idol", "Racing"), bento.recentTracks.map { it.title })
        assertEquals("Favorites", bento.featuredPlaylists.first().name)
        assertEquals("The Book", bento.topAlbums.first().albumName)
        assertFalse(bento.hasListeningStats)
        assertTrue(bento.quickMixMoodLabel.isNotBlank())
    }

    @Test
    fun buildHomeBentoState_withLiveStatsRanksTopAlbumsAndUsesFirstSeenTimestamps() {
        val items = listOf(
            fakeTrack("/music/JPOP/t1.flac", "Idol", album = "The Book", artist = "YOASOBI", dateAdded = 100L),
            fakeTrack("/music/JPOP/t2.flac", "Racing", album = "The Book", artist = "YOASOBI", dateAdded = 100L),
            fakeTrack("/music/Jazz/t3.flac", "So What", album = "Kind of Blue", artist = "Miles Davis", dateAdded = 50L)
        )
        val catalog = buildLibraryCatalogProjection(items)
        val jazzAlbumKey = catalog.albums.first { it.albumName == "Kind of Blue" }.albumKey
        val jpopAlbumKey = catalog.albums.first { it.albumName == "The Book" }.albumKey

        val stats = PlaybackStatsSnapshot(
            totalPlays = 12,
            totalListenMs = 1_800_000L,
            topTracks = listOf(
                TrackStatEntry(
                    filePath = "/music/Jazz/t3.flac",
                    title = "So What",
                    artist = "Miles Davis",
                    album = "Kind of Blue",
                    albumKey = jazzAlbumKey,
                    primaryArtistKey = "miles davis",
                    playCount = 10,
                    totalListenMs = 1_500_000L,
                    lastPlayedAtMs = 9_000L
                )
            ),
            topAlbums = listOf(
                AlbumStatEntry(jazzAlbumKey, "Kind of Blue", "Miles Davis", playCount = 10, totalListenMs = 1_500_000L, coverTrackPath = "/music/Jazz/t3.flac", lastPlayedAtMs = 9_000L),
                AlbumStatEntry(jpopAlbumKey, "The Book", "YOASOBI", playCount = 2, totalListenMs = 300_000L, coverTrackPath = "/music/JPOP/t1.flac", lastPlayedAtMs = 8_000L)
            ),
            topDacs = listOf(
                DacStatEntry("dac_1", "FiiO KA13", 0x2972, 0x0047, sessionCount = 3, trackPlays = 12, totalListenMs = 1_800_000L, lastUsedAtMs = 9_000L)
            ),
            firstSeenMap = mapOf(
                "/music/Jazz/t3.flac" to 9_999L,
                "/music/JPOP/t1.flac" to 200L,
                "/music/JPOP/t2.flac" to 150L
            ),
            isEmpty = false
        )

        val liveBento = buildHomeBentoState(
            scannedItems = items,
            playlists = emptyList(),
            stats = stats,
            catalogProjection = catalog
        )
        assertTrue(liveBento.hasListeningStats)
        assertEquals(12, liveBento.totalPlays)
        assertEquals("FiiO KA13", liveBento.topDacName)
        assertEquals("So What", liveBento.mostPlayedTrack?.title)
        assertEquals("Kind of Blue", liveBento.topAlbums.first().albumName)
        assertEquals(10, liveBento.topAlbums.first().playCount)
        // Recently added ordered by library_first_seen rather than dateAdded
        assertEquals("So What", liveBento.recentTracks.first().title)
    }
}
