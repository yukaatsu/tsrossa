package com.yuka.musicplayer.util

import com.yuka.musicplayer.model.ScannedMusicItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ArtistNameNormalizerTest {

    private fun track(
        name: String,
        artist: String,
        albumArtist: String = "",
        album: String = "Test Album"
    ): ScannedMusicItem = ScannedMusicItem(
        file = File("/music/$name.flac"),
        isSupported = true,
        formatLabel = "FLAC",
        title = name,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        displayTitle = name,
        displayArtist = artist
    )

    @Test
    fun primaryArtistResolution_unifiesCollaborationsUnderSinglePrimaryArtist() {
        val corpus = listOf(
            track("1", artist = "Bring Me The Horizon"),
            track("2", artist = "Bring Me the Horizon, AURORA", albumArtist = "Bring Me the Horizon"),
            track("3", artist = "Bring Me The Horizon feat. BABYMETAL")
        )
        val ctx = ArtistNameNormalizer.buildCorpusContext(corpus)

        val r1 = ArtistNameNormalizer.resolveTrackArtists("", "Bring Me The Horizon", ctx)
        val r2 = ArtistNameNormalizer.resolveTrackArtists("Bring Me the Horizon", "Bring Me the Horizon, AURORA", ctx)
        val r3 = ArtistNameNormalizer.resolveTrackArtists("", "Bring Me The Horizon feat. BABYMETAL", ctx)

        assertEquals(r1.primaryKey, r2.primaryKey)
        assertEquals(r1.primaryKey, r3.primaryKey)
        assertEquals("bring me the horizon", r2.primaryKey)
        assertTrue(r2.featuredKeys.contains("aurora"))
        assertTrue(r3.featuredKeys.contains("babymetal"))
    }

    @Test
    fun protectedBandNamesAndPunctuation_areNeverSplit() {
        val protectedNames = listOf(
            "Tyler, The Creator",
            "Earth, Wind & Fire",
            "Simon & Garfunkel",
            "Above & Beyond",
            "AC/DC",
            "Charli XCX",
            "Florence + The Machine"
        )
        val corpus = protectedNames.mapIndexed { i, name -> track("p$i", artist = name, albumArtist = name) }
        val ctx = ArtistNameNormalizer.buildCorpusContext(corpus)

        protectedNames.forEach { name ->
            val resolved = ArtistNameNormalizer.resolveTrackArtists(name, name, ctx)
            assertEquals("Protected band '$name' must remain intact", name.lowercase(), resolved.primaryKey)
            assertTrue("Protected band '$name' should not produce fake featured entries", resolved.featuredArtists.isEmpty())
        }
    }

    @Test
    fun id3v24NullSeparatedAndAmpersandWithSoloArtist_handleGracefully() {
        val items = listOf(
            track("s1", artist = "Kenshi Yonezu", albumArtist = "Kenshi Yonezu"),
            track("s2", artist = "Kenshi Yonezu & Masaki Suda", albumArtist = ""),
            track("s3", artist = "YOASOBI\u0000Ayase\u0000ikura", albumArtist = "YOASOBI")
        )
        val ctx = ArtistNameNormalizer.buildCorpusContext(items)

        val rCollab = ArtistNameNormalizer.resolveTrackArtists("", items[1].artist, ctx)
        assertEquals("kenshi yonezu", rCollab.primaryKey)
        assertEquals(listOf("masaki suda"), rCollab.featuredKeys)

        val rNul = ArtistNameNormalizer.resolveTrackArtists(items[2].albumArtist, items[2].artist, ctx)
        assertEquals("yoasobi", rNul.primaryKey)
        assertEquals(listOf("ayase", "ikura"), rNul.featuredKeys)
    }

    @Test
    fun compilationVariousArtists_fallsBackToTrackArtistForArtistResolution() {
        val items = listOf(
            track("ost1", artist = "Radwimps", albumArtist = "Various Artists", album = "Your Name OST")
        )
        val ctx = ArtistNameNormalizer.buildCorpusContext(items)
        val resolved = ArtistNameNormalizer.resolveTrackArtists("Various Artists", "Radwimps", ctx)
        assertEquals("radwimps", resolved.primaryKey)
    }
}
