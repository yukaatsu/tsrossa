package com.yuka.musicplayer.metadata

import com.yuka.musicplayer.metadata.BinaryStreamReader.extractYear
import com.yuka.musicplayer.metadata.BinaryStreamReader.readFully
import com.yuka.musicplayer.metadata.BinaryStreamReader.readSyncsafeInt
import com.yuka.musicplayer.metadata.BinaryStreamReader.resolveId3Charset
import java.io.File

/**
 * Native binary parser for ID3v2.3 / ID3v2.4 frames (MP3 & embedded WAV ID3 chunks).
 */
internal object Id3v2TagParser {

    fun readId3Tags(file: File, fallback: AudioFileTags): AudioFileTags {
        file.inputStream().buffered().use { stream ->
            val header = ByteArray(10)
            if (stream.read(header) != 10) return fallback
            if (String(header, 0, 3, Charsets.US_ASCII) != "ID3") return fallback

            val majorVersion = header[3].toInt() and 0xFF
            val tagSize = readSyncsafeInt(header, 6)
            if (tagSize <= 0) return fallback

            val tagData = ByteArray(minOf(tagSize, 256 * 1024))
            stream.readFully(tagData)
            val parsed = parseId3Bytes(tagData, isId3v24 = majorVersion >= 4)

            return AudioFileTags(
                title = parsed.title.ifBlank { fallback.title },
                artist = parsed.artist.ifBlank { fallback.artist },
                album = parsed.album.ifBlank { fallback.album },
                albumArtist = parsed.albumArtist,
                genre = parsed.genre,
                trackNumber = parsed.trackNumber,
                year = parsed.year,
                composer = parsed.composer,
                durationMs = parsed.durationMs,
                lyrics = parsed.lyrics,
                sampleRate = parsed.sampleRate,
                bitsPerSample = parsed.bitsPerSample,
                channels = parsed.channels,
                bitrateKbps = parsed.bitrateKbps
            )
        }
    }

    fun parseId3Bytes(data: ByteArray, isId3v24: Boolean = false): AudioFileTags {
        var offset = 0
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var albumArtist: String? = null
        var genre: String? = null
        var trackNumber = 0
        var year = 0
        var composer: String? = null
        var lyrics: String? = null

        while (offset + 10 <= data.size) {
            val frameId = String(data, offset, 4, Charsets.US_ASCII)
            if (frameId.any { it !in 'A'..'Z' && it !in '0'..'9' }) break

            val frameSize = if (isId3v24) {
                readSyncsafeInt(data, offset + 4)
            } else {
                ((data[offset + 4].toInt() and 0xFF) shl 24) or
                    ((data[offset + 5].toInt() and 0xFF) shl 16) or
                    ((data[offset + 6].toInt() and 0xFF) shl 8) or
                    (data[offset + 7].toInt() and 0xFF)
            }
            offset += 10

            if (frameSize <= 0 || offset + frameSize > data.size) break

            when (frameId) {
                "TIT2" -> if (title == null) title = parseId3Text(data, offset, frameSize)
                "TPE1" -> if (artist == null) artist = parseId3Text(data, offset, frameSize)
                "TALB" -> if (album == null) album = parseId3Text(data, offset, frameSize)
                "TPE2" -> if (albumArtist == null) albumArtist = parseId3Text(data, offset, frameSize)
                "TCON" -> if (genre == null) genre = parseId3Text(data, offset, frameSize)
                "TRCK" -> if (trackNumber == 0) {
                    val text = parseId3Text(data, offset, frameSize)
                    trackNumber = text.split("/")[0].trim().toIntOrNull() ?: 0
                }
                "TYER", "TDRC" -> if (year == 0) {
                    year = extractYear(parseId3Text(data, offset, frameSize))
                }
                "TCOM" -> if (composer == null) composer = parseId3Text(data, offset, frameSize)
                "USLT", "SYLT" -> {
                    if (lyrics == null) {
                        val uslt = parseId3Uslt(data, offset, frameSize)
                        if (uslt.isNotBlank()) lyrics = uslt
                    }
                }
                "TXXX" -> {
                    if (lyrics == null) {
                        val txxx = parseId3Txxx(data, offset, frameSize)
                        if (txxx != null && (txxx.first.contains("LYRICS", ignoreCase = true) ||
                                txxx.second.contains("[00:", ignoreCase = true))
                        ) {
                            lyrics = txxx.second
                        }
                    }
                }
            }
            offset += frameSize
        }

        return AudioFileTags(
            title = title ?: "",
            artist = artist ?: "",
            album = album ?: "",
            albumArtist = albumArtist ?: "",
            genre = genre ?: "",
            trackNumber = trackNumber,
            year = year,
            composer = composer ?: "",
            lyrics = lyrics
        )
    }

    private fun parseId3Text(data: ByteArray, offset: Int, size: Int): String {
        if (size <= 1) return ""
        val charset = resolveId3Charset(data[offset].toInt() and 0xFF)
        val textBytes = data.copyOfRange(offset + 1, offset + size)
        return String(textBytes, charset)
            .trim('\u0000', ' ')
            .replace(Regex("\\u0000+"), ", ")
            .trim()
    }

    private fun parseId3Uslt(data: ByteArray, offset: Int, size: Int): String {
        if (size <= 5) return ""
        val encodingByte = data[offset].toInt() and 0xFF
        val charset = resolveId3Charset(encodingByte)
        var pos = offset + 4
        val end = offset + size

        pos = findNullTerminatorEnd(data, pos, end, encodingByte)
        if (pos >= end) return ""
        val textBytes = data.copyOfRange(pos, end)
        return String(textBytes, charset).trim('\u0000', ' ')
    }

    private fun parseId3Txxx(data: ByteArray, offset: Int, size: Int): Pair<String, String>? {
        if (size <= 2) return null
        val encodingByte = data[offset].toInt() and 0xFF
        val charset = resolveId3Charset(encodingByte)
        val descStart = offset + 1
        val end = offset + size
        val termPos = findNullTerminatorStart(data, descStart, end, encodingByte)
        val descBytes = data.copyOfRange(descStart, minOf(termPos, end))
        val description = String(descBytes, charset).trim('\u0000', ' ')

        val valueStart = if (encodingByte == 1 || encodingByte == 2) termPos + 2 else termPos + 1
        if (valueStart >= end) return Pair(description, "")
        val valueBytes = data.copyOfRange(valueStart, end)
        val value = String(valueBytes, charset).trim('\u0000', ' ')
        return Pair(description, value)
    }

    private fun findNullTerminatorStart(data: ByteArray, start: Int, end: Int, encodingByte: Int): Int {
        var pos = start
        if (encodingByte == 1 || encodingByte == 2) {
            while (pos + 1 < end) {
                if (data[pos] == 0.toByte() && data[pos + 1] == 0.toByte()) break
                pos += 2
            }
        } else {
            while (pos < end) {
                if (data[pos] == 0.toByte()) break
                pos += 1
            }
        }
        return pos
    }

    private fun findNullTerminatorEnd(data: ByteArray, start: Int, end: Int, encodingByte: Int): Int {
        val termStart = findNullTerminatorStart(data, start, end, encodingByte)
        return if (encodingByte == 1 || encodingByte == 2) {
            if (termStart + 1 < end) termStart + 2 else termStart
        } else {
            if (termStart < end) termStart + 1 else termStart
        }
    }
}
