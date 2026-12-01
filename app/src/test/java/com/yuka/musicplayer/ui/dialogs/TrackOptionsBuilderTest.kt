package com.yuka.musicplayer.ui.dialogs

import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.ViewState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackOptionsBuilderTest {

    @Test
    fun `resolvePlaybackSource maps viewState and playlist containment accurately`() {
        assertEquals(PlaybackSource.PLAYLIST, TrackOptionsBuilder.resolvePlaybackSource(ViewState.PLAYLIST, false))
        assertEquals(PlaybackSource.LIBRARY, TrackOptionsBuilder.resolvePlaybackSource(ViewState.LIBRARY, true))
        assertEquals(PlaybackSource.LIBRARY, TrackOptionsBuilder.resolvePlaybackSource(ViewState.FOLDERS, true))
        assertEquals(PlaybackSource.PLAYLIST, TrackOptionsBuilder.resolvePlaybackSource(ViewState.HOME, true))
        assertEquals(PlaybackSource.LIBRARY, TrackOptionsBuilder.resolvePlaybackSource(ViewState.HOME, false))
    }

    @Test
    fun `buildOptions includes remove from playlist only when in playlist view and not now playing`() {
        val inPlaylistSheet = TrackOptionsBuilder.buildOptions(
            inPlaylist = true,
            viewState = ViewState.PLAYLIST,
            openedFromNowPlaying = false,
            activePlaylistId = "pl_1",
            canRemoveFromPlaylist = true,
            canSelectMultiple = true
        )
        assertTrue(inPlaylistSheet.any { it.kind == TrackOptionKind.REMOVE_FROM_PLAYLIST })
        assertTrue(inPlaylistSheet.any { it.kind == TrackOptionKind.SELECT_MULTIPLE })

        val overviewPlaylistSheet = TrackOptionsBuilder.buildOptions(
            inPlaylist = true,
            viewState = ViewState.PLAYLIST,
            openedFromNowPlaying = false,
            activePlaylistId = null,
            canRemoveFromPlaylist = false,
            canSelectMultiple = true
        )
        assertFalse(overviewPlaylistSheet.any { it.kind == TrackOptionKind.SELECT_MULTIPLE })

        val fromNowPlaying = TrackOptionsBuilder.buildOptions(
            inPlaylist = true,
            viewState = ViewState.PLAYLIST,
            openedFromNowPlaying = true,
            activePlaylistId = "pl_1",
            canRemoveFromPlaylist = true,
            canSelectMultiple = true
        )
        assertFalse(fromNowPlaying.any { it.kind == TrackOptionKind.REMOVE_FROM_PLAYLIST })
        assertFalse(fromNowPlaying.any { it.kind == TrackOptionKind.SELECT_MULTIPLE })
    }

    @Test
    fun `buildOptions includes select multiple in library, folders, search, and browse overlays`() {
        val libraryOptions = TrackOptionsBuilder.buildOptions(
            inPlaylist = false,
            viewState = ViewState.LIBRARY,
            openedFromNowPlaying = false,
            activePlaylistId = null,
            canRemoveFromPlaylist = false,
            canSelectMultiple = true
        )
        assertTrue(libraryOptions.any { it.kind == TrackOptionKind.SELECT_MULTIPLE })
        assertEquals("Add to Playlist", libraryOptions.first { it.kind == TrackOptionKind.MANAGE_PLAYLIST }.title)

        val searchOptions = TrackOptionsBuilder.buildOptions(
            inPlaylist = false,
            viewState = ViewState.HOME,
            openedFromNowPlaying = false,
            activePlaylistId = null,
            canRemoveFromPlaylist = false,
            canSelectMultiple = true,
            isSearchOpen = true
        )
        assertTrue(searchOptions.any { it.kind == TrackOptionKind.SELECT_MULTIPLE })

        val catalogOverlayOptions = TrackOptionsBuilder.buildOptions(
            inPlaylist = false,
            viewState = ViewState.HOME,
            openedFromNowPlaying = false,
            activePlaylistId = null,
            canRemoveFromPlaylist = false,
            canSelectMultiple = true,
            isBrowseOverlayOpen = true
        )
        assertTrue(catalogOverlayOptions.any { it.kind == TrackOptionKind.SELECT_MULTIPLE })
    }
}
