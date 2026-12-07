package com.yuka.musicplayer.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlaylistCreationSelectionTest {

    @Test
    fun multiSelectTakesPrecedenceOverSingleTrackAndDeduplicates() {
        val selected = listOf(
            File("/music/a.flac"),
            File("/music/b.flac"),
            File("/music/a.flac")
        )
        val result = resolvePendingPlaylistTrackPaths(
            selectedTracks = selected,
            singleTrack = File("/music/c.flac")
        )

        assertEquals(listOf("/music/a.flac", "/music/b.flac"), result)
    }

    @Test
    fun fallsBackToSingleTrackWhenMultiSelectIsEmpty() {
        val result = resolvePendingPlaylistTrackPaths(
            selectedTracks = emptyList(),
            singleTrack = File("/music/solo.flac")
        )

        assertEquals(listOf("/music/solo.flac"), result)
    }

    @Test
    fun returnsEmptyWhenNoPendingTracksExist() {
        val result = resolvePendingPlaylistTrackPaths(
            selectedTracks = emptyList(),
            singleTrack = null
        )

        assertTrue(result.isEmpty())
    }
}
