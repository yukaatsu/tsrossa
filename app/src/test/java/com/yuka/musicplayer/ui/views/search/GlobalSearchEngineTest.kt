package com.yuka.musicplayer.ui.views.search

import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.ScannedMusicItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun search_computesAllCategoriesRegardlessOfActiveTabAndSupportsAlbums() {
        val items = listOf(
            track("/music/Aimer/Dawn/BraveShine.flac", "Brave Shine", "Aimer", album = "Dawn"),
            track("/music/Jazz/KindOfBlue/SoWhat.flac", "So What", "Miles Davis", album = "Kind of Blue"),
            track("/music/Misc/Untitled.flac", "Untitled Jam", "Unknown Artist", album = "Unknown Album")
        )
        val albums = GlobalSearchEngine.buildAlbumIndex(items)
        val artists = GlobalSearchEngine.buildArtistIndex(items)
        val folders = GlobalSearchEngine.buildFolderIndex(items, "/music")
        val playlists = listOf(
            Playlist(id = "p1", name = "Aimer Favorites", trackPaths = listOf("/music/Aimer/Dawn/BraveShine.flac")),
            Playlist(id = "p2", name = "Night Jazz", trackPaths = emptyList())
        )

        // Excludes "Unknown Album" from album search index
        assertEquals(2, albums.size)
        assertTrue(albums.none { it.albumName.equals("Unknown Album", ignoreCase = true) })

        val allRes = GlobalSearchEngine.search(
            query = "Aimer",
            activeCategory = SearchCategoryTab.ALL,
            allTracks = items,
            albumIndex = albums,
            artistIndex = artists,
            folderIndex = folders,
            allPlaylists = playlists
        )
        assertEquals(1, allRes.songs.size)
        assertEquals(1, allRes.albums.size) // Album "Dawn" matches artist "Aimer"
        assertEquals("Dawn", allRes.albums.first().albumName)
        assertEquals(1, allRes.artists.size)
        assertEquals("Aimer", allRes.artists.first().artistName)
        assertEquals(1, allRes.playlists.size)
        assertEquals("Aimer Favorites", allRes.playlists.first().name)
        assertEquals(1, allRes.folders.size)

        val blankRes = GlobalSearchEngine.search(
            query = "   ",
            activeCategory = SearchCategoryTab.ALL,
            allTracks = items,
            albumIndex = albums,
            artistIndex = artists,
            folderIndex = folders,
            allPlaylists = playlists
        )
        assertTrue(blankRes.isEmpty)

        // Switching activeCategory preserves all counts for consistent tab pill badges (BUG-09)
        val onArtistsTab = GlobalSearchEngine.search(
            query = "Aimer",
            activeCategory = SearchCategoryTab.ARTISTS,
            allTracks = items,
            albumIndex = albums,
            artistIndex = artists,
            folderIndex = folders,
            allPlaylists = playlists
        )
        assertEquals(allRes.totalCount, onArtistsTab.countFor(SearchCategoryTab.ALL))
        assertEquals(1, onArtistsTab.countFor(SearchCategoryTab.SONGS))
        assertEquals(1, onArtistsTab.countFor(SearchCategoryTab.ALBUMS))
        assertEquals(1, onArtistsTab.countFor(SearchCategoryTab.ARTISTS))
        assertEquals(1, onArtistsTab.countFor(SearchCategoryTab.FOLDERS))
        assertEquals(1, onArtistsTab.countFor(SearchCategoryTab.PLAYLISTS))
        assertFalse(onArtistsTab.isEmptyFor(SearchCategoryTab.SONGS))
        assertFalse(onArtistsTab.isEmptyFor(SearchCategoryTab.ALBUMS))

        // Exact & fuzzy album search + dedicated catalog key & folder drilldown target
        val fuzzyAlbumRes = GlobalSearchEngine.search(
            query = "Kind of Blu",
            allTracks = items,
            albumIndex = albums,
            artistIndex = artists,
            folderIndex = folders,
            allPlaylists = playlists
        )
        assertEquals(1, fuzzyAlbumRes.albums.size)
        assertEquals("Kind of Blue", fuzzyAlbumRes.albums.first().albumName)
        assertTrue(fuzzyAlbumRes.albums.first().albumKey.isNotEmpty())
        assertTrue(allRes.artists.first().artistKey.isNotEmpty())
        assertTrue(fuzzyAlbumRes.isEmptyFor(SearchCategoryTab.PLAYLISTS))
        val folderTarget = SearchDrilldownTarget.Folder(allRes.folders.first())
        assertEquals("Dawn", folderTarget.folder.folderName)

        // Switching to ALBUMS retains only query-matching albums and reports no-match accurately
        val onAlbumsTab = GlobalSearchEngine.search(
            query = "Kind of Blu",
            activeCategory = SearchCategoryTab.ALBUMS,
            allTracks = items,
            albumIndex = albums,
            artistIndex = artists,
            folderIndex = folders,
            allPlaylists = playlists
        )
        assertEquals(1, onAlbumsTab.albums.size)
        assertEquals("Kind of Blue", onAlbumsTab.albums.first().albumName)
        assertFalse(onAlbumsTab.isEmptyFor(SearchCategoryTab.ALBUMS))
        assertTrue(onAlbumsTab.isEmptyFor(SearchCategoryTab.ARTISTS))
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
