package com.yuka.musicplayer.ui.views.search

import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GlobalSearchEngineTest {

    private fun track(
        path: String,
        title: String,
        artist: String,
        album: String = "",
        trackNumber: Int = 0
    ): ScannedMusicItem {
        val f = File(path)
        return ScannedMusicItem(
            file = f,
            isSupported = true,
            formatLabel = "FLAC",
            title = title,
            artist = artist,
            album = album,
            trackNumber = trackNumber,
            displayTitle = title,
            displayArtist = artist,
            filePath = path,
            parentPath = f.parent ?: ""
        )
    }

    @Test
    fun buildArtistIndex_groupsCaseInsensitivelyAndCountsAlbums() {
        val items = listOf(
            track("/music/rad/t1.flac", "Zenzenzense", "RADWIMPS", album = "Your Name", trackNumber = 1),
            track("/music/rad/t2.flac", "Sparkle", "radwimps", album = "Your Name", trackNumber = 2),
            track("/music/rad/t3.flac", "Grand Escape", "RADWIMPS", album = "Weathering With You", trackNumber = 1),
            track("/music/misc/u1.flac", "Unknown Jam", "")
        )

        val artists = GlobalSearchEngine.buildArtistIndex(items)
        assertEquals(2, artists.size)
        assertEquals("RADWIMPS", artists[0].artistName)
        assertEquals(3, artists[0].trackCount)
        assertEquals(2, artists[0].albumCount)
        assertEquals("Unknown Artist", artists[1].artistName)
    }

    @Test
    fun buildFolderIndex_computesRelativePathsFromRoot() {
        val items = listOf(
            track("/storage/Music/JPOP/YOASOBI/Idol.flac", "Idol", "YOASOBI"),
            track("/storage/Music/JPOP/YOASOBI/Racing.flac", "Into The Night", "YOASOBI"),
            track("/storage/Music/Jazz/TakeFive.flac", "Take Five", "Dave Brubeck")
        )

        val folders = GlobalSearchEngine.buildFolderIndex(items, "/storage/Music")
        assertEquals(2, folders.size)
        assertEquals("Jazz", folders[0].folderName)
        assertEquals("Jazz", folders[0].relativePath)
        assertEquals("YOASOBI", folders[1].folderName)
        assertEquals("JPOP/YOASOBI", folders[1].relativePath)
        assertEquals(2, folders[1].trackCount)
    }

    @Test
    fun search_matchesAllFourCategoriesAndRespectsActiveTab() {
        val items = listOf(
            track("/music/Aimer/Dawn/BraveShine.flac", "Brave Shine", "Aimer", album = "Dawn"),
            track("/music/Jazz/KindOfBlue/SoWhat.flac", "So What", "Miles Davis", album = "Kind of Blue")
        )
        val artists = GlobalSearchEngine.buildArtistIndex(items)
        val folders = GlobalSearchEngine.buildFolderIndex(items, "/music")
        val playlists = listOf(
            Playlist(id = "p1", name = "Aimer Favorites", trackPaths = listOf("/music/Aimer/Dawn/BraveShine.flac")),
            Playlist(id = "p2", name = "Night Jazz", trackPaths = emptyList())
        )

        val allRes = GlobalSearchEngine.search(
            query = "Aimer",
            activeCategory = SearchCategoryTab.ALL,
            allTracks = items,
            artistIndex = artists,
            folderIndex = folders,
            allPlaylists = playlists
        )
        assertEquals(1, allRes.songs.size)
        assertEquals(1, allRes.artists.size)
        assertEquals("Aimer", allRes.artists.first().artistName)
        assertEquals(1, allRes.playlists.size)
        assertEquals("Aimer Favorites", allRes.playlists.first().name)
        // Folder relativePath "Aimer/Dawn" also matches "Aimer"
        assertEquals(1, allRes.folders.size)

        val blankRes = GlobalSearchEngine.search(
            query = "   ",
            activeCategory = SearchCategoryTab.ALL,
            allTracks = items,
            artistIndex = artists,
            folderIndex = folders,
            allPlaylists = playlists
        )
        assertTrue(blankRes.isEmpty)

        val artistsOnly = GlobalSearchEngine.search(
            query = "Aimer",
            activeCategory = SearchCategoryTab.ARTISTS,
            allTracks = items,
            artistIndex = artists,
            folderIndex = folders,
            allPlaylists = playlists
        )
        assertTrue(artistsOnly.songs.isEmpty())
        assertEquals(1, artistsOnly.artists.size)
        assertTrue(artistsOnly.folders.isEmpty())
        assertTrue(artistsOnly.playlists.isEmpty())
    }

    @Test
    fun resolveBackAction_prioritizesFocusThenDrilldownThenClose() {
        assertEquals(
            SearchBackAction.CLEAR_FOCUS,
            GlobalSearchEngine.resolveBackAction(hasActiveInputFocus = true, hasDrilldown = true)
        )
        assertEquals(
            SearchBackAction.CLOSE_DRILLDOWN,
            GlobalSearchEngine.resolveBackAction(hasActiveInputFocus = false, hasDrilldown = true)
        )
        assertEquals(
            SearchBackAction.CLOSE_SEARCH,
            GlobalSearchEngine.resolveBackAction(hasActiveInputFocus = false, hasDrilldown = false)
        )
    }
}
