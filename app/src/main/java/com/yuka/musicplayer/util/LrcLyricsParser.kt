package com.yuka.musicplayer.util

import com.yuka.musicplayer.model.LyricLine
import com.yuka.musicplayer.model.LyricWord
import com.yuka.musicplayer.model.ParsedLyrics
import com.yuka.musicplayer.model.VoiceType

/**
 * Pure-Kotlin LRC / Enhanced Word-Synced LRC parser and active-line index resolver.
 */
object LrcLyricsParser {

    private val LINE_TIMESTAMP_REGEX = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]")
    private val WORD_TIMESTAMP_REGEX = Regex("<(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?>")
    private val HEADER_TAG_REGEX = Regex("^\\[[a-zA-Z]+:[^\\]]*\\]$")
    private val VOICE_PREFIX_REGEX = Regex("^\\s*(v1|v2|v3|bg)\\s*:\\s*", RegexOption.IGNORE_CASE)
    private val INLINE_BG_REGEX = Regex("\\[bg:\\s*([^\\]]+)\\]", RegexOption.IGNORE_CASE)
    private val STRIP_ANGLE_TAG_REGEX = Regex("<[^>]*>")

    private data class RawParsedWords(
        val words: List<LyricWord>,
        val cleanText: String,
        val firstTimestampSec: Double?,
        val lastTimestampSec: Double?
    )

    fun parseLrc(content: String): ParsedLyrics {
        if (content.isBlank()) {
            return ParsedLyrics(isSynced = false, isWordSynced = false, lines = emptyList(), plainText = "")
        }

        val rawLines = content.lines()
        val parsedLines = mutableListOf<LyricLine>()

        for (rawLine in rawLines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (HEADER_TAG_REGEX.matches(line)) continue

            val lineMatches = LINE_TIMESTAMP_REGEX.findAll(line).toList()
            val hasExplicitLineTimestamp = lineMatches.isNotEmpty()

            var contentWithoutLineTags = line
            for (lm in lineMatches) {
                contentWithoutLineTags = contentWithoutLineTags.replace(lm.value, "")
            }
            contentWithoutLineTags = contentWithoutLineTags.trim()

            var backgroundText: String? = null
            var backgroundWords: List<LyricWord> = emptyList()
            val bgMatch = INLINE_BG_REGEX.find(contentWithoutLineTags)
            if (bgMatch != null) {
                val bgRaw = bgMatch.groupValues[1]
                contentWithoutLineTags = contentWithoutLineTags.replace(bgMatch.value, "").trim()
                val bgParsed = parseWordsFromText(bgRaw)
                backgroundText = bgParsed.cleanText
                backgroundWords = bgParsed.words
            }

            var voiceType = VoiceType.PRIMARY
            val voiceMatch = VOICE_PREFIX_REGEX.find(contentWithoutLineTags)
            if (voiceMatch != null) {
                val prefix = voiceMatch.groupValues[1].lowercase()
                voiceType = when (prefix) {
                    "v2" -> VoiceType.SECONDARY
                    "v3" -> VoiceType.ENSEMBLE
                    "bg" -> VoiceType.BACKGROUND
                    else -> VoiceType.PRIMARY
                }
                contentWithoutLineTags = contentWithoutLineTags.replace(voiceMatch.value, "").trim()
            }

            val wordResult = parseWordsFromText(contentWithoutLineTags)
            val words = wordResult.words
            val cleanLineText = wordResult.cleanText

            if (hasExplicitLineTimestamp) {
                for (lm in lineMatches) {
                    val lineTime = parseTimestamp(lm)
                    val endTime = if (words.isNotEmpty()) words.last().endTimeSec else lineTime + 4.0
                    parsedLines.add(
                        LyricLine(
                            timeSec = lineTime,
                            endTimeSec = endTime,
                            text = cleanLineText,
                            words = words,
                            voiceType = voiceType,
                            backgroundText = backgroundText,
                            backgroundWords = backgroundWords
                        )
                    )
                }
            } else if (words.isNotEmpty() && wordResult.firstTimestampSec != null) {
                val lineTime = wordResult.firstTimestampSec
                val prev = parsedLines.lastOrNull()

                val shouldMergeIntoPrev = prev != null &&
                    prev.words.isNotEmpty() &&
                    voiceMatch == null &&
                    (lineTime - prev.words.last().startTimeSec) in 0.0..2.2

                if (shouldMergeIntoPrev && prev != null) {
                    val updatedPrevWords = prev.words.toMutableList()
                    val lastPrevWord = updatedPrevWords.removeAt(updatedPrevWords.lastIndex)
                    updatedPrevWords.add(lastPrevWord.copy(endTimeSec = lineTime))
                    updatedPrevWords.addAll(words)

                    val mergedText = if (prev.text.endsWith(" ") || cleanLineText.startsWith(" ")) {
                        prev.text + cleanLineText
                    } else {
                        "${prev.text} $cleanLineText"
                    }.trim()

                    parsedLines[parsedLines.lastIndex] = prev.copy(
                        endTimeSec = words.last().endTimeSec,
                        text = mergedText,
                        words = updatedPrevWords
                    )
                } else {
                    parsedLines.add(
                        LyricLine(
                            timeSec = lineTime,
                            endTimeSec = words.last().endTimeSec,
                            text = cleanLineText,
                            words = words,
                            voiceType = voiceType,
                            backgroundText = backgroundText,
                            backgroundWords = backgroundWords
                        )
                    )
                }
            }
        }

        return if (parsedLines.isNotEmpty()) {
            parsedLines.sortBy { it.timeSec }

            for (i in 0 until parsedLines.size) {
                val curr = parsedLines[i]
                if (curr.words.isEmpty()) {
                    val nextTime = if (i + 1 < parsedLines.size) parsedLines[i + 1].timeSec else (curr.timeSec + 4.0)
                    val estimatedEnd = curr.timeSec + (nextTime - curr.timeSec).coerceIn(1.2, 5.5)
                    parsedLines[i] = curr.copy(endTimeSec = estimatedEnd)
                }
            }

            val hasWords = parsedLines.any { it.words.isNotEmpty() }
            val cleanPlainText = parsedLines.joinToString("\n") { it.text }

            ParsedLyrics(
                isSynced = true,
                isWordSynced = hasWords,
                lines = parsedLines,
                plainText = cleanPlainText
            )
        } else {
            val cleaned = content.lines()
                .filter { !HEADER_TAG_REGEX.matches(it.trim()) }
                .joinToString("\n") { raw ->
                    raw.replace(LINE_TIMESTAMP_REGEX, "")
                        .replace(WORD_TIMESTAMP_REGEX, "")
                        .replace(VOICE_PREFIX_REGEX, "")
                        .replace(INLINE_BG_REGEX, "")
                        .trim()
                }.trim()

            ParsedLyrics(
                isSynced = false,
                isWordSynced = false,
                lines = emptyList(),
                plainText = cleaned
            )
        }
    }

    private fun parseWordsFromText(text: String): RawParsedWords {
        val matches = WORD_TIMESTAMP_REGEX.findAll(text).toList()
        if (matches.isEmpty()) {
            val clean = text.replace(STRIP_ANGLE_TAG_REGEX, "").trim()
            return RawParsedWords(emptyList(), clean, null, null)
        }

        val parsedWords = mutableListOf<LyricWord>()
        var firstTimestamp: Double? = null
        var lastTimestamp: Double? = null

        for (i in matches.indices) {
            val currMatch = matches[i]
            val currTime = parseTimestamp(currMatch)
            if (firstTimestamp == null) firstTimestamp = currTime
            lastTimestamp = currTime

            val textStart = currMatch.range.last + 1
            val textEnd = if (i + 1 < matches.size) matches[i + 1].range.first else text.length
            val rawWord = if (textStart <= textEnd) text.substring(textStart, textEnd) else ""

            if (rawWord.trim().isEmpty() && i == matches.lastIndex && parsedWords.isNotEmpty()) {
                val lastIdx = parsedWords.lastIndex
                val last = parsedWords.removeAt(lastIdx)
                parsedWords.add(last.copy(endTimeSec = currTime))
                continue
            }

            val nextTime = if (i + 1 < matches.size) {
                parseTimestamp(matches[i + 1])
            } else {
                currTime + 0.6
            }

            if (rawWord.isNotEmpty()) {
                parsedWords.add(
                    LyricWord(
                        startTimeSec = currTime,
                        endTimeSec = maxOf(currTime + 0.05, nextTime),
                        text = rawWord
                    )
                )
            }
        }

        val cleanText = if (parsedWords.isNotEmpty()) {
            parsedWords.joinToString("") { it.text }.trim()
        } else {
            text.replace(WORD_TIMESTAMP_REGEX, "").trim()
        }

        return RawParsedWords(parsedWords, cleanText, firstTimestamp, lastTimestamp)
    }

    private fun parseTimestamp(match: MatchResult): Double {
        val minutes = match.groupValues[1].toLongOrNull() ?: 0L
        val seconds = match.groupValues[2].toLongOrNull() ?: 0L
        val fractionStr = match.groupValues[3]
        val fractionSec = when {
            fractionStr.isEmpty() -> 0.0
            fractionStr.length == 1 -> fractionStr.toDouble() / 10.0
            fractionStr.length == 2 -> fractionStr.toDouble() / 100.0
            else -> fractionStr.toDouble() / 1000.0
        }
        return minutes * 60.0 + seconds + fractionSec
    }

    /**
     * Finds the index of the currently active line for a given playback time in seconds.
     * Returns -1 if playback is before the first lyric line.
     */
    fun findActiveLineIndex(lines: List<LyricLine>, currentPositionSec: Double): Int {
        if (lines.isEmpty() || currentPositionSec < lines.first().timeSec) {
            return -1
        }
        var activeIdx = -1
        for (i in lines.indices) {
            if (lines[i].timeSec <= currentPositionSec) {
                activeIdx = i
            } else {
                break
            }
        }
        return activeIdx
    }
}
