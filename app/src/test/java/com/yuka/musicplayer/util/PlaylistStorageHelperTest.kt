package com.yuka.musicplayer.util

import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.testing.FakeSharedPreferences
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class PlaylistStorageHelperTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testCreateAndLoadMultiplePlaylists() {
        val filesDir = tempFolder.newFolder("files")

        val (p1, list1) = PlaylistStorageHelper.createPlaylist(filesDir, "Favorites")
        assertEquals(1, list1.size)
        val (p2, list2) = PlaylistStorageHelper.createPlaylist(filesDir, "Workout")
        assertEquals(2, list2.size)

        val all = PlaylistStorageHelper.loadAllPlaylists(filesDir)
        assertEquals(2, all.size)
        assertTrue(all.any { it.name == "Favorites" })
        assertTrue(all.any { it.name == "Workout" })
    }

    @Test
    fun testAddAndRemoveTracksWithinSpecificPlaylist() {
        val filesDir = tempFolder.newFolder("files")

        val (p1, _) = PlaylistStorageHelper.createPlaylist(filesDir, "Chill")
        val (p2, _) = PlaylistStorageHelper.createPlaylist(filesDir, "Focus")

        val afterAdd1 = PlaylistStorageHelper.addTrackToPlaylist(filesDir, p1.id, "/sdcard/chill1.flac")
        assertNotNull(afterAdd1)
        val afterAdd2 = PlaylistStorageHelper.addTrackToPlaylist(filesDir, p2.id, "/sdcard/focus1.flac")
        assertNotNull(afterAdd2)

        val updatedP1 = afterAdd2?.firstOrNull { it.id == p1.id }
        val updatedP2 = afterAdd2?.firstOrNull { it.id == p2.id }

        assertEquals(listOf("/sdcard/chill1.flac"), updatedP1?.trackPaths)
        assertEquals(listOf("/sdcard/focus1.flac"), updatedP2?.trackPaths)

        // Remove from p1 should not affect p2
        val afterRemove = PlaylistStorageHelper.removeTrackFromPlaylist(filesDir, p1.id, "/sdcard/chill1.flac")
        assertNotNull(afterRemove)
        assertEquals(emptyList<String>(), afterRemove?.firstOrNull { it.id == p1.id }?.trackPaths)
        assertEquals(listOf("/sdcard/focus1.flac"), afterRemove?.firstOrNull { it.id == p2.id }?.trackPaths)

        // Swapped arguments (trackPath as playlistId) must safely return null without mutating p2
        val swappedMiss = PlaylistStorageHelper.removeTrackFromPlaylist(filesDir, "/sdcard/focus1.flac", p2.id)
        assertNull(swappedMiss)
    }

    @Test
    fun testRenameAndDeletePlaylist() {
        val filesDir = tempFolder.newFolder("files")

        val (p, _) = PlaylistStorageHelper.createPlaylist(filesDir, "Old Name")
        val renamedList = PlaylistStorageHelper.renamePlaylist(filesDir, p.id, "New Name")
        assertNotNull(renamedList)
        assertEquals("New Name", renamedList?.firstOrNull { it.id == p.id }?.name)

        val remainingList = PlaylistStorageHelper.deletePlaylist(filesDir, p.id)
        assertNotNull(remainingList)
        assertEquals(0, remainingList?.size)
        assertNull(PlaylistStorageHelper.getPlaylist(filesDir, p.id))
    }

    @Test
    fun testLegacyPlaylistResetWipesOldPlaylistTxt() {
        val filesDir = tempFolder.newFolder("files")
        val oldFile = File(filesDir, "playlist.txt").apply { writeText("/old/track.flac\n") }
        val fakePrefs = FakeSharedPreferences(mapOf("playlists_v2_migrated" to false))

        PlaylistStorageHelper.performOneTimeLegacyReset(filesDir, fakePrefs)

        assertFalse(oldFile.exists())
        assertTrue(fakePrefs.getBoolean("playlists_v2_migrated", false))
        assertTrue(fakePrefs.applied)
    }

    @Test
    fun testAtomicSaveAndCacheInvalidation() {
        val filesDir = tempFolder.newFolder("files")
        PlaylistStorageHelper.invalidateCache()

        val p = Playlist(name = "Atomic Test")
        val saved = PlaylistStorageHelper.saveAllPlaylists(filesDir, listOf(p))
        assertTrue(saved)

        val targetFile = File(filesDir, "playlists_v2.json")
        val tmpFile = File(filesDir, "playlists_v2.json.tmp")
        assertTrue(targetFile.exists())
        assertFalse(tmpFile.exists())

        // Cache verification
        val loaded = PlaylistStorageHelper.loadAllPlaylists(filesDir)
        assertEquals(1, loaded.size)
        assertEquals("Atomic Test", loaded[0].name)

        // Invalidate and reload
        PlaylistStorageHelper.invalidateCache()
        val reloaded = PlaylistStorageHelper.loadAllPlaylists(filesDir)
        assertEquals(1, reloaded.size)
        assertEquals("Atomic Test", reloaded[0].name)
    }
}

