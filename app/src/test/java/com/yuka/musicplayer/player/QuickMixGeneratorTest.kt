package com.yuka.musicplayer.player

import com.yuka.musicplayer.model.ScannedMusicItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class QuickMixGeneratorTest {

    private fun track(
        path: String,
        title: String,
        artist: String = "Artist",
        genre: String = "",
        year: Int = 2022,
        bitDepth: Int = 16,
        sampleRateHz: Int = 44100
    ): ScannedMusicItem = ScannedMusicItem(
        file = File(path),
        isSupported = true,
        formatLabel = "FLAC",
        title = title,
        displayTitle = title,
        artist = artist,
        displayArtist = artist,
        genre = genre,
        year = year,
        bitDepth = bitDepth,
        sampleRateHz = sampleRateHz,
        filePath = path,
        parentPath = File(path).parent ?: ""
    )

    @Test
    fun normalizeGenreFamily_clustersSimilarTagsIntoUnifiedMoodFamilies() {
        assertEquals("J-Pop & City Pop", QuickMixGenerator.normalizeGenreFamily("City Pop"))
        assertEquals("J-Pop & City Pop", QuickMixGenerator.normalizeGenreFamily("Japanese Pop / J-Pop"))
        assertEquals("Rock & Indie", QuickMixGenerator.normalizeGenreFamily("Indie Rock"))
        assertEquals("Electronic & Synth", QuickMixGenerator.normalizeGenreFamily("Synthwave / EDM"))
        assertEquals("Jazz & Soul", QuickMixGenerator.normalizeGenreFamily("Fusion Jazz"))
    }

    @Test
    fun buildQuickMix_clustersDominantGenreAndRotatesOnRegenerateSeed() {
        val library = listOf(
            track("/m/jp1.flac", "Night Tempo", artist = "Tatsuro", genre = "City Pop", year = 1984),
            track("/m/jp2.flac", "Plastic Love", artist = "Mariya", genre = "City Pop", year = 1984),
            track("/m/jp3.flac", "Idol", artist = "YOASOBI", genre = "J-Pop", year = 2023),
            track("/m/jp4.flac", "Stay With Me", artist = "Miki", genre = "City Pop", year = 1980),
            track("/m/rk1.flac", "Neon Rock", artist = "Band A", genre = "Indie Rock", year = 2021),
            track("/m/rk2.flac", "Garage Beat", artist = "Band B", genre = "Rock", year = 2020),
            track("/m/rk3.flac", "Pulse Riot", artist = "Band C", genre = "J-Rock", year = 2021),
            track("/m/rk4.flac", "Fuzz Sky", artist = "Band D", genre = "Alt Rock", year = 2022),
            track("/m/hi1.flac", "Master DSD", artist = "Solo", genre = "Ambient", bitDepth = 24, sampleRateHz = 96000)
        )

        val mix0 = QuickMixGenerator.buildQuickMix(library, seed = 0, maxTracks = 6)
        val mix1 = QuickMixGenerator.buildQuickMix(library, seed = 1, maxTracks = 6)

        assertTrue(mix0.tracks.isNotEmpty())
        assertEquals(6, mix0.tracks.size)
        assertEquals(mix0.tracks.size, mix0.tracks.map { it.filePath }.distinct().size)
        assertNotEquals("Different seeds should rotate genre clusters when multiple exist", mix0.genreFamily, mix1.genreFamily)
        assertEquals(2, mix0.availableGenres.size)
    }

    @Test
    fun buildQuickMix_fallsBackGracefullyWhenNoGenreMetadataExists() {
        val library = listOf(
            track("/m/t1.flac", "A1", artist = "Miles", bitDepth = 24, sampleRateHz = 96000),
            track("/m/t2.flac", "A2", artist = "Miles"),
            track("/m/t3.flac", "A3", artist = "Miles"),
            track("/m/t4.flac", "A4", artist = "Coltrane")
        )
        val mix = QuickMixGenerator.buildQuickMix(library, seed = 0, maxTracks = 10)
        assertEquals(4, mix.tracks.size)
        assertTrue(mix.title.contains("Miles") || mix.title.contains("Mix"))
    }
}
