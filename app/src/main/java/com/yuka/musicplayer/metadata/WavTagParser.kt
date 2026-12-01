package com.yuka.musicplayer.metadata

import com.yuka.musicplayer.metadata.BinaryStreamReader.extractYear
import com.yuka.musicplayer.metadata.BinaryStreamReader.readFully
import com.yuka.musicplayer.metadata.BinaryStreamReader.readLeInt
import com.yuka.musicplayer.metadata.BinaryStreamReader.readLeShort
import com.yuka.musicplayer.metadata.BinaryStreamReader.readSyncsafeInt
import com.yuka.musicplayer.metadata.BinaryStreamReader.skipFully
import java.io.File

/**
 * Native binary parser for RIFF/WAVE chunks (`fmt `, `data`, `LIST/INFO`, and embedded `id3 `/`ID3 `).
 */
internal object WavTagParser {

    private const val MAX_METADATA_CHUNK_BYTES = 1024L * 1024L

    fun readWavTags(file: File, fallback: AudioFileTags): AudioFileTags {
        file.inputStream().buffered().use { stream ->
            val riffHeader = ByteArray(12)
            if (stream.read(riffHeader) != 12) return fallback
            val riffMagic = String(riffHeader, 0, 4, Charsets.US_ASCII)
            val waveMagic = String(riffHeader, 8, 4, Charsets.US_ASCII)
            if (riffMagic != "RIFF" || waveMagic != "WAVE") return fallback

            var title: String? = null
            var artist: String? = null
            var album: String? = null
            var albumArtist: String? = null
            var genre: String? = null
            var year = 0
            var trackNumber = 0
            var composer: String? = null
            var byteRate = 0
            var dataBytes = 0L
            var lyrics: String? = null
            var wavChannels = 2
            var wavSampleRate = 0
            var wavBitsPerSample = 16
            var wavIsFloat = false

            val chunkHeader = ByteArray(8)
            while (stream.read(chunkHeader) == 8) {
                val chunkId = String(chunkHeader, 0, 4, Charsets.US_ASCII)
                val chunkSize = readLeInt(chunkHeader, 4).toLong() and 0xFFFFFFFFL
                val paddedSize = if (chunkSize % 2 != 0L) chunkSize + 1 else chunkSize

                when (chunkId) {
                    "fmt " -> {
                        if (chunkSize in 16..MAX_METADATA_CHUNK_BYTES) {
                            val fmtData = ByteArray(chunkSize.toInt())
                            stream.readFully(fmtData)
                            val formatTag = readLeShort(fmtData, 0) and 0xFFFF
                            wavIsFloat = when {
                                formatTag == 3 -> true
                                formatTag == 0xFFFE && fmtData.size >= 26 ->
                                    (readLeShort(fmtData, 24) and 0xFFFF) == 3
                                else -> false
                            }
                            wavChannels = readLeShort(fmtData, 2).coerceAtLeast(1)
                            wavSampleRate = readLeInt(fmtData, 4)
                            byteRate = readLeInt(fmtData, 8)
                            wavBitsPerSample = readLeShort(fmtData, 14).coerceAtLeast(8)
                            if (paddedSize > chunkSize) stream.skipFully(paddedSize - chunkSize)
                        } else {
                            stream.skipFully(paddedSize)
                        }
                    }
                    "data" -> {
                        dataBytes = chunkSize
                        stream.skipFully(paddedSize)
                    }
                    "LIST" -> {
                        if (chunkSize >= 4) {
                            val listTypeBytes = ByteArray(4)
                            stream.readFully(listTypeBytes)
                            val listType = String(listTypeBytes, Charsets.US_ASCII)
                            if (listType == "INFO") {
                                var bytesRemaining = chunkSize - 4
                                val subHeader = ByteArray(8)
                                while (bytesRemaining >= 8) {
                                    if (stream.read(subHeader) != 8) break
                                    bytesRemaining -= 8
                                    val subId = String(subHeader, 0, 4, Charsets.US_ASCII)
                                    val subLen = readLeInt(subHeader, 4).toLong() and 0xFFFFFFFFL
                                    val paddedLen = if (subLen % 2 != 0L) subLen + 1 else subLen
                                    if (subLen in 1..4096 && bytesRemaining >= subLen) {
                                        val subData = ByteArray(subLen.toInt())
                                        stream.readFully(subData)
                                        val text = String(subData, Charsets.UTF_8).trimEnd('\u0000', ' ')
                                        when (subId) {
                                            "INAM" -> if (title == null) title = text
                                            "IART" -> if (artist == null) artist = text
                                            "IPRD" -> if (album == null) album = text
                                            "IGNR" -> if (genre == null) genre = text
                                            "ICRD" -> if (year == 0) year = extractYear(text)
                                            "ITRK" -> if (trackNumber == 0) {
                                                trackNumber = text.split("/")[0].trim().toIntOrNull() ?: 0
                                            }
                                        }
                                        if (paddedLen > subLen) {
                                            stream.skipFully(paddedLen - subLen)
                                        }
                                        bytesRemaining -= paddedLen
                                    } else {
                                        stream.skipFully(paddedLen)
                                        bytesRemaining -= paddedLen
                                    }
                                }
                                if (paddedSize > chunkSize) stream.skipFully(paddedSize - chunkSize)
                            } else {
                                stream.skipFully(paddedSize - 4)
                            }
                        } else {
                            stream.skipFully(paddedSize)
                        }
                    }
                    "id3 ", "ID3 " -> {
                        if (chunkSize in 1..MAX_METADATA_CHUNK_BYTES) {
                            val rawChunk = ByteArray(chunkSize.toInt())
                            stream.readFully(rawChunk)
                            if (paddedSize > chunkSize) stream.skipFully(paddedSize - chunkSize)

                            // Bug #6 fix: RIFF embedded "id3 " chunks normally contain a full 10-byte
                            // "ID3" header + syncsafe tag size before the frames.
                            val parsedId3 = if (rawChunk.size >= 10 &&
                                String(rawChunk, 0, 3, Charsets.US_ASCII) == "ID3"
                            ) {
                                val majorVersion = rawChunk[3].toInt() and 0xFF
                                val syncsafeSize = readSyncsafeInt(rawChunk, 6).coerceAtLeast(0)
                                val frameEnd = minOf(rawChunk.size, 10 + syncsafeSize)
                                val framePayload = rawChunk.copyOfRange(10, frameEnd)
                                Id3v2TagParser.parseId3Bytes(framePayload, isId3v24 = majorVersion >= 4)
                            } else {
                                Id3v2TagParser.parseId3Bytes(rawChunk, isId3v24 = false)
                            }

                            if (title == null) title = parsedId3.title.ifBlank { null }
                            if (artist == null) artist = parsedId3.artist.ifBlank { null }
                            if (album == null) album = parsedId3.album.ifBlank { null }
                            if (albumArtist == null) albumArtist = parsedId3.albumArtist.ifBlank { null }
                            if (genre == null) genre = parsedId3.genre.ifBlank { null }
                            if (year == 0) year = parsedId3.year
                            if (trackNumber == 0) trackNumber = parsedId3.trackNumber
                            if (composer == null) composer = parsedId3.composer.ifBlank { null }
                            if (lyrics == null) lyrics = parsedId3.lyrics
                        } else {
                            stream.skipFully(paddedSize)
                        }
                    }
                    else -> stream.skipFully(paddedSize)
                }
            }

            val durationMs = if (byteRate > 0 && dataBytes > 0) (dataBytes * 1000L) / byteRate else 0L
            val bitrateKbps = if (byteRate > 0) (byteRate * 8) / 1000 else 0
            return AudioFileTags(
                title = title?.ifBlank { null } ?: fallback.title,
                artist = artist?.ifBlank { null } ?: fallback.artist,
                album = album?.ifBlank { null } ?: fallback.album,
                albumArtist = albumArtist ?: "",
                genre = genre ?: "",
                trackNumber = trackNumber,
                year = year,
                composer = composer ?: "",
                durationMs = durationMs,
                lyrics = lyrics,
                sampleRate = wavSampleRate,
                bitsPerSample = wavBitsPerSample,
                channels = wavChannels,
                bitrateKbps = bitrateKbps,
                isFloatPcm = wavIsFloat
            )
        }
    }
}
