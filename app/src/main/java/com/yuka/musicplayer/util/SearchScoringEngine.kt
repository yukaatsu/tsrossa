package com.yuka.musicplayer.util

/**
 * Core deterministic relevance-ranking search engine and Adaptive Precision Gate.
 */
object SearchScoringEngine {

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

    internal data class NormalizedFieldEntry(
        val basic: String,
        val loose: String,
        val words: List<String>,
        val weight: Double,
        val allowFuzzy: Boolean
    )

    const val SCORE_EXACT_BASIC = 10_000
    const val SCORE_EXACT_LOOSE = 9_500
    const val SCORE_PREFIX = 8_000
    const val SCORE_WORD_BOUNDARY = 6_500
    const val SCORE_SUBSTRING = 5_000
    const val SCORE_MULTI_TOKEN_SINGLE_FIELD = 4_400
    const val SCORE_MULTI_TOKEN_CROSS_FIELD = 3_800
    const val SCORE_TIGHT_ACRONYM = 2_200
    const val SCORE_TIGHT_WORD_ABBREV = 1_800

    fun prepareQuery(query: String?): PreparedQuery {
        if (query.isNullOrBlank()) {
            return PreparedQuery("", "", "", emptyList(), emptyList())
        }
        val trimmed = query.trim()
        val basic = SearchTextNormalizer.normalizeBasic(trimmed)
        val loose = SearchTextNormalizer.normalizeLoose(basic)
        val tokens = SearchTextNormalizer.splitTokens(basic)
        val looseTokens = SearchTextNormalizer.splitTokens(loose)
        return PreparedQuery(
            rawTrimmed = trimmed,
            basic = basic,
            loose = loose,
            tokens = tokens,
            looseTokens = looseTokens
        )
    }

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

        val basicTarget = SearchTextNormalizer.normalizeBasic(target)
        if (basicTarget.isEmpty()) return MatchResult.NONE
        val looseTarget = SearchTextNormalizer.normalizeLoose(basicTarget)

        return scoreNormalizedField(
            basicTarget = basicTarget,
            looseTarget = looseTarget,
            precomputedWords = null,
            query = query,
            allowFuzzy = allowFuzzy,
            exactOnly = exactOnly
        )
    }

    internal fun scoreNormalizedField(
        basicTarget: String,
        looseTarget: String,
        precomputedWords: List<String>?,
        query: PreparedQuery,
        allowFuzzy: Boolean,
        exactOnly: Boolean
    ): MatchResult {
        if (query.basic.isNotEmpty() && basicTarget == query.basic) {
            return MatchResult(SCORE_EXACT_BASIC, isDirectMatch = true)
        }
        if (query.loose.isNotEmpty() && looseTarget == query.loose) {
            return MatchResult(SCORE_EXACT_LOOSE, isDirectMatch = true)
        }
        if (exactOnly) return MatchResult.NONE

        if (query.basic.isNotEmpty() && basicTarget.startsWith(query.basic)) {
            val bonus = compactnessBonus(query.basic.length, basicTarget.length, 500)
            return MatchResult(SCORE_PREFIX + bonus, isDirectMatch = true)
        }
        if (query.loose.isNotEmpty() && looseTarget.startsWith(query.loose)) {
            val bonus = compactnessBonus(query.loose.length, looseTarget.length, 450)
            return MatchResult(SCORE_PREFIX - 100 + bonus, isDirectMatch = true)
        }

        if (query.basic.isNotEmpty() && containsAtWordBoundary(basicTarget, query.basic)) {
            val bonus = compactnessBonus(query.basic.length, basicTarget.length, 400)
            return MatchResult(SCORE_WORD_BOUNDARY + bonus, isDirectMatch = true)
        }
        if (query.loose.isNotEmpty() && containsAtWordBoundary(looseTarget, query.loose)) {
            val bonus = compactnessBonus(query.loose.length, looseTarget.length, 350)
            return MatchResult(SCORE_WORD_BOUNDARY - 100 + bonus, isDirectMatch = true)
        }

        if (query.basic.isNotEmpty() && basicTarget.contains(query.basic)) {
            val bonus = compactnessBonus(query.basic.length, basicTarget.length, 300)
            return MatchResult(SCORE_SUBSTRING + bonus, isDirectMatch = true)
        }
        if (query.loose.isNotEmpty() && looseTarget.contains(query.loose)) {
            val bonus = compactnessBonus(query.loose.length, looseTarget.length, 250)
            return MatchResult(SCORE_SUBSTRING - 100 + bonus, isDirectMatch = true)
        }

        val effectiveTokens = if (query.looseTokens.isNotEmpty()) query.looseTokens else query.tokens
        var lazyWords: List<String>? = precomputedWords
        if (effectiveTokens.size > 1) {
            val allDirectInField = effectiveTokens.all { token ->
                basicTarget.contains(token) || (looseTarget.isNotEmpty() && looseTarget.contains(token))
            }
            if (allDirectInField) {
                val targetWords = lazyWords ?: SearchTextNormalizer.splitWords(looseTarget.ifEmpty { basicTarget })
                    .also { lazyWords = it }
                val wordStartMatches = effectiveTokens.count { token ->
                    targetWords.any { word -> word.startsWith(token) }
                }
                val bonus = (wordStartMatches * 300) / effectiveTokens.size
                return MatchResult(SCORE_MULTI_TOKEN_SINGLE_FIELD + bonus, isDirectMatch = true)
            }
        }

        if (allowFuzzy && effectiveTokens.size == 1) {
            val token = effectiveTokens[0]
            val targetWords = lazyWords ?: SearchTextNormalizer.splitWords(looseTarget.ifEmpty { basicTarget })
            if (targetWords.isNotEmpty()) {
                val acronymScore = scoreConsecutiveAcronym(token, targetWords)
                if (acronymScore > 0) return MatchResult(acronymScore, isDirectMatch = false)
                val abbrevScore = scoreWordAnchoredAbbreviation(token, targetWords)
                if (abbrevScore > 0) return MatchResult(abbrevScore, isDirectMatch = false)
            }
        }

        return MatchResult.NONE
    }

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

    private fun scoreCrossFieldTokens(fields: List<WeightedField>, tokens: List<String>): Int {
        val entries = ArrayList<NormalizedFieldEntry>(fields.size)
        for (f in fields) {
            if (f.exactOnly || f.pathSegmentsOnly || f.text.isNullOrBlank()) continue
            val basic = SearchTextNormalizer.normalizeBasic(f.text)
            if (basic.isEmpty()) continue
            val loose = SearchTextNormalizer.normalizeLoose(basic)
            entries.add(NormalizedFieldEntry(basic = basic, loose = loose, words = emptyList(), weight = f.weight, allowFuzzy = f.allowFuzzy))
        }
        return scoreCrossFieldNormalized(entries, tokens)
    }

    internal fun scoreCrossFieldNormalized(entries: List<NormalizedFieldEntry>, tokens: List<String>): Int {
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
            if (bestTokenWeight <= 0.0) return 0
            weightSum += bestTokenWeight
            if (tokenMatchedWordStart) wordStartHits++
        }

        val avgWeight = (weightSum / tokens.size).coerceIn(0.4, 1.0)
        val boundaryBonus = (wordStartHits * 250) / tokens.size
        return ((SCORE_MULTI_TOKEN_CROSS_FIELD + boundaryBonus) * avgWeight).toInt()
    }

    private fun scorePathSegments(breadcrumb: String, query: PreparedQuery): MatchResult {
        val segments = breadcrumb.split('/', '\\')
        var bestScore = 0
        for (rawSeg in segments) {
            if (rawSeg.isBlank()) continue
            val basicSeg = SearchTextNormalizer.normalizeBasic(rawSeg)
            if (basicSeg.isEmpty()) continue
            val looseSeg = SearchTextNormalizer.normalizeLoose(basicSeg)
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
            if (wLen <= qLen || word[0] != token[0]) continue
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
}
