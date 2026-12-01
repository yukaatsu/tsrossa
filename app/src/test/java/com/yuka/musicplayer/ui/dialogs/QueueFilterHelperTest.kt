package com.yuka.musicplayer.ui.dialogs

import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.util.FuzzySearchHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import com.yuka.musicplayer.ui.dialogs.queue.QueueFilterHelper

class QueueFilterHelperTest {

    @Test
    fun `resolveTrackDisplay uses scanned metadata when available`() {
        val file = File("/music/01 - fallback.flac")
        val scanned = ScannedMusicItem(
            file = file,
            isSupported = true,
            formatLabel = "FLAC",
            title = "Midnight City",
            artist = "M83",
            album = "Hurry Up"
        )

        val (title, artist) = QueueFilterHelper.resolveTrackDisplay(file, mapOf(file.absolutePath to scanned))

        assertEquals("Midnight City", title)
        assertEquals("M83", artist)
    }

    @Test
    fun `rankQueueFiles preserves original indices when filtering`() {
        val f0 = File("/music/01 - Alpha.flac")
        val f1 = File("/music/02 - Beta Song.flac")
        val f2 = File("/music/03 - Gamma.flac")
        val files = listOf(f0, f1, f2)

        val ranked = QueueFilterHelper.rankQueueFiles(
            files = files,
            prepared = FuzzySearchHelper.prepareQuery("Beta"),
            scannedItemsMap = emptyMap()
        )

        assertEquals(listOf(1 to f1), ranked)
    }

    @Test
    fun `rankQueueFiles returns all items in order when query is blank`() {
        val f0 = File("/music/a.flac")
        val f1 = File("/music/b.flac")

        val ranked = QueueFilterHelper.rankQueueFiles(
            files = listOf(f0, f1),
            prepared = FuzzySearchHelper.prepareQuery("   "),
            scannedItemsMap = emptyMap()
        )

        assertEquals(listOf(0 to f0, 1 to f1), ranked)
    }
}
