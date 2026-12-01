package com.yuka.musicplayer.audio

import com.yuka.musicplayer.model.PlaybackSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PlaybackSessionStoreTest {

    @Test
    fun `state updates atomically and resetSession clears playback and queue`() {
        val store = PlaybackSessionStore()
        assertFalse(store.current.isPlaying)
        assertFalse(store.current.isDacConnected)

        val queued = File("/music/track1.flac")
        store.update {
            it.copy(
                isPlaying = true,
                isDacConnected = true,
                currentPlaybackSource = PlaybackSource.PLAYLIST,
                activePlayingPlaylistId = "pl_1",
                playlistPaths = listOf(queued.absolutePath),
                priorityQueue = listOf(queued)
            )
        }

        val updated = store.state.value
        assertTrue(updated.isPlaying)
        assertTrue(updated.isDacConnected)
        assertEquals(PlaybackSource.PLAYLIST, updated.currentPlaybackSource)
        assertEquals("pl_1", updated.activePlayingPlaylistId)
        assertEquals(1, updated.priorityQueue.size)

        store.resetSession()
        val afterReset = store.state.value
        assertFalse(afterReset.isPlaying)
        assertFalse(afterReset.isDacConnected)
        assertNull(afterReset.currentTrack)
        assertTrue(afterReset.priorityQueue.isEmpty())
    }

    @Test
    fun `emitEvent dispatches buffered SharedFlow UI events`() = runBlocking {
        val store = PlaybackSessionStore()
        var received: PlaybackUiEvent? = null
        val job = launch {
            received = store.events.first()
        }
        // Let collector subscribe before emitting
        kotlinx.coroutines.yield()
        store.emitEvent(PlaybackUiEvent.ToastMessage("DAC connected", isLong = false))
        job.join()

        assertEquals(PlaybackUiEvent.ToastMessage("DAC connected", isLong = false), received)
    }
}
