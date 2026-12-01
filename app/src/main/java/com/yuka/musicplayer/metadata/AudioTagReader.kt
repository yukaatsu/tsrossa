package com.yuka.musicplayer.metadata

import com.yuka.musicplayer.util.TrackTitleParser
import java.io.File

data class AudioFileTags(
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String = "",
    val genre: String = "",
    val trackNumber: Int = 0,
    val year: Int = 0,
    val composer: String = "",
    val durationMs: Long = 0L,
    val lyrics: String? = null,
    val sampleRate: Int = 0,
    val bitsPerSample: Int = 0,
    val channels: Int = 2,
    val bitrateKbps: Int = 0,
    val isFloatPcm: Boolean = false
)

object AudioTagReader {

    fun readTags(file: File): AudioFileTags {
        if (!file.exists() || !file.isFile || file.length() < 12) {
            return fallbackTags(file)
        }

        val fallback = fallbackTags(file)
        return try {
            when (file.extension.lowercase()) {
                "flac" -> FlacTagParser.readFlacTags(file, fallback)
                "wav", "wave" -> WavTagParser.readWavTags(file, fallback)
                "mp3" -> Id3v2TagParser.readId3Tags(file, fallback)
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    fun extractEmbeddedLyrics(file: File): String? {
        val tags = readTags(file)
        return tags.lyrics?.trim()?.ifEmpty { null }
    }

    internal fun fallbackTags(file: File): AudioFileTags {
        val (parsedTitle, parsedArtist) = TrackTitleParser.parse(file.nameWithoutExtension)
        val title = parsedTitle.ifBlank { file.nameWithoutExtension }
        val artist = parsedArtist.ifBlank { "Unknown Artist" }
        val parent = file.parentFile
        val album = if (parent != null && parent.name.isNotBlank() && !parent.name.equals("Music", ignoreCase = true)) {
            parent.name
        } else {
            "Unknown Album"
        }
        return AudioFileTags(
            title = title,
            artist = artist,
            album = album
        )
    }
}
