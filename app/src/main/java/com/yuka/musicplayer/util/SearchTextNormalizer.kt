package com.yuka.musicplayer.util

import java.text.Normalizer

/**
 * Pure-Kotlin Unicode normalization and tokenization primitives for search matching.
 * Preserves Japanese dakuten/handakuten while folding Latin diacritics and unifying punctuation.
 */
object SearchTextNormalizer {

    /**
     * Basic normalization:
     * - Fast-path for plain ASCII strings.
     * - Unicode NFKC + strips ONLY Latin combining diacritical marks (U+0300..U+036F) so
     *   Japanese dakuten/handakuten (U+3099/U+309A) remain intact.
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

    internal fun splitTokens(normalized: String): List<String> {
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

    internal fun splitWords(normalized: String): List<String> {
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
