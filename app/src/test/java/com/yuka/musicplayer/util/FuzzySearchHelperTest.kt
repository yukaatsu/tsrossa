package com.yuka.musicplayer.util

import com.yuka.musicplayer.model.ScannedMusicItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FuzzySearchHelperTest {

    private fun track(
        title: String,
        artist: String = "",
        album: String = "",
        albumArtist: String = "",
        genre: String = "",
        composer: String = "",
        filePath: String = "/storage/emulated/0/Music/$title.flac",
        breadcrumb: String = "",
        formatLabel: String = "FLAC"
    ): ScannedMusicItem {
        return ScannedMusicItem(
            file = File(filePath),
            isSupported = true,
            formatLabel = formatLabel,
            breadcrumb = breadcrumb,
            title = title,
            artist = artist,
            album = album,
            albumArtist = albumArtist,
            genre = genre,
            composer = composer,
            displayTitle = title,
            displayArtist = artist
        )
    }

    @Test
    fun testExactAndSubstringMatch() {
        assertTrue(FuzzySearchHelper.matches("Bohemian Rhapsody", "bohemian"))
        assertTrue(FuzzySearchHelper.matches("Bohemian Rhapsody", "RHAPSODY"))
        assertTrue(FuzzySearchHelper.matches("Hotel California", "calif"))
    }

    @Test
    fun testSubsequenceFuzzyMatch() {
        // "bhm" matches "Bohemian"
        assertTrue(FuzzySearchHelper.matches("Bohemian Rhapsody", "bhm"))
        // "clfrn" matches "California"
        assertTrue(FuzzySearchHelper.matches("Hotel California", "clfrn"))
    }

    @Test
    fun testEmptyQueryAlwaysMatches() {
        assertTrue(FuzzySearchHelper.matches("Anything", ""))
        assertTrue(FuzzySearchHelper.matches("Anything", "   "))
    }

    @Test
    fun testUnrelatedQueryDoesNotMatch() {
        assertFalse(FuzzySearchHelper.matches("Bohemian Rhapsody", "metallica"))
        assertFalse(FuzzySearchHelper.matches("Stairway to Heaven", "xyz123"))
    }

    @Test
    fun testMultiFieldFuzzyMatch() {
        val fields = listOf("Stairway to Heaven", "Led Zeppelin", "Led Zeppelin IV", "Rock")
        assertTrue(FuzzySearchHelper.matchesAny(fields, "zep"))
        assertTrue(FuzzySearchHelper.matchesAny(fields, "heaven"))
        assertTrue(FuzzySearchHelper.matchesAny(fields, "stairway"))
        assertFalse(FuzzySearchHelper.matchesAny(fields, "queen"))
    }

    @Test
    fun testExactTrackTitleAlwaysRanksFirst() {
        val items = listOf(
            track("A Place Called Home", artist = "PJ Harvey"),
            track("Coming Home", artist = "Diddy"),
            track("Homecoming", artist = "Green Day"),
            track("Take Me Home", artist = "Phil Collins"),
            track("Home", artist = "Edward Sharpe")
        )

        val ranked = FuzzySearchHelper.rankTracks(items, "Home")
        assertEquals(5, ranked.size)
        assertEquals("Home", ranked[0].displayTitle)
        assertEquals("Homecoming", ranked[1].displayTitle)
    }

    @Test
    fun testNoFalsePositiveOnExactMultiWordTitles() {
        val bohemian = track(
            title = "Bohemian Rhapsody",
            artist = "Queen",
            album = "A Night at the Opera",
            albumArtist = "Queen",
            genre = "Classic Rock",
            composer = "Freddie Mercury",
            filePath = "/storage/emulated/0/Music/Rock/Classic/01 - Queen - Bohemian Rhapsody.flac",
            breadcrumb = "Rock/Classic",
            formatLabel = "FLAC"
        )

        assertTrue(FuzzySearchHelper.rankTracks(listOf(bohemian), "In The End").isEmpty())
        assertTrue(FuzzySearchHelper.rankTracks(listOf(bohemian), "Dark Side").isEmpty())
        assertTrue(FuzzySearchHelper.rankTracks(listOf(bohemian), "Good Time").isEmpty())
        assertTrue(FuzzySearchHelper.rankTracks(listOf(bohemian), "Blue Bird").isEmpty())
    }

    @Test
    fun testNoExtensionOrFormatPollution() {
        val items = listOf(
            track("Bohemian Rhapsody", artist = "Queen", filePath = "/Music/Bohemian Rhapsody.flac"),
            track("Stairway to Heaven", artist = "Led Zeppelin", filePath = "/Music/Stairway to Heaven.flac"),
            track("La Vie En Rose", artist = "Édith Piaf", filePath = "/Music/La Vie En Rose.flac")
        )

        val laResults = FuzzySearchHelper.rankTracks(items, "La")
        assertEquals(listOf("La Vie En Rose"), laResults.map { it.displayTitle })

        val fullResults = FuzzySearchHelper.rankTracks(items, "La Vie En Rose")
        assertEquals(listOf("La Vie En Rose"), fullResults.map { it.displayTitle })
    }

    @Test
    fun testExplicitFormatQueryStillWorks() {
        val flacSong = track("Bohemian Rhapsody", artist = "Queen", formatLabel = "FLAC")
        val mp3NamedFlac = track("FLAC", artist = "Test Artist", formatLabel = "MP3")
        val mp3Other = track("Hotel California", artist = "Eagles", formatLabel = "MP3")

        val ranked = FuzzySearchHelper.rankTracks(listOf(flacSong, mp3NamedFlac, mp3Other), "FLAC")
        assertEquals(listOf("FLAC", "Bohemian Rhapsody"), ranked.map { it.displayTitle })
    }

    @Test
    fun testNoStoragePathPollution() {
        val path = "/storage/emulated/0/Music/Rock/Bohemian Rhapsody.flac"
        val preparedQueries = listOf("Soul", "Stage", "Store", "Team", "Same", "Late", "Muted")
        val fileNameWithoutExt = path.substringAfterLast('/').substringBeforeLast('.')

        for (q in preparedQueries) {
            val prepared = FuzzySearchHelper.prepareQuery(q)
            val res = FuzzySearchHelper.scoreTrackFallback(
                title = "Bohemian Rhapsody",
                artist = "Queen",
                fileNameWithoutExtension = fileNameWithoutExt,
                query = prepared
            )
            assertFalse("Unexpected match for path-noise query '$q'", res.isMatch)
        }
    }

    @Test
    fun testPunctuationAndApostropheNormalization() {
        val items = listOf(
            track("Other Song", artist = "Artist"),
            track("Merry Christmas, Please Don't Call", artist = "Bleachers"),
            track("Don’t Look Back", artist = "Boston")
        )

        val res1 = FuzzySearchHelper.rankTracks(items, "Merry Christmas Please Dont Call")
        assertEquals(listOf("Merry Christmas, Please Don't Call"), res1.map { it.displayTitle })

        val res2 = FuzzySearchHelper.rankTracks(items, "dont look back")
        assertEquals(listOf("Don’t Look Back"), res2.map { it.displayTitle })
    }

    @Test
    fun testDiacriticsAndJapaneseDakutenPreserved() {
        val cafe = track("Café del Mar", artist = "Energy 52")
        val gakkou = track("がっこう", artist = "Artist JP")
        val kakkou = track("かっこう", artist = "Artist JP")
        val karanokokoro = track("カラノココロ", artist = "Anly")
        val all = listOf(cafe, gakkou, kakkou, karanokokoro)

        assertEquals(listOf("Café del Mar"), FuzzySearchHelper.rankTracks(all, "cafe").map { it.displayTitle })
        assertEquals(listOf("Café del Mar"), FuzzySearchHelper.rankTracks(all, "café").map { it.displayTitle })
        assertEquals(listOf("がっこう"), FuzzySearchHelper.rankTracks(all, "がっこう").map { it.displayTitle })
        assertEquals(listOf("カラノココロ"), FuzzySearchHelper.rankTracks(all, "カラノココロ").map { it.displayTitle })
    }

    @Test
    fun testCrossFieldMultiTokenSearch() {
        val items = listOf(
            track("Stairway to Heaven", artist = "Led Zeppelin"),
            track("Bohemian Rhapsody", artist = "Queen")
        )

        assertEquals(listOf("Bohemian Rhapsody"), FuzzySearchHelper.rankTracks(items, "Queen Bohemian").map { it.displayTitle })
        assertEquals(listOf("Bohemian Rhapsody"), FuzzySearchHelper.rankTracks(items, "bohemian queen").map { it.displayTitle })
    }

    @Test
    fun testAcronymAndWordAbbreviationFallback() {
        val items = listOf(
            track("Drown", artist = "Bring Me The Horizon"),
            track("Bohemian Rhapsody", artist = "Queen"),
            track("Hotel California", artist = "Eagles")
        )

        assertEquals(listOf("Drown"), FuzzySearchHelper.rankTracks(items, "bmth").map { it.displayTitle })
        assertEquals(listOf("Bohemian Rhapsody"), FuzzySearchHelper.rankTracks(items, "bhm").map { it.displayTitle })
        assertEquals(listOf("Hotel California"), FuzzySearchHelper.rankTracks(items, "clfrn").map { it.displayTitle })
    }

    @Test
    fun testAdaptivePrecisionGatePrunesFuzzyWhenDirectExists() {
        val items = listOf(
            track("Bohemian Rhapsody", artist = "Queen"),
            track("BHM Beat", artist = "DJ Test")
        )

        val ranked = FuzzySearchHelper.rankTracks(items, "bhm")
        assertEquals(listOf("BHM Beat"), ranked.map { it.displayTitle })
    }

    @Test
    fun testTrailingWhitespaceHandledCleanly() {
        val items = listOf(
            track("Drown", artist = "Bring Me The Horizon"),
            track("Darkside", artist = "Alan Walker")
        )
        assertEquals(listOf("Drown"), FuzzySearchHelper.rankTracks(items, "  Drown   ").map { it.displayTitle })

        val folders = listOf("Pop", "Rock", "Jazz")
        val rankedFolders = FuzzySearchHelper.rankItems(folders, "Rock ") { name ->
            listOf(SearchScoringEngine.WeightedField(name, weight = 1.0, allowFuzzy = true))
        }
        assertEquals(listOf("Rock"), rankedFolders)
    }

    @Test
    fun testStableTieBreakingPreservesOriginalOrder() {
        val first = track("Track One", artist = "Queen", formatLabel = "FLAC")
        val second = track("Track Two", artist = "Queen", formatLabel = "FLAC")
        val ranked = FuzzySearchHelper.rankTracks(listOf(first, second), "Queen")
        assertEquals(listOf("Track One", "Track Two"), ranked.map { it.displayTitle })
    }

    @Test
    fun testFilterModalExactGenreRanksAboveLongerHighCountGenre() {
        val options = listOf("J-Pop" to 120, "K-Pop" to 80, "Pop" to 15, "Rock" to 40)
        val ranked = FuzzySearchHelper.rankItems(options, "Pop") { (label, _) ->
            listOf(SearchScoringEngine.WeightedField(label, weight = 1.0, allowFuzzy = false))
        }
        assertEquals(listOf("Pop" to 15, "J-Pop" to 120, "K-Pop" to 80), ranked)
    }

    @Test
    fun testTrackCacheInvalidatesWhenMetadataChanges() {
        FuzzySearchHelper.clearTrackIndexCache()
        val path = "/storage/emulated/0/Music/mutable_track.flac"
        val original = track("Old Title", artist = "Old Artist", filePath = path)
        assertEquals(listOf("Old Title"), FuzzySearchHelper.rankTracks(listOf(original), "Old Title").map { it.displayTitle })

        val updated = track("Through the Darkness", artist = "Nao Sato", filePath = path)
        assertTrue(FuzzySearchHelper.rankTracks(listOf(updated), "Old Title").isEmpty())
        assertEquals(listOf("Through the Darkness"), FuzzySearchHelper.rankTracks(listOf(updated), "Through the Darkness").map { it.displayTitle })
    }

    @Test
    fun testCrossFieldMultiTokenMatchesConsistentlyAcrossRepeatedQueries() {
        FuzzySearchHelper.clearTrackIndexCache()
        val bohemian = track("Bohemian Rhapsody", artist = "Queen", album = "A Night at the Opera")
        val query = FuzzySearchHelper.prepareQuery("Queen Bohemian")

        val coldResult = FuzzySearchHelper.scoreTrack(bohemian, query)
        val warmResult = FuzzySearchHelper.scoreTrack(bohemian, query)
        assertEquals(coldResult, warmResult)
        assertTrue(coldResult.isMatch)
        assertTrue(coldResult.isDirectMatch)
    }

    @Test
    fun testWarmCacheSearchPerformanceOnLargeLibrary() {
        FuzzySearchHelper.clearTrackIndexCache()
        val library = (0 until 1_000).map { i ->
            when (i) {
                777 -> track(
                    title = "Through the Darkness",
                    artist = "佐藤奈央, Colin & キャメロン",
                    album = "Resident Evil Requiem Original Soundtrack",
                    filePath = "/storage/emulated/0/Music/track_$i.flac"
                )
                888 -> track(
                    title = "Drown",
                    artist = "Bring Me The Horizon",
                    album = "That's the Spirit",
                    filePath = "/storage/emulated/0/Music/track_$i.flac"
                )
                else -> track(
                    title = "カラノココロ Sample Track $i",
                    artist = "Artist $i",
                    album = "Album $i",
                    filePath = "/storage/emulated/0/Music/track_$i.flac"
                )
            }
        }

        // Warm up cache once
        FuzzySearchHelper.rankTracks(library, "warm up")

        val startNs = System.nanoTime()
        val resMulti = FuzzySearchHelper.rankTracks(library, "Through the Darkness")
        val resSingle = FuzzySearchHelper.rankTracks(library, "Drown")
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0

        assertEquals(listOf("Through the Darkness"), resMulti.map { it.displayTitle })
        assertEquals(listOf("Drown"), resSingle.map { it.displayTitle })
        assertTrue("Warm cache queries on 1000 tracks should be fast (< 250ms JVM budget), took ${elapsedMs}ms", elapsedMs < 250.0)
    }
}
