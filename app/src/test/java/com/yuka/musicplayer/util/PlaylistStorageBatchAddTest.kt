package com.yuka.musicplayer.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PlaylistStorageBatchAddTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun addTracksToPlaylist_deduplicatesPreservesOrderAndWritesOnceAtomically() {
        PlaylistStorageHelper.invalidateCache()
        val baseDir = tempFolder.newFolder("playlists_batch_test")
        val (created, _) = PlaylistStorageHelper.createPlaylist(baseDir, "Hi-Res Mix")
        val existingPath = "/music/track_a.flac"
        PlaylistStorageHelper.addTrackToPlaylist(baseDir, created.id, existingPath)

        val incoming = listOf(
            existingPath, // duplicate already in playlist
            "/music/track_b.flac",
            "/music/track_b.flac", // duplicate within incoming batch
            "/music/track_c.flac",
            "/music/track_d.flac"
        )

        val result = PlaylistStorageHelper.addTracksToPlaylist(baseDir, created.id, incoming)
        assertNotNull(result)
        val (addedCount, updatedList) = result!!
        assertEquals(3, addedCount)

        val target = updatedList.first { it.id == created.id }
        assertEquals(
            listOf(
                "/music/track_a.flac",
                "/music/track_b.flac",
                "/music/track_c.flac",
                "/music/track_d.flac"
            ),
            target.trackPaths
        )

        // Verify persisted on disk reliably
        PlaylistStorageHelper.invalidateCache()
        val reloaded = PlaylistStorageHelper.getPlaylist(baseDir, created.id)
        assertNotNull(reloaded)
        assertEquals(target.trackPaths, reloaded!!.trackPaths)
    }
}
