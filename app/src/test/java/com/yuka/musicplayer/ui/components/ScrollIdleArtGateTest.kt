package com.yuka.musicplayer.ui.components

import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollIdleArtGateTest {

    @Test
    fun shouldDeferArtworkLoad_defersWhileScrollingAndLoadsWhenIdle() {
        assertTrue(shouldDeferArtworkLoad(isListScrolling = true))
        assertFalse(shouldDeferArtworkLoad(isListScrolling = false))
    }

    @Test
    fun listThumbnailBatchCoordinator_deduplicatesAndDrainsPendingPathsCleanly() {
        AlbumArtThumbnailCache.clearCache()
        val coordinator = ListThumbnailBatchCoordinator()
        coordinator.registerMissing("", 100L)
        coordinator.registerMissing("/music/track_a.flac", 10L)
        coordinator.registerMissing("/music/track_b.flac", 20L)
        coordinator.registerMissing("/music/track_a.flac", 30L)

        val firstDrain = coordinator.drainPending()
        assertEquals(2, firstDrain.size)
        assertEquals("/music/track_b.flac" to 20L, firstDrain[0])
        assertEquals("/music/track_a.flac" to 30L, firstDrain[1])
        assertTrue(coordinator.drainPending().isEmpty())
    }
}
