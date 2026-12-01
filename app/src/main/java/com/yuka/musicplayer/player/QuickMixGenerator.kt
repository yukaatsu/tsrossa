package com.yuka.musicplayer.player

import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.model.ScannedMusicItem
import kotlin.math.roundToInt
import kotlin.random.Random

@Immutable
data class QuickMixResult(
    val id: String,
    val title: String,
    val subtitle: String,
    val genreFamily: String,
    val availableGenres: List<String>,
    val tracks: List<ScannedMusicItem>,
    val generatedAtMs: Long
)

/**
 * Generates ephemeral, zero-disk-footprint smart mixes clustered around genre families,
 * shared artists/eras, and Hi-Res spice tracks.
 */
object QuickMixGenerator {

    private val GENERIC_FOLDER_NAMES = setOf(
        "music", "audio", "downloads", "download", "songs", "tracks", "library",
        "flac", "mp3", "alac", "wav", "hires", "hi-res", "0", "emulated", "storage"
    )

    internal fun matchKnownGenreFamily(rawGenre: String): String {
        val clean = rawGenre.trim().lowercase()
        if (clean.isEmpty()) return ""
        return when {
            "city pop" in clean || "j-pop" in clean || "jpop" in clean || "japanese pop" in clean || "k-pop" in clean || "kpop" in clean ->
                "J-Pop & City Pop"
            "anime" in clean || "anisong" in clean || "soundtrack" in clean || "ost" in clean || "game" in clean || "score" in clean ->
                "Anime & OST"
            "j-rock" in clean || "jrock" in clean || "indie" in clean || "alt" in clean || "rock" in clean || "metal" in clean || "punk" in clean ->
                "Rock & Indie"
            "edm" in clean || "electronic" in clean || "house" in clean || "techno" in clean || "synth" in clean || "trance" in clean || "dnb" in clean ->
                "Electronic & Synth"
            "lofi" in clean || "lo-fi" in clean || "chill" in clean || "ambient" in clean || "downtempo" in clean ->
                "Chill & Lo-Fi"
            "jazz" in clean || "fusion" in clean || "blues" in clean || "soul" in clean || "funk" in clean ->
                "Jazz & Soul"
            "hip-hop" in clean || "hip hop" in clean || "rap" in clean || "trap" in clean || "r&b" in clean || "rnb" in clean ->
                "Hip-Hop & R&B"
            "classical" in clean || "orchestra" in clean || "piano" in clean || "acoustic" in clean || "instrumental" in clean ->
                "Classical & Acoustic"
            "pop" in clean -> "Pop & Vocal"
            else -> ""
        }
    }

    internal fun normalizeGenreFamily(rawGenre: String): String {
        val known = matchKnownGenreFamily(rawGenre)
        if (known.isNotEmpty()) return known
        val clean = rawGenre.trim().lowercase()
        if (clean.isEmpty()) return ""
        return clean.split(' ', '/', ',', ';')
            .firstOrNull { it.isNotBlank() }
            ?.replaceFirstChar { it.uppercase() }
            .orEmpty()
    }

    private fun resolveTrackFamily(track: ScannedMusicItem): String {
        val fromTag = normalizeGenreFamily(track.genre)
        if (fromTag.isNotEmpty()) return fromTag
        val parentFolder = track.file.parentFile?.name?.trim().orEmpty()
        if (parentFolder.isNotEmpty() && parentFolder.lowercase() !in GENERIC_FOLDER_NAMES) {
            val fromFolder = matchKnownGenreFamily(parentFolder)
            if (fromFolder.isNotEmpty()) return fromFolder
        }
        return ""
    }

    internal fun listAvailableGenreFamilies(scannedItems: List<ScannedMusicItem>): List<String> {
        return scannedItems.asSequence()
            .filter { it.isSupported }
            .map { resolveTrackFamily(it) }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .filter { it.value >= 2 }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }
            .take(8)
    }

    internal fun peekMoodLabel(scannedItems: List<ScannedMusicItem>): String {
        val topFamily = listAvailableGenreFamilies(scannedItems).firstOrNull()
        return if (!topFamily.isNullOrBlank()) {
            topFamily.uppercase()
        } else {
            val hasHiRes = scannedItems.any { it.isSupported && (it.bitDepth >= 24 || it.sampleRateHz > 48_000) }
            if (hasHiRes) "HI-RES SELECTION" else "LIBRARY SHUFFLE"
        }
    }

    fun buildQuickMix(
        scannedItems: List<ScannedMusicItem>,
        favoritePaths: Set<String> = emptySet(),
        seed: Int = 0,
        preferredGenreFamily: String? = null,
        maxTracks: Int = 20,
        nowMs: Long = System.currentTimeMillis()
    ): QuickMixResult {
        val supported = scannedItems.filter { it.isSupported }
        if (supported.isEmpty()) {
            return QuickMixResult(
                id = "quick_mix_empty",
                title = "Quick Mix",
                subtitle = "Scan music to build a mix",
                genreFamily = "Library",
                availableGenres = emptyList(),
                tracks = emptyList(),
                generatedAtMs = nowMs
            )
        }

        val cappedLimit = maxTracks.coerceIn(1, supported.size)
        val familiesByTrack = supported.groupBy { resolveTrackFamily(it) }
            .filterKeys { it.isNotEmpty() }
        val sortedClusters = familiesByTrack.entries
            .filter { it.value.size >= 3 }
            .sortedWith(compareByDescending<Map.Entry<String, List<ScannedMusicItem>>> { it.value.size }.thenBy { it.key })
        val availableGenres = listAvailableGenreFamilies(supported)

        val rng = Random(seed.toLong() * 37L + supported.size.toLong() * 13L)

        // Fallback when library lacks rich genre metadata (< 3 tracks in any genre family)
        if (sortedClusters.isEmpty()) {
            val dominantArtistGroup = supported
                .map { it to it.displayArtist.ifBlank { it.artist }.trim() }
                .filter { it.second.isNotEmpty() }
                .groupBy { it.second.lowercase() }
                .values
                .maxByOrNull { it.size }
                ?.map { it.first }
                .orEmpty()

            val hiRes = supported.filter { it.bitDepth >= 24 || it.sampleRateHz > 48_000 }
            val chosenPool = LinkedHashSet<ScannedMusicItem>()
            if (dominantArtistGroup.size >= 2) {
                dominantArtistGroup.shuffled(rng).take((cappedLimit * 0.5f).roundToInt()).forEach { chosenPool.add(it) }
            }
            hiRes.shuffled(rng).take((cappedLimit * 0.35f).roundToInt()).forEach { chosenPool.add(it) }
            supported.filter { it.filePath in favoritePaths }.shuffled(rng).forEach {
                if (chosenPool.size < cappedLimit) chosenPool.add(it)
            }
            supported.shuffled(rng).forEach {
                if (chosenPool.size < cappedLimit) chosenPool.add(it)
            }

            val focusLabel = when {
                dominantArtistGroup.size >= 3 -> "${dominantArtistGroup.first().displayArtist.ifBlank { dominantArtistGroup.first().artist }} Radio"
                hiRes.size >= 3 -> "Audiophile Hi-Res Mix"
                else -> "Smart Discovery Mix"
            }
            val finalTracks = chosenPool.take(cappedLimit)
            return QuickMixResult(
                id = "quick_mix_$seed",
                title = focusLabel,
                subtitle = "${finalTracks.size} tracks • Curated session mix",
                genreFamily = if (hiRes.size >= 3) "Hi-Res" else "Discovery",
                availableGenres = availableGenres,
                tracks = finalTracks,
                generatedAtMs = nowMs
            )
        }

        val selectedCluster = if (!preferredGenreFamily.isNullOrBlank()) {
            sortedClusters.firstOrNull { it.key.equals(preferredGenreFamily, ignoreCase = true) }
                ?: sortedClusters[Math.floorMod(seed, sortedClusters.size)]
        } else {
            sortedClusters[Math.floorMod(seed, sortedClusters.size)]
        }

        val targetGenre = selectedCluster.key
        val corePool = selectedCluster.value
        val coreTarget = (cappedLimit * 0.65f).roundToInt().coerceAtLeast(1)

        val picked = LinkedHashSet<ScannedMusicItem>()
        corePool.sortedByDescending { it.filePath in favoritePaths }
            .shuffled(rng)
            .take(coreTarget)
            .forEach { picked.add(it) }

        // Adjacent tracks: same artists or nearby release years outside the core cluster
        val coreArtists = corePool.mapNotNull {
            it.displayArtist.ifBlank { it.artist }.trim().lowercase().takeIf { a -> a.isNotEmpty() }
        }.toSet()
        val coreYears = corePool.mapNotNull { yr -> yr.year.takeIf { it > 1900 } }.toSet()
        val adjacentTarget = (cappedLimit * 0.20f).roundToInt()

        val adjacentPool = supported.filter { item ->
            item !in picked && (
                item.displayArtist.ifBlank { item.artist }.trim().lowercase() in coreArtists ||
                    (item.year > 1900 && coreYears.any { y -> kotlin.math.abs(y - item.year) <= 3 })
                )
        }.shuffled(rng)
        adjacentPool.take(adjacentTarget).forEach { picked.add(it) }

        // Discovery / Hi-Res spice tracks
        val remainingNeeded = cappedLimit - picked.size
        if (remainingNeeded > 0) {
            val discoveryPool = supported.asSequence()
                .filter { it !in picked }
                .sortedByDescending {
                    (if (it.bitDepth >= 24 || it.sampleRateHz > 48_000) 2 else 0) +
                        (if (it.filePath in favoritePaths) 1 else 0)
                }
                .take(remainingNeeded * 3)
                .toList()
                .shuffled(rng)
            discoveryPool.take(remainingNeeded).forEach { picked.add(it) }
        }

        val finalTracks = picked.toList().shuffled(rng).take(cappedLimit)
        val mixSuffix = when (Math.floorMod(seed, 3)) {
            0 -> "Session"
            1 -> "Drift"
            else -> "Radio"
        }
        return QuickMixResult(
            id = "quick_mix_${targetGenre}_$seed",
            title = "$targetGenre $mixSuffix",
            subtitle = "${finalTracks.size} tracks • Curated from $targetGenre",
            genreFamily = targetGenre,
            availableGenres = availableGenres,
            tracks = finalTracks,
            generatedAtMs = nowMs
        )
    }
}
