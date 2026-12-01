package com.yuka.musicplayer.util

import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.util.SearchScoringEngine.MatchResult
import com.yuka.musicplayer.util.SearchScoringEngine.NormalizedFieldEntry
import com.yuka.musicplayer.util.SearchScoringEngine.PreparedQuery
import com.yuka.musicplayer.util.SearchScoringEngine.SCORE_EXACT_BASIC
import com.yuka.musicplayer.util.SearchScoringEngine.SCORE_EXACT_LOOSE
import com.yuka.musicplayer.util.SearchScoringEngine.SCORE_MULTI_TOKEN_SINGLE_FIELD
import com.yuka.musicplayer.util.SearchScoringEngine.SCORE_PREFIX
import com.yuka.musicplayer.util.SearchScoringEngine.WeightedField

/**
 * Bounded LRU pre-normalized track index and track-specific search scoring.
 */
object TrackSearchIndex {

    private data class NormalizedSegmentEntry(
        val basic: String,
        val loose: String
    )

    private data class PreparedTrackRecord(
        val cacheSignature: String,
        val semanticFields: List<NormalizedFieldEntry>,
        val breadcrumbSegments: List<NormalizedSegmentEntry>,
        val formatBasic: String,
        val formatLoose: String
    )

    private const val WEIGHT_TITLE = 1.00
    private const val WEIGHT_ARTIST = 0.78
    private const val WEIGHT_ALBUM = 0.62
    private const val WEIGHT_FILENAME = 0.55
    private const val WEIGHT_SECONDARY_TAG = 0.42
    private const val WEIGHT_BREADCRUMB = 0.30
    private const val WEIGHT_FORMAT = 0.25

    private const val MAX_TRACK_CACHE_ENTRIES = 8_000
    private val trackRecordCache = BoundedLruCache<String, PreparedTrackRecord>(MAX_TRACK_CACHE_ENTRIES)

    fun clearTrackIndexCache() {
        trackRecordCache.evictAll()
    }

    fun scoreTrack(item: ScannedMusicItem, query: PreparedQuery): MatchResult {
        if (query.isBlank) return MatchResult(SCORE_EXACT_BASIC, isDirectMatch = true)

        val record = getOrPrepareTrackRecord(item)
        var bestDirectScore = 0
        var bestFuzzyScore = 0

        for (entry in record.semanticFields) {
            val res = SearchScoringEngine.scoreNormalizedField(
                basicTarget = entry.basic,
                looseTarget = entry.loose,
                precomputedWords = entry.words,
                query = query,
                allowFuzzy = entry.allowFuzzy,
                exactOnly = false
            )
            if (res.score > 0) {
                val weightedScore = (res.score * entry.weight).toInt().coerceAtLeast(1)
                if (res.isDirectMatch) {
                    if (weightedScore > bestDirectScore) bestDirectScore = weightedScore
                } else {
                    if (weightedScore > bestFuzzyScore) bestFuzzyScore = weightedScore
                }
            }
        }

        if (record.breadcrumbSegments.isNotEmpty()) {
            val segRes = scorePreparedSegments(record.breadcrumbSegments, query)
            if (segRes > 0) {
                val weightedSeg = (segRes * WEIGHT_BREADCRUMB).toInt().coerceAtLeast(1)
                if (weightedSeg > bestDirectScore) bestDirectScore = weightedSeg
            }
        }

        if (record.formatBasic.isNotEmpty()) {
            val fmtScore = when {
                query.basic.isNotEmpty() && record.formatBasic == query.basic -> SCORE_EXACT_BASIC
                query.loose.isNotEmpty() && record.formatLoose == query.loose -> SCORE_EXACT_LOOSE
                else -> 0
            }
            if (fmtScore > 0) {
                val weightedFmt = (fmtScore * WEIGHT_FORMAT).toInt().coerceAtLeast(1)
                if (weightedFmt > bestDirectScore) bestDirectScore = weightedFmt
            }
        }

        val effectiveTokens = if (query.looseTokens.isNotEmpty()) query.looseTokens else query.tokens
        if (effectiveTokens.size > 1 && bestDirectScore < SCORE_MULTI_TOKEN_SINGLE_FIELD) {
            val crossScore = SearchScoringEngine.scoreCrossFieldNormalized(record.semanticFields, effectiveTokens)
            if (crossScore > bestDirectScore) {
                bestDirectScore = crossScore
            }
        }

        return when {
            bestDirectScore > 0 -> MatchResult(bestDirectScore, isDirectMatch = true)
            bestFuzzyScore > 0 -> MatchResult(bestFuzzyScore, isDirectMatch = false)
            else -> MatchResult.NONE
        }
    }

    fun scoreTrackFallback(
        title: String?,
        artist: String?,
        fileNameWithoutExtension: String?,
        query: PreparedQuery
    ): MatchResult {
        if (query.isBlank) return MatchResult(SCORE_EXACT_BASIC, isDirectMatch = true)
        val fields = listOf(
            WeightedField(title, weight = WEIGHT_TITLE, allowFuzzy = true),
            WeightedField(artist, weight = WEIGHT_ARTIST, allowFuzzy = true),
            WeightedField(fileNameWithoutExtension, weight = WEIGHT_FILENAME, allowFuzzy = false)
        )
        return SearchScoringEngine.scoreFields(fields, query)
    }

    fun rankTracks(items: List<ScannedMusicItem>, query: String?): List<ScannedMusicItem> {
        val prepared = SearchScoringEngine.prepareQuery(query)
        if (prepared.isBlank) return items
        return SearchScoringEngine.rankByResult(items) { item ->
            scoreTrack(item, prepared)
        }
    }

    private fun getOrPrepareTrackRecord(item: ScannedMusicItem): PreparedTrackRecord {
        val cacheKey = item.filePath
        val signature = buildTrackSignature(item)
        val existing = trackRecordCache.get(cacheKey)
        if (existing != null && existing.cacheSignature == signature) {
            return existing
        }

        val primaryTitle = item.displayTitle.ifBlank { item.title }
        val altTitle = if (item.title.isNotBlank() && item.title != primaryTitle) item.title else null
        val primaryArtist = item.displayArtist.ifBlank { item.artist }
        val altArtist = if (item.artist.isNotBlank() && item.artist != primaryArtist) item.artist else null
        val rawFileName = item.file.nameWithoutExtension.ifBlank { item.file.name }

        val semanticFields = ArrayList<NormalizedFieldEntry>(9)
        addNormalizedField(semanticFields, primaryTitle, WEIGHT_TITLE, allowFuzzy = true)
        if (altTitle != null) {
            addNormalizedField(semanticFields, altTitle, WEIGHT_TITLE, allowFuzzy = true)
        }
        addNormalizedField(semanticFields, primaryArtist, WEIGHT_ARTIST, allowFuzzy = true)
        if (altArtist != null) {
            addNormalizedField(semanticFields, altArtist, WEIGHT_ARTIST, allowFuzzy = true)
        }
        if (item.album.isNotBlank()) {
            addNormalizedField(semanticFields, item.album, WEIGHT_ALBUM, allowFuzzy = true)
        }
        if (item.albumArtist.isNotBlank() && item.albumArtist != primaryArtist) {
            addNormalizedField(semanticFields, item.albumArtist, WEIGHT_ALBUM, allowFuzzy = true)
        }
        if (rawFileName.isNotBlank()) {
            addNormalizedField(semanticFields, rawFileName, WEIGHT_FILENAME, allowFuzzy = false)
        }
        if (item.composer.isNotBlank()) {
            addNormalizedField(semanticFields, item.composer, WEIGHT_SECONDARY_TAG, allowFuzzy = false)
        }
        if (item.genre.isNotBlank()) {
            addNormalizedField(semanticFields, item.genre, WEIGHT_SECONDARY_TAG, allowFuzzy = false)
        }

        val segments = if (item.breadcrumb.isBlank()) {
            emptyList()
        } else {
            val rawParts = item.breadcrumb.split('/', '\\')
            val parsed = ArrayList<NormalizedSegmentEntry>(rawParts.size)
            for (rawSeg in rawParts) {
                if (rawSeg.isBlank()) continue
                val basicSeg = SearchTextNormalizer.normalizeBasic(rawSeg)
                if (basicSeg.isEmpty()) continue
                parsed.add(NormalizedSegmentEntry(basicSeg, SearchTextNormalizer.normalizeLoose(basicSeg)))
            }
            parsed
        }

        val fmtBasic = if (item.formatLabel.isBlank()) "" else SearchTextNormalizer.normalizeBasic(item.formatLabel)
        val fmtLoose = if (fmtBasic.isEmpty()) "" else SearchTextNormalizer.normalizeLoose(fmtBasic)

        val record = PreparedTrackRecord(
            cacheSignature = signature,
            semanticFields = semanticFields,
            breadcrumbSegments = segments,
            formatBasic = fmtBasic,
            formatLoose = fmtLoose
        )
        trackRecordCache.put(cacheKey, record)
        return record
    }

    private fun buildTrackSignature(item: ScannedMusicItem): String {
        return StringBuilder(128)
            .append(item.displayTitle).append('|')
            .append(item.title).append('|')
            .append(item.displayArtist).append('|')
            .append(item.artist).append('|')
            .append(item.album).append('|')
            .append(item.albumArtist).append('|')
            .append(item.composer).append('|')
            .append(item.genre).append('|')
            .append(item.breadcrumb).append('|')
            .append(item.formatLabel)
            .toString()
    }

    private fun addNormalizedField(
        out: MutableList<NormalizedFieldEntry>,
        text: String,
        weight: Double,
        allowFuzzy: Boolean
    ) {
        if (text.isBlank()) return
        val basic = SearchTextNormalizer.normalizeBasic(text)
        if (basic.isEmpty()) return
        val loose = SearchTextNormalizer.normalizeLoose(basic)
        val words = SearchTextNormalizer.splitWords(loose.ifEmpty { basic })
        out.add(NormalizedFieldEntry(basic = basic, loose = loose, words = words, weight = weight, allowFuzzy = allowFuzzy))
    }

    private fun scorePreparedSegments(segments: List<NormalizedSegmentEntry>, query: PreparedQuery): Int {
        var bestScore = 0
        for (seg in segments) {
            val segScore = when {
                query.basic.isNotEmpty() && seg.basic == query.basic -> SCORE_EXACT_BASIC
                query.loose.isNotEmpty() && seg.loose == query.loose -> SCORE_EXACT_LOOSE
                query.basic.isNotEmpty() && seg.basic.startsWith(query.basic) -> SCORE_PREFIX
                query.loose.isNotEmpty() && seg.loose.startsWith(query.loose) -> SCORE_PREFIX - 100
                else -> 0
            }
            if (segScore > bestScore) bestScore = segScore
        }
        return bestScore
    }
}
