package com.yuka.musicplayer.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModularBrowseRoutingTest {

    @Test
    fun albumOpenedFromHomeOrSearchOrStatsReturnsNullToOrigin() {
        val fromOrigin = LibraryBrowseDestination.AlbumDetail(
            albumKey = "album-home",
            returnTo = null
        )

        assertNull(resolveBrowseBackDestination(fromOrigin))
    }

    @Test
    fun albumOpenedFromDetachedAlbumsRootReturnsToAlbumsRoot() {
        val fromAlbumsRoot = LibraryBrowseDestination.AlbumDetail(
            albumKey = "album-root",
            returnTo = LibraryBrowseDestination.AlbumsRoot
        )

        assertEquals(LibraryBrowseDestination.AlbumsRoot, resolveBrowseBackDestination(fromAlbumsRoot))
    }

    @Test
    fun albumOpenedFromArtistDetailReturnsToArtistAndThenOriginOrArtistsRoot() {
        val artistFromStats = LibraryBrowseDestination.ArtistDetail(
            artistKey = "artist-1",
            returnTo = null
        )
        val albumFromStatsArtist = LibraryBrowseDestination.AlbumDetail(
            albumKey = "album-1",
            returnTo = artistFromStats
        )

        val step1 = resolveBrowseBackDestination(albumFromStatsArtist)
        assertEquals(artistFromStats, step1)
        assertNull(resolveBrowseBackDestination(step1))

        val artistFromRoot = LibraryBrowseDestination.ArtistDetail(
            artistKey = "artist-2",
            returnTo = LibraryBrowseDestination.ArtistsRoot
        )
        val albumFromRootArtist = LibraryBrowseDestination.AlbumDetail(
            albumKey = "album-2",
            returnTo = artistFromRoot
        )

        val backToArtist = resolveBrowseBackDestination(albumFromRootArtist)
        assertEquals(artistFromRoot, backToArtist)
        assertEquals(LibraryBrowseDestination.ArtistsRoot, resolveBrowseBackDestination(backToArtist))
        assertNull(resolveBrowseBackDestination(LibraryBrowseDestination.ArtistsRoot))
    }

    @Test
    fun modalStateHolderEmbeddedCatalogKeysStartNullAndCanToggle() {
        val modalState = AppModalStateHolder(initialShowPermissionDialog = false)
        assertNull(modalState.embeddedArtistDetailKey)
        assertNull(modalState.embeddedAlbumDetailKey)

        modalState.embeddedArtistDetailKey = "artist-embedded"
        modalState.embeddedAlbumDetailKey = "album-embedded"
        assertEquals("artist-embedded", modalState.embeddedArtistDetailKey)
        assertEquals("album-embedded", modalState.embeddedAlbumDetailKey)
    }
}
