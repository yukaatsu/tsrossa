package com.yuka.musicplayer.metadata

import com.yuka.musicplayer.metadata.BinaryStreamReader.extractYear
import com.yuka.musicplayer.metadata.BinaryStreamReader.readFully
import com.yuka.musicplayer.metadata.BinaryStreamReader.readLeInt
import com.yuka.musicplayer.metadata.BinaryStreamReader.skipFully
import java.io.File

/**
 * Native binary parser for FLAC STREAMINFO and VORBIS_COMMENT metadata blocks.
 */
internal object FlacTagParser {

    fun readFlacTags(file: File, fallback: AudioFileTags): AudioFileTags {
        file.inputStream().buffered().use { stream ->
            val magic = ByteArray(4)
            if (stream.read(magic) != 4 || String(magic, Charsets.US_ASCII) != "fLaC") {
                return fallback
            }

            var title: String? = null
            val artistValues = mutableListOf<String>()
            var album: String? = null
            var albumArtist: String? = null
            var genre: String? = null
            var trackNumber = 0
            var year = 0
            var composer: String? = null
            var durationMs = 0L
            var lyrics: String? = null
            var flacSampleRate = 0
            var flacBitsPerSample = 0
            var flacChannels = 2

            var isLast = false
            while (!isLast) {
                val headerByte = stream.read()
                if (headerByte == -1) break
                isLast = (headerByte and 0x80) != 0
                val blockType = headerByte and 0x7F

                val length = (stream.read() shl 16) or (stream.read() shl 8) or stream.read()
                if (length < 0) break

                when (blockType) {
                    0 -> {
                        if (length >= 34) {
                            val data = ByteArray(length)
                            stream.readFully(data)
                            val b10 = data[10].toInt() and 0xFF
                            val b11 = data[11].toInt() and 0xFF
                            val b12 = data[12].toInt() and 0xFF
                            val b13 = data[13].toInt() and 0xFF
                            flacSampleRate = (b10 shl 12) or (b11 shl 4) or ((b12 ushr 4) and 0x0F)
                            flacChannels = ((b12 ushr 1) and 0x07) + 1
                            flacBitsPerSample = (((b12 and 1) shl 4) or ((b13 ushr 4) and 0x0F)) + 1

                            val s13 = data[13].toLong() and 0x0F
                            val s14 = data[14].toLong() and 0xFF
                            val s15 = data[15].toLong() and 0xFF
                            val s16 = data[16].toLong() and 0xFF
                            val s17 = data[17].toLong() and 0xFF
                            val totalSamples = (s13 shl 32) or (s14 shl 24) or (s15 shl 16) or (s16 shl 8) or s17

                            if (flacSampleRate > 0) {
                                durationMs = (totalSamples * 1000L) / flacSampleRate
                            }
                        } else {
                            stream.skipFully(length.toLong())
                        }
                    }
                    4 -> {
                        val data = ByteArray(length)
                        stream.readFully(data)
                        var offset = 0

                        if (offset + 4 <= length) {
                            val vendorLen = readLeInt(data, offset)
                            offset += 4 + vendorLen

                            if (offset + 4 <= length) {
                                val commentCount = readLeInt(data, offset)
                                offset += 4

                                val maxComments = minOf(commentCount, 1000)
                                for (i in 0 until maxComments) {
                                    if (offset + 4 > length) break
                                    val commentLen = readLeInt(data, offset)
                                    offset += 4
                                    if (offset + commentLen > length || commentLen < 0) break
                                    val comment = String(data, offset, commentLen, Charsets.UTF_8)
                                    offset += commentLen

                                    val eqIdx = comment.indexOf('=')
                                    if (eqIdx != -1) {
                                        val key = comment.substring(0, eqIdx).trim().uppercase()
                                        val value = comment.substring(eqIdx + 1).trim()
                                        when (key) {
                                            "TITLE" -> if (title == null) title = value
                                            "ARTIST" -> if (value.isNotBlank()) artistValues.add(value)
                                            "ALBUM" -> if (album == null) album = value
                                            "ALBUMARTIST", "ALBUM_ARTIST", "ALBUM ARTIST" -> if (albumArtist == null) albumArtist = value
                                            "GENRE" -> if (genre == null) genre = value
                                            "DATE", "YEAR" -> if (year == 0) year = extractYear(value)
                                            "TRACKNUMBER", "TRACK" -> {
                                                if (trackNumber == 0) {
                                                    trackNumber = value.split("/")[0].trim().toIntOrNull() ?: 0
                                                }
                                            }
                                            "COMPOSER" -> if (composer == null) composer = value
                                            "LYRICS", "UNSYNCEDLYRICS", "SYNCEDLYRICS" -> {
                                                if (lyrics == null && value.isNotBlank()) lyrics = value
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> stream.skipFully(length.toLong())
                }
            }

            val bitrateKbps = if (durationMs > 0) {
                ((file.length() * 8.0) / (durationMs / 1000.0) / 1000.0).toInt()
            } else 0

            val joinedArtist = artistValues.distinct().joinToString(", ").ifBlank { null }
            return AudioFileTags(
                title = title?.ifBlank { null } ?: fallback.title,
                artist = joinedArtist ?: fallback.artist,
                album = album?.ifBlank { null } ?: fallback.album,
                albumArtist = albumArtist ?: "",
                genre = genre ?: "",
                trackNumber = trackNumber,
                year = year,
                composer = composer ?: "",
                durationMs = durationMs,
                lyrics = lyrics,
                sampleRate = flacSampleRate,
                bitsPerSample = flacBitsPerSample,
                channels = flacChannels,
                bitrateKbps = bitrateKbps
            )
        }
    }
}
