package com.yuka.musicplayer.util

import com.yuka.musicplayer.metadata.AudioTagReader
import com.yuka.musicplayer.model.LyricLine
import com.yuka.musicplayer.model.ParsedLyrics
import java.io.File
import java.nio.charset.Charset

/**
 * Resolves companion `.lrc`/`.txt` or embedded track lyrics and delegates parsing to [LrcLyricsParser].
 */
object LyricsHelper {

    fun parseLrc(content: String): ParsedLyrics = LrcLyricsParser.parseLrc(content)

    fun findActiveLineIndex(lines: List<LyricLine>, currentPositionSec: Double): Int =
        LrcLyricsParser.findActiveLineIndex(lines, currentPositionSec)

    /**
     * Looks for companion .lrc or .txt files or embedded tags for a given audio file.
     */
    fun findLyricsForTrack(trackFile: File?): ParsedLyrics? {
        if (trackFile == null || !trackFile.exists()) return null

        val parentDir = trackFile.parentFile
        val baseName = trackFile.nameWithoutExtension
        val candidateExtensions = listOf("lrc", "txt", "LRC", "TXT")

        // 1. Check companion files in the same directory ($baseName.lrc / $baseName.txt)
        readFirstNonBlankLyrics(parentDir, baseName, candidateExtensions)?.let { return it }

        // 2. Check embedded audio tags (FLAC Vorbis Comments, WAV/MP3 ID3 USLT / SYLT / LYRICS)
        try {
            val embedded = AudioTagReader.extractEmbeddedLyrics(trackFile)
            if (!embedded.isNullOrBlank()) {
                return parseLrc(embedded)
            }
        } catch (_: Exception) {}

        // 3. Check generic lyrics.lrc / lyrics.txt in the album folder
        return readFirstNonBlankLyrics(parentDir, "lyrics", candidateExtensions)
    }

    private fun readFirstNonBlankLyrics(
        parentDir: File?,
        stem: String,
        extensions: List<String>
    ): ParsedLyrics? {
        if (parentDir == null || !parentDir.exists()) return null
        for (ext in extensions) {
            val candidate = File(parentDir, "$stem.$ext")
            if (candidate.exists() && candidate.isFile && candidate.length() > 0) {
                val text = runCatching { candidate.readText(Charset.forName("UTF-8")) }.getOrNull()
                if (!text.isNullOrBlank()) {
                    return parseLrc(text)
                }
            }
        }
        return null
    }
}
