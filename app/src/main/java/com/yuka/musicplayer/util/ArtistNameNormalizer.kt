package com.yuka.musicplayer.util

import com.yuka.musicplayer.model.ScannedMusicItem

internal data class ArtistCorpusContext(
    val protectedNormalizedNames: Set<String> = PROTECTED_CANONICAL_ARTISTS,
    val standaloneSingleTokenArtists: Set<String> = emptySet(),
    val displayCaseVotes: Map<String, Map<String, Int>> = emptyMap()
) {
    fun pickCanonicalDisplay(key: String, fallback: String): String {
        val votes = displayCaseVotes[key] ?: return fallback
        return votes.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenByDescending { hasMixedCase(it.key) }
                    .thenBy { it.key }
            )
            .firstOrNull()?.key ?: fallback
    }

    private fun hasMixedCase(value: String): Boolean {
        var hasUpper = false
        var hasLower = false
        for (c in value) {
            if (c.isUpperCase()) hasUpper = true
            else if (c.isLowerCase()) hasLower = true
            if (hasUpper && hasLower) return true
        }
        return false
    }

    companion object {
        val PROTECTED_CANONICAL_ARTISTS: Set<String> = setOf(
            "tyler, the creator",
            "earth, wind & fire",
            "simon & garfunkel",
            "above & beyond",
            "crosby, stills & nash",
            "crosby, stills, nash & young",
            "emerson, lake & palmer",
            "blood, sweat & tears",
            "peter, paul and mary",
            "florence + the machine",
            "florence and the machine",
            "ac/dc",
            "charli xcx",
            "lil nas x",
            "the xx",
            "kool & the gang",
            "mumford & sons",
            "of mice & men",
            "hall & oates",
            "daryl hall & john oates",
            "tegan and sara",
            "she & him",
            "matt & kim",
            "belle and sebastian",
            "angus & julia stone",
            "peter bjorn and john",
            "me first and the gimme gimmes",
            "huey lewis and the news",
            "bob marley & the wailers",
            "tom petty and the heartbreakers",
            "nick cave & the bad seeds",
            "sly & the family stone",
            "bruce springsteen & the e street band",
            "joan jett & the blackhearts",
            "gladys knight & the pips",
            "martha & the vandellas",
            "echo & the bunnymen",
            "siouxsie and the banshees",
            "derek & the dominos",
            "ike & tina turner",
            "sonny & cher",
            "brooks & dunn",
            "sam & dave",
            "ashford & simpson",
            "captain & tennille",
            "marcus mumford",
            "bring me the horizon",
            "bad omens",
            "sleep token",
            "twenty one pilots",
            "panic! at the disco",
            "run-d.m.c.",
            "sunn o)))",
            "the plot in you",
            "a day to remember",
            "pierce the veil",
            "asking alexandria"
        )
    }
}

internal data class ResolvedTrackArtists(
    val primaryArtist: String,
    val primaryKey: String,
    val featuredArtists: List<String>,
    val featuredKeys: List<String>
)

internal object ArtistNameNormalizer {

    private val GENERIC_PLACEHOLDERS = setOf(
        "",
        "unknown",
        "unknown artist",
        "<unknown>",
        "various",
        "various artists",
        "va",
        "v.a.",
        "soundtrack",
        "ost",
        "original soundtrack",
        "n/a",
        "none",
        "artist"
    )

    private val TIER1_SPLIT_REGEX = Regex(
        """(?:\s*[\(\[]\s*(?:feat\.?|ft\.?|featuring|with|w/|prod\.?\s*by)\s+([^\)\]]+)[\)\]]\s*|\s+(?:feat\.?|ft\.?|featuring|with|w/|prod\.?\s*by)\s+)""",
        RegexOption.IGNORE_CASE
    )
    private val TIER2_SPLIT_REGEX = Regex("""(?:\s*[;|•]\s*|\s+/\s+)""")
    private val TIER4_SPLIT_REGEX = Regex("""(?:\s+[&+×]\s+|\s+x\s+)""")
    private val AMP_AND_THE_PATTERN = Regex("""^.+\s+&\s+the\s+.+$""", RegexOption.IGNORE_CASE)
    private val RIGHT_SUFFIX_COMMA = setOf("jr.", "jr", "sr.", "sr", "inc.", "inc", "ii", "iii", "iv", "the creator")

    fun sanitizeRawArtistTag(raw: String): String {
        if (raw.isEmpty()) return ""
        return raw
            .replace('\u0000', ',')
            .replace('’', '\'')
            .replace('‘', '\'')
            .replace('“', '"')
            .replace('”', '"')
            .replace(Regex("""\s*,\s*"""), ", ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim(',')
            .trim()
    }

    fun normalizeKey(displayName: String): String =
        sanitizeRawArtistTag(displayName).lowercase()

    fun isGenericPlaceholder(raw: String): Boolean {
        val cleaned = normalizeKey(raw)
        return cleaned in GENERIC_PLACEHOLDERS
    }

    fun isCompilationMarker(raw: String): Boolean {
        val cleaned = normalizeKey(raw)
        return cleaned == "various artists" || cleaned == "various" || cleaned == "va" || cleaned == "v.a." ||
            cleaned == "soundtrack" || cleaned == "ost" || cleaned == "original soundtrack"
    }

    fun buildCorpusContext(items: List<ScannedMusicItem>): ArtistCorpusContext {
        val protectedNames = HashSet(ArtistCorpusContext.PROTECTED_CANONICAL_ARTISTS)
        val standalone = HashSet<String>()
        val albumArtistCounts = HashMap<String, Int>()
        val votes = HashMap<String, MutableMap<String, Int>>()

        fun recordVote(display: String, weight: Int) {
            val sanitized = sanitizeRawArtistTag(display)
            val key = sanitized.lowercase()
            if (key.isEmpty() || key in GENERIC_PLACEHOLDERS) return
            val map = votes.getOrPut(key) { HashMap() }
            map[sanitized] = (map[sanitized] ?: 0) + weight
        }

        val supported = items.filter { it.isSupported }

        // Pass 1: Collect solo names and frequent exact AlbumArtist strings
        for (item in supported) {
            val aa = sanitizeRawArtistTag(item.albumArtist)
            val aaKey = aa.lowercase()
            if (aa.isNotEmpty() && aaKey !in GENERIC_PLACEHOLDERS) {
                albumArtistCounts[aaKey] = (albumArtistCounts[aaKey] ?: 0) + 1
                recordVote(aa, 3)
                if (!containsExplicitCollabDelimiter(aa)) {
                    standalone.add(aaKey)
                }
            }

            val ar = sanitizeRawArtistTag(item.displayArtist.ifBlank { item.artist })
            val arKey = ar.lowercase()
            if (ar.isNotEmpty() && arKey !in GENERIC_PLACEHOLDERS) {
                recordVote(ar, 1)
                if (!containsExplicitCollabDelimiter(ar) && !ar.contains("&") && !ar.contains("+") && !ar.contains(",")) {
                    standalone.add(arKey)
                }
            }
        }

        for ((aaKey, count) in albumArtistCounts) {
            if (count >= 2 && !aaKey.contains("feat.") && !aaKey.contains("ft.") && !aaKey.contains("featuring")) {
                // Only protect multi-artist comma strings if NOT clearly two already-known solo artists
                val commaParts = aaKey.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val looksLikeMultiSoloComma = commaParts.size >= 2 && commaParts.all { it in standalone }
                if (!looksLikeMultiSoloComma) {
                    protectedNames.add(aaKey)
                }
            }
        }

        // Also seed standalone from comma/feat first tokens that appear frequently
        for (item in supported) {
            val ar = sanitizeRawArtistTag(item.displayArtist.ifBlank { item.artist })
            if (ar.isEmpty() || ar.lowercase() in GENERIC_PLACEHOLDERS) continue
            val tempCtx = ArtistCorpusContext(protectedNames, standalone, votes)
            for (token in splitArtistString(ar, tempCtx)) {
                recordVote(token, 1)
            }
        }

        return ArtistCorpusContext(
            protectedNormalizedNames = protectedNames,
            standaloneSingleTokenArtists = standalone,
            displayCaseVotes = votes
        )
    }

    private fun containsExplicitCollabDelimiter(raw: String): Boolean {
        return TIER1_SPLIT_REGEX.containsMatchIn(raw) || TIER2_SPLIT_REGEX.containsMatchIn(raw)
    }

    internal fun splitArtistString(raw: String, ctx: ArtistCorpusContext): List<String> {
        val cleaned = sanitizeRawArtistTag(raw)
        if (cleaned.isEmpty() || isGenericPlaceholder(cleaned)) return emptyList()
        if (cleaned.lowercase() in ctx.protectedNormalizedNames) return listOf(cleaned)

        val result = ArrayList<String>(4)
        // Tier 1: Extract parenthesized or inline feat./ft./featuring/with/w/ sections
        val tier1Fragments = splitTier1(cleaned)
        for (frag in tier1Fragments) {
            val fragLower = frag.lowercase()
            if (fragLower in ctx.protectedNormalizedNames) {
                result.add(frag)
                continue
            }
            // Tier 2: ; | • /
            val tier2Fragments = frag.split(TIER2_SPLIT_REGEX).map { it.trim() }.filter { it.isNotEmpty() }
            for (t2 in tier2Fragments) {
                if (t2.lowercase() in ctx.protectedNormalizedNames) {
                    result.add(t2)
                    continue
                }
                // Tier 3: Safe comma splitting
                val tier3Fragments = splitTier3Commas(t2, ctx)
                for (t3 in tier3Fragments) {
                    // Tier 4: Corpus-backed &, +, ×, x
                    val tier4Fragments = splitTier4Conjunctions(t3, ctx)
                    result.addAll(tier4Fragments)
                }
            }
        }

        val seenKeys = HashSet<String>()
        val deduped = ArrayList<String>(result.size)
        for (token in result) {
            val t = token.trim().trim('(', ')', '[', ']', ',', ';')
            val key = t.lowercase()
            if (t.isNotEmpty() && key !in GENERIC_PLACEHOLDERS && seenKeys.add(key)) {
                deduped.add(t)
            }
        }
        return deduped
    }

    private fun splitTier1(input: String): List<String> {
        val out = ArrayList<String>()
        var cursor = 0
        for (match in TIER1_SPLIT_REGEX.findAll(input)) {
            val before = input.substring(cursor, match.range.first).trim()
            if (before.isNotEmpty()) out.add(before)
            val capturedInner = match.groupValues.getOrNull(1)?.trim().orEmpty()
            if (capturedInner.isNotEmpty()) out.add(capturedInner)
            cursor = match.range.last + 1
        }
        if (cursor < input.length) {
            val tail = input.substring(cursor).trim()
            if (tail.isNotEmpty()) out.add(tail)
        }
        return if (out.isEmpty()) listOf(input) else out
    }

    private fun splitTier3Commas(input: String, ctx: ArtistCorpusContext): List<String> {
        val trimmed = input.trim()
        val lower = trimmed.lowercase()
        if (lower in ctx.protectedNormalizedNames || !trimmed.contains(',')) {
            return listOf(trimmed)
        }
        val parts = trimmed.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size <= 1) return parts

        val merged = ArrayList<String>()
        merged.add(parts[0])
        for (i in 1 until parts.size) {
            val right = parts[i]
            val rightLower = right.lowercase()
            val prev = merged.last()
            val combinedLower = "$prev, $right".lowercase()
            val shouldKeepJoined = combinedLower in ctx.protectedNormalizedNames ||
                rightLower in RIGHT_SUFFIX_COMMA ||
                (rightLower.startsWith("the ") && rightLower !in ctx.standaloneSingleTokenArtists)
            if (shouldKeepJoined) {
                merged[merged.lastIndex] = "$prev, $right"
            } else {
                merged.add(right)
            }
        }
        return merged
    }

    private fun splitTier4Conjunctions(input: String, ctx: ArtistCorpusContext): List<String> {
        val trimmed = input.trim()
        val lower = trimmed.lowercase()
        if (lower in ctx.protectedNormalizedNames || AMP_AND_THE_PATTERN.matches(trimmed)) {
            return listOf(trimmed)
        }
        val parts = trimmed.split(TIER4_SPLIT_REGEX).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size <= 1) return parts
        val hasCorpusEvidence = parts.any { it.lowercase() in ctx.standaloneSingleTokenArtists }
        return if (hasCorpusEvidence) parts else listOf(trimmed)
    }

    fun resolveTrackArtists(
        rawAlbumArtist: String,
        rawArtist: String,
        ctx: ArtistCorpusContext = ArtistCorpusContext()
    ): ResolvedTrackArtists {
        val aaTokens = if (!isGenericPlaceholder(rawAlbumArtist)) {
            splitArtistString(rawAlbumArtist, ctx)
        } else {
            emptyList()
        }
        val artistTokens = splitArtistString(rawArtist, ctx)

        val rawPrimary = when {
            aaTokens.isNotEmpty() -> aaTokens.first()
            artistTokens.isNotEmpty() -> artistTokens.first()
            else -> "Unknown Artist"
        }
        val primaryKey = normalizeKey(rawPrimary).ifEmpty { "unknown artist" }
        val primaryDisplay = if (primaryKey == "unknown artist") {
            "Unknown Artist"
        } else {
            ctx.pickCanonicalDisplay(primaryKey, rawPrimary)
        }

        val featuredDisplays = ArrayList<String>()
        val featuredKeys = ArrayList<String>()
        val seen = HashSet<String>().apply { add(primaryKey) }

        fun appendFeatured(candidates: List<String>) {
            for (cand in candidates) {
                val key = normalizeKey(cand)
                if (key.isEmpty() || key == "unknown artist" || !seen.add(key)) continue
                featuredKeys.add(key)
                featuredDisplays.add(ctx.pickCanonicalDisplay(key, cand))
            }
        }

        if (aaTokens.size > 1) appendFeatured(aaTokens.drop(1))
        if (artistTokens.isNotEmpty()) appendFeatured(artistTokens)

        return ResolvedTrackArtists(
            primaryArtist = primaryDisplay,
            primaryKey = primaryKey,
            featuredArtists = featuredDisplays,
            featuredKeys = featuredKeys
        )
    }
}
