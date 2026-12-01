package com.yuka.musicplayer.model

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogAndPlaylistSortTest {

    private fun dummyTrack(path: String) = ScannedMusicItem(
        file = File(path),
        isSupported = true,
        formatLabel = "FLAC",
        title = path,
        artist = "Artist",
        album = "Album"
    )

    @Test
    fun sortAlbumsHandlesNameArtistYearWithMissingLastAndTrackCount() {
        val a1 = AlbumCatalogEntry(
            albumKey = "k1",
            albumName = "Zeta",
            artistName = "Beta",
            artistKey = "beta",
            year = 2020,
            tracks = listOf(dummyTrack("/a/1.flac"))
        )
        val a2 = AlbumCatalogEntry(
            albumKey = "k2",
            albumName = "Alpha",
            artistName = "Gamma",
            artistKey = "gamma",
            year = 0,
            tracks = listOf(dummyTrack("/b/1.flac"), dummyTrack("/b/2.flac"), dummyTrack("/b/3.flac"))
        )
        val a3 = AlbumCatalogEntry(
            albumKey = "k3",
            albumName = "Mid",
            artistName = "Alpha",
            artistKey = "alpha",
            year = 2015,
            tracks = listOf(dummyTrack("/c/1.flac"), dummyTrack("/c/2.flac"))
        )
        val list = listOf(a1, a2, a3)

        assertEquals(listOf("k2", "k3", "k1"), sortAlbums(list, AlbumSortField.NAME, SortOrder.ASCENDING).map { it.albumKey })
        assertEquals(listOf("k1", "k3", "k2"), sortAlbums(list, AlbumSortField.NAME, SortOrder.DESCENDING).map { it.albumKey })
        assertEquals(listOf("k3", "k1", "k2"), sortAlbums(list, AlbumSortField.ARTIST, SortOrder.ASCENDING).map { it.albumKey })
        assertEquals(listOf("k3", "k1", "k2"), sortAlbums(list, AlbumSortField.YEAR, SortOrder.ASCENDING).map { it.albumKey })
        assertEquals(listOf("k1", "k3", "k2"), sortAlbums(list, AlbumSortField.YEAR, SortOrder.DESCENDING).map { it.albumKey })
        assertEquals(listOf("k2", "k3", "k1"), sortAlbums(list, AlbumSortField.TRACK_COUNT, SortOrder.DESCENDING).map { it.albumKey })
    }

    @Test
    fun sortArtistsHandlesNameAlbumCountAndTrackCount() {
        val r1 = ArtistCatalogEntry(
            artistKey = "a1",
            displayName = "Miles Davis",
            tracks = listOf(dummyTrack("/1.flac")),
            albumKeys = listOf("al1", "al2", "al3")
        )
        val r2 = ArtistCatalogEntry(
            artistKey = "a2",
            displayName = "Ado",
            tracks = listOf(dummyTrack("/2.flac"), dummyTrack("/3.flac"), dummyTrack("/4.flac")),
            albumKeys = listOf("al4")
        )
        val list = listOf(r1, r2)

        assertEquals(listOf("a2", "a1"), sortArtists(list, ArtistSortField.NAME, SortOrder.ASCENDING).map { it.artistKey })
        assertEquals(listOf("a2", "a1"), sortArtists(list, ArtistSortField.ALBUM_COUNT, SortOrder.ASCENDING).map { it.artistKey })
        assertEquals(listOf("a1", "a2"), sortArtists(list, ArtistSortField.ALBUM_COUNT, SortOrder.DESCENDING).map { it.artistKey })
        assertEquals(listOf("a2", "a1"), sortArtists(list, ArtistSortField.TRACK_COUNT, SortOrder.DESCENDING).map { it.artistKey })
    }

    @Test
    fun sortPlaylistsPreservesPinnedOnTopThenAppliesFieldAndDirection() {
        val pinned = Playlist(
            id = "p-pin",
            name = "Zebra Pinned",
            trackPaths = listOf("/1.flac"),
            createdAt = 100L,
            isPinned = true
        )
        val oldMany = Playlist(
            id = "p-old",
            name = "Beta",
            trackPaths = listOf("/1.flac", "/2.flac", "/3.flac"),
            createdAt = 50L,
            isPinned = false
        )
        val newFew = Playlist(
            id = "p-new",
            name = "Alpha",
            trackPaths = listOf("/1.flac", "/2.flac"),
            createdAt = 300L,
            isPinned = false
        )
        val list = listOf(oldMany, newFew, pinned)

        assertEquals(
            listOf("p-pin", "p-new", "p-old"),
            sortPlaylists(list, PlaylistSortField.NAME, SortOrder.ASCENDING).map { it.id }
        )
        assertEquals(
            listOf("p-pin", "p-old", "p-new"),
            sortPlaylists(list, PlaylistSortField.TRACK_COUNT, SortOrder.DESCENDING).map { it.id }
        )
        assertEquals(
            listOf("p-pin", "p-new", "p-old"),
            sortPlaylists(list, PlaylistSortField.DATE_CREATED, SortOrder.DESCENDING).map { it.id }
        )
    }
}
