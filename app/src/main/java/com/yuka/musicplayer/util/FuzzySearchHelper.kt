package com.yuka.musicplayer.util

import com.yuka.musicplayer.model.ScannedMusicItem
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

/**
 * Precision-first, relevance-ranked search engine for tracks, artists, albums, folders, playlists, and queue items.
 *
 * Design principles (Batch 26 & Batch 27):
 * 1. Exact & direct matches ALWAYS outrank partial/fuzzy matches.
 * 2. Zero unbounded global subsequence matching across concatenated fields or file paths.
 * 3. Tight fuzzy fallback (word-anchored abbreviation & consecutive word-initial acronyms)
 *    is surfaced ONLY when no direct match exists (Adaptive Precision Gate).
 * 4. Unicode NFKC + Latin-only diacritic folding (preserves Japanese dakuten/handakuten)
 *    + punctuation/apostrophe normalization.
 * 5. Pre-normalized bounded track cache ([PreparedTrackRecord]) avoids repeated Unicode NFKC/NFD/NFC
 *    work and double normalization on every keystroke, keeping main-thread filtering < 2-5 ms.
 */
object FuzzySearchHelper {

    data class WeightedField(
        val text: String?,
        val weight: Double = 1.0,
        val allowFuzzy: Boolean = true,
        val exactOnly: Boolean = false,
        val pathSegmentsOnly: Boolean = false
    )

    data class MatchResult(
        val score: Int,
        val isDirectMatch: Boolean
    ) {
        val isMatch: Boolean get() = score > 0

        companion object {
            val NONE = MatchResult(score = 0, isDirectMatch = false)
        }
    }

    class PreparedQuery internal constructor(
        val rawTrimmed: String,
        val basic: String,
        val loose: String,
        val tokens: List<String>,
        val looseTokens: List<String>
    ) {
        val isBlank: Boolean get() = basic.isEmpty() && loose.isEmpty()
    }

    private data class NormalizedFieldEntry(
        val basic: String,
        val loose: String,
        val words: List<String>,
        val weight: Double,
        val allowFuzzy: Boolean
    )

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

    // Deterministic tier base scores
    const val SCORE_EXACT_BASIC = 10_000
    const val SCORE_EXACT_LOOSE = 9_500
    const val SCORE_PREFIX = 8_000
    const val SCORE_WORD_BOUNDARY = 6_500
    const val SCORE_SUBSTRING = 5_000
    const val SCORE_MULTI_TOKEN_SINGLE_FIELD = 4_400
    const val SCORE_MULTI_TOKEN_CROSS_FIELD = 3_800
    const val SCORE_TIGHT_ACRONYM = 2_200
    const val SCORE_TIGHT_WORD_ABBREV = 1_800

    // Field priority weights for music tracks
    private const val WEIGHT_TITLE = 1.00
    private const val WEIGHT_ARTIST = 0.78
    private const val WEIGHT_ALBUM = 0.62
    private const val WEIGHT_FILENAME = 0.55
    private const val WEIGHT_SECONDARY_TAG = 0.42
    private const val WEIGHT_BREADCRUMB = 0.30
    private const val WEIGHT_FORMAT = 0.25

    private const val MAX_TRACK_CACHE_ENTRIES = 8_000
    private val trackRecordCache = ConcurrentHashMap<String, PreparedTrackRecord>(512)

    /** Clears cached pre-normalized track records (used on tests or full rescans). */
    fun clearTrackIndexCache() {
        trackRecordCache.clear()
    }

    /**
     * Prepares and normalizes a user query once so it can be reused across thousands of items.
     */
    fun prepareQuery(query: String?): PreparedQuery {
        if (query.isNullOrBlank()) {
            return PreparedQuery("", "", "", emptyList(), emptyList())
        }
        val trimmed = query.trim()
        val basic = normalizeBasic(trimmed)
        val loose = normalizeLoose(basic)
        val tokens = splitTokens(basic)
        val looseTokens = splitTokens(loose)
        return PreparedQuery(
            rawTrimmed = trimmed,
            basic = basic,
            loose = loose,
            tokens = tokens,
            looseTokens = looseTokens
        )
    }

    /**
     * Backward-compatible single-field boolean matcher using the precision-first engine.
     */
    fun matches(target: String?, query: String?): Boolean {
        val prepared = prepareQuery(query)
        if (prepared.isBlank) return true
        if (target.isNullOrBlank()) return false
        return scoreField(target, prepared, allowFuzzy = true).isMatch
    }

    /**
     * Backward-compatible multi-field boolean matcher using strict weighted matching.
     */
    fun matchesAny(query: String?, vararg targets: String?): Boolean {
        return matchesAny(targets.asIterable(), query)
    }

    /**
     * Backward-compatible multi-field boolean matcher.
     */
    fun matchesAny(targets: Iterable<String?>, query: String?): Boolean {
        val prepared = prepareQuery(query)
        if (prepared.isBlank) return true
        val fields = targets.map { WeightedField(text = it, weight = 1.0, allowFuzzy = true) }
        return scoreFields(fields, prepared).isMatch
    }

    /**
     * Scores a single text field against a prepared query.
     */
    fun scoreField(
        target: String?,
        query: PreparedQuery,
        allowFuzzy: Boolean = true,
        exactOnly: Boolean = false,
        pathSegmentsOnly: Boolean = false
    ): MatchResult {
        if (query.isBlank) return MatchResult(SCORE_EXACT_BASIC, isDirectMatch = true)
        if (target.isNullOrBlank()) return MatchResult.NONE

        if (pathSegmentsOnly) {
            return scorePathSegments(target, query)
        }

        val basicTarget = normalizeBasic(target)
        if (basicTarget.isEmpty()) return MatchResult.NONE
        val looseTarget = normalizeLoose(basicTarget)

        return scoreNormalizedField(
            basicTarget = basicTarget,
            looseTarget = looseTarget,
            precomputedWords = null,
            query = query,
            allowFuzzy = allowFuzzy,
            exactOnly = exactOnly
        )
    }

    /**
     * Scores pre-normalized field forms with bit-exact parity to [scoreField].
     */
    private fun scoreNormalizedField(
        basicTarget: String,
        looseTarget: String,
        precomputedWords: List<String>?,
        query: PreparedQuery,
        allowFuzzy: Boolean,
        exactOnly: Boolean
    ): MatchResult {
        // 1. Exact basic match
        if (query.basic.isNotEmpty() && basicTarget == query.basic) {
            return MatchResult(SCORE_EXACT_BASIC, isDirectMatch = true)
        }

        // 2. Exact loose match (punctuation / apostrophe tolerant, e.g. "Dont" == "Don't")
        if (query.loose.isNotEmpty() && looseTarget == query.loose) {
            return MatchResult(SCORE_EXACT_LOOSE, isDirectMatch = true)
        }

        if (exactOnly) {
            return MatchResult.NONE
        }

        // 3. Prefix match (with compactness bonus up to 500 so closer length ranks higher)
        if (query.basic.isNotEmpty() && basicTarget.startsWith(query.basic)) {
            val bonus = compactnessBonus(query.basic.length, basicTarget.length, 500)
            return MatchResult(SCORE_PREFIX + bonus, isDirectMatch = true)
        }
        if (query.loose.isNotEmpty() && looseTarget.startsWith(query.loose)) {
            val bonus = compactnessBonus(query.loose.length, looseTarget.length, 450)
            return MatchResult(SCORE_PREFIX - 100 + bonus, isDirectMatch = true)
        }

        // 4. Word-boundary phrase match (e.g. "Rhapsody" in "Bohemian Rhapsody")
        if (query.basic.isNotEmpty() && containsAtWordBoundary(basicTarget, query.basic)) {
            val bonus = compactnessBonus(query.basic.length, basicTarget.length, 400)
            return MatchResult(SCORE_WORD_BOUNDARY + bonus, isDirectMatch = true)
        }
        if (query.loose.isNotEmpty() && containsAtWordBoundary(looseTarget, query.loose)) {
            val bonus = compactnessBonus(query.loose.length, looseTarget.length, 350)
            return MatchResult(SCORE_WORD_BOUNDARY - 100 + bonus, isDirectMatch = true)
        }

        // 5. Contiguous substring match
        if (query.basic.isNotEmpty() && basicTarget.contains(query.basic)) {
            val bonus = compactnessBonus(query.basic.length, basicTarget.length, 300)
            return MatchResult(SCORE_SUBSTRING + bonus, isDirectMatch = true)
        }
        if (query.loose.isNotEmpty() && looseTarget.contains(query.loose)) {
            val bonus = compactnessBonus(query.loose.length, looseTarget.length, 250)
            return MatchResult(SCORE_SUBSTRING - 100 + bonus, isDirectMatch = true)
        }

        // 6. Multi-token direct match within this single field (e.g. "led iv" in "Led Zeppelin IV")
        val effectiveTokens = if (query.looseTokens.isNotEmpty()) query.looseTokens else query.tokens
        var lazyWords: List<String>? = precomputedWords
        if (effectiveTokens.size > 1) {
            val allDirectInField = effectiveTokens.all { token ->
                basicTarget.contains(token) || (looseTarget.isNotEmpty() && looseTarget.contains(token))
            }
            if (allDirectInField) {
                val targetWords = lazyWords ?: splitWords(looseTarget.ifEmpty { basicTarget }).also { lazyWords = it }
                val wordStartMatches = effectiveTokens.count { token ->
                    targetWords.any { word -> word.startsWith(token) }
                }
                val bonus = (wordStartMatches * 300) / effectiveTokens.size
                return MatchResult(SCORE_MULTI_TOKEN_SINGLE_FIELD + bonus, isDirectMatch = true)
            }
        }

        // 7. Tight high-precision fuzzy match (ONLY consecutive acronym or single-word anchored abbreviation)
        if (allowFuzzy && effectiveTokens.size == 1) {
            val token = effectiveTokens[0]
            val targetWords = lazyWords ?: splitWords(looseTarget.ifEmpty { basicTarget })
            if (targetWords.isNotEmpty()) {
                val acronymScore = scoreConsecutiveAcronym(token, targetWords)
                if (acronymScore > 0) {
                    return MatchResult(acronymScore, isDirectMatch = false)
                }
                val abbrevScore = scoreWordAnchoredAbbreviation(token, targetWords)
                if (abbrevScore > 0) {
                    return MatchResult(abbrevScore, isDirectMatch = false)
                }
            }
        }

        return MatchResult.NONE
    }

    /**
     * Scores a collection of weighted fields, supporting both single-field best score
     * and strict cross-field multi-token matching (e.g. "Queen Bohemian" across artist + title).
     */
    fun scoreFields(fields: List<WeightedField>, query: PreparedQuery): MatchResult {
        if (query.isBlank) return MatchResult(SCORE_EXACT_BASIC, isDirectMatch = true)

        var bestDirectScore = 0
        var bestFuzzyScore = 0

        for (field in fields) {
            val res = scoreField(
                target = field.text,
                query = query,
                allowFuzzy = field.allowFuzzy,
                exactOnly = field.exactOnly,
                pathSegmentsOnly = field.pathSegmentsOnly
            )
            if (res.score > 0) {
                val weightedScore = (res.score * field.weight).toInt().coerceAtLeast(1)
                if (res.isDirectMatch) {
                    if (weightedScore > bestDirectScore) bestDirectScore = weightedScore
                } else {
                    if (weightedScore > bestFuzzyScore) bestFuzzyScore = weightedScore
                }
            }
        }

        // Cross-field multi-token strict direct match (NO global subsequence across combined fields!)
        val effectiveTokens = if (query.looseTokens.isNotEmpty()) query.looseTokens else query.tokens
        if (effectiveTokens.size > 1 && bestDirectScore < SCORE_MULTI_TOKEN_SINGLE_FIELD) {
            val crossFieldScore = scoreCrossFieldTokens(fields, effectiveTokens)
            if (crossFieldScore > bestDirectScore) {
                bestDirectScore = crossFieldScore
            }
        }

        return when {
            bestDirectScore > 0 -> MatchResult(bestDirectScore, isDirectMatch = true)
            bestFuzzyScore > 0 -> MatchResult(bestFuzzyScore, isDirectMatch = false)
            else -> MatchResult.NONE
        }
    }

    /**
     * Scores a [ScannedMusicItem] using cached pre-normalized fields ([PreparedTrackRecord]):
     * Title > Artist > Album > Filename (without extension) > Composer/Genre > Breadcrumb segments > Exact Format.
     */
    fun scoreTrack(item: ScannedMusicItem, query: PreparedQuery): MatchResult {
        if (query.isBlank) return MatchResult(SCORE_EXACT_BASIC, isDirectMatch = true)

        val record = getOrPrepareTrackRecord(item)
        var bestDirectScore = 0
        var bestFuzzyScore = 0

        for (entry in record.semanticFields) {
            val res = scoreNormalizedField(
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
            val crossScore = scoreCrossFieldNormalized(record.semanticFields, effectiveTokens)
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

    /**
     * Scores an unindexed/fallback track (e.g. from PlaylistDetail or QueuePanel when not in [scannedItemsMap])
     * without ever leaking full storage paths or file extensions into fuzzy matching.
     */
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
        return scoreFields(fields, query)
    }

    /**
     * Filters and ranks any list by descending relevance score, preserving original order for equal scores.
     * Applies the Adaptive Precision Gate: if any direct match exists, fuzzy-only guesses are pruned.
     */
    inline fun <T> rankItems(
        items: List<T>,
        query: String?,
        crossinline fieldsProvider: (T) -> List<WeightedField>
    ): List<T> {
        val prepared = prepareQuery(query)
        if (prepared.isBlank) return items
        return rankByResult(items) { item ->
            scoreFields(fieldsProvider(item), prepared)
        }
    }

    /**
     * Filters and ranks [ScannedMusicItem] tracks by descending relevance score.
     * Preserves the caller's active sort order for ties and when [query] is blank.
     */
    fun rankTracks(items: List<ScannedMusicItem>, query: String?): List<ScannedMusicItem> {
        val prepared = prepareQuery(query)
        if (prepared.isBlank) return items
        return rankByResult(items) { item ->
            scoreTrack(item, prepared)
        }
    }

    /**
     * Core ranking + Adaptive Precision Gate helper.
     * Kotlin's [sortedByDescending] is guaranteed stable (TimSort), so equal-score ties
     * preserve the input list's original ordering.
     */
    @PublishedApi
    internal inline fun <T> rankByResult(
        items: List<T>,
        crossinline scorer: (T) -> MatchResult
    ): List<T> {
        if (items.isEmpty()) return emptyList()

        val directMatches = ArrayList<Pair<T, Int>>()
        val fuzzyMatches = ArrayList<Pair<T, Int>>()

        for (item in items) {
            val result = scorer(item)
            if (result.score > 0) {
                if (result.isDirectMatch) {
                    directMatches.add(item to result.score)
                } else if (directMatches.isEmpty()) {
                    fuzzyMatches.add(item to result.score)
                }
            }
        }

        val winners = if (directMatches.isNotEmpty()) directMatches else fuzzyMatches
        if (winners.size <= 1) {
            return winners.map { it.first }
        }
        return winners.sortedByDescending { it.second }.map { it.first }
    }

    // =========================================================================
    // Pre-Normalized Bounded Track Index Cache
    // =========================================================================

    private fun getOrPrepareTrackRecord(item: ScannedMusicItem): PreparedTrackRecord {
        val cacheKey = item.filePath
        val signature = buildTrackSignature(item)
        val existing = trackRecordCache[cacheKey]
        if (existing != null && existing.cacheSignature == signature) {
            return existing
        }

        if (trackRecordCache.size >= MAX_TRACK_CACHE_ENTRIES) {
            trackRecordCache.clear()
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
                val basicSeg = normalizeBasic(rawSeg)
                if (basicSeg.isEmpty()) continue
                parsed.add(NormalizedSegmentEntry(basicSeg, normalizeLoose(basicSeg)))
            }
            parsed
        }

        val fmtBasic = if (item.formatLabel.isBlank()) "" else normalizeBasic(item.formatLabel)
        val fmtLoose = if (fmtBasic.isEmpty()) "" else normalizeLoose(fmtBasic)

        val record = PreparedTrackRecord(
            cacheSignature = signature,
            semanticFields = semanticFields,
            breadcrumbSegments = segments,
            formatBasic = fmtBasic,
            formatLoose = fmtLoose
        )
        trackRecordCache[cacheKey] = record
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
        val basic = normalizeBasic(text)
        if (basic.isEmpty()) return
        val loose = normalizeLoose(basic)
        val words = splitWords(loose.ifEmpty { basic })
        out.add(NormalizedFieldEntry(basic = basic, loose = loose, words = words, weight = weight, allowFuzzy = allowFuzzy))
    }

    private fun scoreCrossFieldTokens(fields: List<WeightedField>, tokens: List<String>): Int {
        // Normalize non-excluded semantic fields once before token loop (fixes double-normalization)
        val entries = ArrayList<NormalizedFieldEntry>(fields.size)
        for (f in fields) {
            if (f.exactOnly || f.pathSegmentsOnly || f.text.isNullOrBlank()) continue
            val basic = normalizeBasic(f.text)
            if (basic.isEmpty()) continue
            val loose = normalizeLoose(basic)
            entries.add(NormalizedFieldEntry(basic = basic, loose = loose, words = emptyList(), weight = f.weight, allowFuzzy = f.allowFuzzy))
        }
        return scoreCrossFieldNormalized(entries, tokens)
    }

    private fun scoreCrossFieldNormalized(entries: List<NormalizedFieldEntry>, tokens: List<String>): Int {
        if (entries.isEmpty()) return 0

        var weightSum = 0.0
        var wordStartHits = 0

        for (token in tokens) {
            var bestTokenWeight = 0.0
            var tokenMatchedWordStart = false
            for (entry in entries) {
                val matched = entry.basic.contains(token) || (entry.loose.isNotEmpty() && entry.loose.contains(token))
                if (matched) {
                    val atBoundary = containsAtWordBoundary(entry.basic, token) ||
                        (entry.loose.isNotEmpty() && containsAtWordBoundary(entry.loose, token))
                    val effectiveWeight = if (atBoundary) entry.weight else entry.weight * 0.85
                    if (effectiveWeight > bestTokenWeight) {
                        bestTokenWeight = effectiveWeight
                        tokenMatchedWordStart = atBoundary
                    }
                }
            }
            if (bestTokenWeight <= 0.0) {
                return 0
            }
            weightSum += bestTokenWeight
            if (tokenMatchedWordStart) wordStartHits++
        }

        val avgWeight = (weightSum / tokens.size).coerceIn(0.4, 1.0)
        val boundaryBonus = (wordStartHits * 250) / tokens.size
        return ((SCORE_MULTI_TOKEN_CROSS_FIELD + boundaryBonus) * avgWeight).toInt()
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

    private fun scorePathSegments(breadcrumb: String, query: PreparedQuery): MatchResult {
        val segments = breadcrumb.split('/', '\\')
        var bestScore = 0
        for (rawSeg in segments) {
            if (rawSeg.isBlank()) continue
            val basicSeg = normalizeBasic(rawSeg)
            if (basicSeg.isEmpty()) continue
            val looseSeg = normalizeLoose(basicSeg)
            val segScore = when {
                query.basic.isNotEmpty() && basicSeg == query.basic -> SCORE_EXACT_BASIC
                query.loose.isNotEmpty() && looseSeg == query.loose -> SCORE_EXACT_LOOSE
                query.basic.isNotEmpty() && basicSeg.startsWith(query.basic) -> SCORE_PREFIX
                query.loose.isNotEmpty() && looseSeg.startsWith(query.loose) -> SCORE_PREFIX - 100
                else -> 0
            }
            if (segScore > bestScore) bestScore = segScore
        }
        return if (bestScore > 0) MatchResult(bestScore, isDirectMatch = true) else MatchResult.NONE
    }

    private fun scoreConsecutiveAcronym(token: String, words: List<String>): Int {
        val qLen = token.length
        if (qLen < 2 || words.size < qLen) return 0

        for (start in 0..(words.size - qLen)) {
            var allMatch = true
            for (k in 0 until qLen) {
                if (words[start + k][0] != token[k]) {
                    allMatch = false
                    break
                }
            }
            if (allMatch) {
                val fullBonus = if (start == 0 && words.size == qLen) 200 else 0
                return SCORE_TIGHT_ACRONYM + fullBonus
            }
        }
        return 0
    }

    private fun scoreWordAnchoredAbbreviation(token: String, words: List<String>): Int {
        val qLen = token.length
        if (qLen < 3) return 0

        val maxAllowedSpan = qLen * 2 + 2
        var bestScore = 0

        for (word in words) {
            val wLen = word.length
            if (wLen <= qLen) continue
            if (word[0] != token[0]) continue
            if (qLen.toFloat() / wLen.toFloat() < 0.35f) continue

            var qIdx = 1
            var wIdx = 1
            var lastMatchedIdx = 0
            while (qIdx < qLen && wIdx < wLen) {
                if (word[wIdx] == token[qIdx]) {
                    lastMatchedIdx = wIdx
                    qIdx++
                }
                wIdx++
            }
            if (qIdx == qLen) {
                val span = lastMatchedIdx + 1
                if (span <= maxAllowedSpan) {
                    val densityBonus = ((qLen * 200) / wLen).coerceIn(0, 200)
                    val score = SCORE_TIGHT_WORD_ABBREV + densityBonus
                    if (score > bestScore) bestScore = score
                }
            }
        }
        return bestScore
    }

    private fun containsAtWordBoundary(target: String, query: String): Boolean {
        var idx = target.indexOf(query)
        while (idx >= 0) {
            if (idx == 0 || !target[idx - 1].isLetterOrDigit()) {
                return true
            }
            idx = target.indexOf(query, startIndex = idx + 1)
        }
        return false
    }

    private fun compactnessBonus(queryLen: Int, targetLen: Int, maxBonus: Int): Int {
        if (targetLen <= 0 || queryLen <= 0) return 0
        return ((queryLen.coerceAtMost(targetLen) * maxBonus) / targetLen).coerceIn(0, maxBonus)
    }

    /**
     * Basic normalization:
     * - Fast-path for plain ASCII strings.
     * - Unicode NFKC + strips ONLY Latin combining diacritical marks (U+0300..U+036F) so
     *   Japanese dakuten/handakuten (U+3099/U+309A, e.g. "が") remain intact.
     * - Unifies curly apostrophes/quotes and dashes, lowercases, and collapses whitespace.
     */
    internal fun normalizeBasic(input: String): String {
        if (input.isEmpty()) return ""

        var hasNonAscii = false
        for (i in input.indices) {
            if (input[i].code >= 128) {
                hasNonAscii = true
                break
            }
        }

        val working = if (!hasNonAscii) {
            input
        } else {
            val nfkc = Normalizer.normalize(input, Normalizer.Form.NFKC)
            val nfd = Normalizer.normalize(nfkc, Normalizer.Form.NFD)
            val stripped = StringBuilder(nfd.length)
            for (i in nfd.indices) {
                val ch = nfd[i]
                // Strip ONLY Latin Combining Diacritical Marks; keep Japanese/Korean combining marks intact!
                if (ch !in '\u0300'..'\u036F') {
                    stripped.append(ch)
                }
            }
            Normalizer.normalize(stripped.toString(), Normalizer.Form.NFC)
        }

        val sb = StringBuilder(working.length)
        var prevWasSpace = true
        for (i in working.indices) {
            val rawCh = working[i]
            val mapped = when (rawCh) {
                '\u2018', '\u2019', '\u201B', '\u02BC', '`', '\u00B4' -> '\''
                '\u2010', '\u2011', '\u2012', '\u2013', '\u2014', '\u2212' -> '-'
                '\u3000', '\u00A0' -> ' '
                else -> rawCh
            }
            if (mapped.isWhitespace()) {
                if (!prevWasSpace) {
                    sb.append(' ')
                    prevWasSpace = true
                }
            } else {
                sb.append(mapped.lowercaseChar())
                prevWasSpace = false
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.setLength(sb.length - 1)
        }
        return sb.toString()
    }

    /**
     * Loose punctuation-tolerant normalization from an already basic-normalized string.
     */
    internal fun normalizeLoose(basicNormalized: String): String {
        if (basicNormalized.isEmpty()) return ""
        val sb = StringBuilder(basicNormalized.length)
        var prevWasSpace = true
        for (i in basicNormalized.indices) {
            val ch = basicNormalized[i]
            when {
                ch == '\'' -> {
                    // Omit apostrophe so "don't" matches "dont"
                }
                ch.isLetterOrDigit() -> {
                    sb.append(ch)
                    prevWasSpace = false
                }
                else -> {
                    if (!prevWasSpace) {
                        sb.append(' ')
                        prevWasSpace = true
                    }
                }
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.setLength(sb.length - 1)
        }
        return sb.toString()
    }

    private fun splitTokens(normalized: String): List<String> {
        if (normalized.isEmpty()) return emptyList()
        val result = ArrayList<String>(4)
        var start = 0
        val len = normalized.length
        for (i in 0..len) {
            if (i == len || normalized[i] == ' ') {
                if (i > start) {
                    result.add(normalized.substring(start, i))
                }
                start = i + 1
            }
        }
        return result
    }

    private fun splitWords(normalized: String): List<String> {
        if (normalized.isEmpty()) return emptyList()
        val result = ArrayList<String>(6)
        var start = -1
        for (i in normalized.indices) {
            if (normalized[i].isLetterOrDigit()) {
                if (start == -1) start = i
            } else if (start != -1) {
                result.add(normalized.substring(start, i))
                start = -1
            }
        }
        if (start != -1) {
            result.add(normalized.substring(start))
        }
        return result
    }
}
