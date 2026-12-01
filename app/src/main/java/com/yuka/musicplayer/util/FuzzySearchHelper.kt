package com.yuka.musicplayer.util

import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.util.SearchScoringEngine.MatchResult
import com.yuka.musicplayer.util.SearchScoringEngine.PreparedQuery
import com.yuka.musicplayer.util.SearchScoringEngine.WeightedField

/**
 * Facade over [SearchTextNormalizer], [SearchScoringEngine], and [TrackSearchIndex].
 */
object FuzzySearchHelper {

    fun clearTrackIndexCache() = TrackSearchIndex.clearTrackIndexCache()

    fun prepareQuery(query: String?): PreparedQuery = SearchScoringEngine.prepareQuery(query)

    fun matches(target: String?, query: String?): Boolean {
        val prepared = prepareQuery(query)
        if (prepared.isBlank) return true
        if (target.isNullOrBlank()) return false
        return scoreField(target, prepared, allowFuzzy = true).isMatch
    }

    fun matchesAny(query: String?, vararg targets: String?): Boolean =
        matchesAny(targets.asIterable(), query)

    fun matchesAny(targets: Iterable<String?>, query: String?): Boolean {
        val prepared = prepareQuery(query)
        if (prepared.isBlank) return true
        val fields = targets.map { WeightedField(text = it, weight = 1.0, allowFuzzy = true) }
        return scoreFields(fields, prepared).isMatch
    }

    fun scoreField(
        target: String?,
        query: PreparedQuery,
        allowFuzzy: Boolean = true,
        exactOnly: Boolean = false,
        pathSegmentsOnly: Boolean = false
    ): MatchResult = SearchScoringEngine.scoreField(
        target = target,
        query = query,
        allowFuzzy = allowFuzzy,
        exactOnly = exactOnly,
        pathSegmentsOnly = pathSegmentsOnly
    )

    fun scoreFields(fields: List<WeightedField>, query: PreparedQuery): MatchResult =
        SearchScoringEngine.scoreFields(fields, query)

    fun scoreTrack(item: ScannedMusicItem, query: PreparedQuery): MatchResult =
        TrackSearchIndex.scoreTrack(item, query)

    fun scoreTrackFallback(
        title: String?,
        artist: String?,
        fileNameWithoutExtension: String?,
        query: PreparedQuery
    ): MatchResult = TrackSearchIndex.scoreTrackFallback(
        title = title,
        artist = artist,
        fileNameWithoutExtension = fileNameWithoutExtension,
        query = query
    )

    inline fun <T> rankItems(
        items: List<T>,
        query: String?,
        crossinline fieldsProvider: (T) -> List<WeightedField>
    ): List<T> = SearchScoringEngine.rankItems(items, query, fieldsProvider)

    fun rankTracks(items: List<ScannedMusicItem>, query: String?): List<ScannedMusicItem> =
        TrackSearchIndex.rankTracks(items, query)

    @PublishedApi
    internal inline fun <T> rankByResult(
        items: List<T>,
        crossinline scorer: (T) -> MatchResult
    ): List<T> = SearchScoringEngine.rankByResult(items, scorer)

    internal fun normalizeBasic(input: String): String =
        SearchTextNormalizer.normalizeBasic(input)

    internal fun normalizeLoose(basicNormalized: String): String =
        SearchTextNormalizer.normalizeLoose(basicNormalized)
}
