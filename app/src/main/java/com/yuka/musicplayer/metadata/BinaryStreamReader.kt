package com.yuka.musicplayer.metadata

import java.io.InputStream
import java.nio.charset.Charset

/**
 * Shared low-level binary stream readers, year extractor, and ID3 encoding resolver.
 */
internal object BinaryStreamReader {

    private val YEAR_REGEX = Regex("\\b(19\\d{2}|20\\d{2})\\b")

    fun extractYear(str: String): Int {
        val match = YEAR_REGEX.find(str)
        return match?.value?.toIntOrNull() ?: 0
    }

    fun resolveId3Charset(encodingByte: Int): Charset = when (encodingByte) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> Charsets.ISO_8859_1
    }

    fun readLeInt(data: ByteArray, offset: Int): Int {
        return (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8) or
            ((data[offset + 2].toInt() and 0xFF) shl 16) or
            ((data[offset + 3].toInt() and 0xFF) shl 24)
    }

    fun readLeShort(data: ByteArray, offset: Int): Int {
        return (data[offset].toInt() and 0xFF) or
            ((data[offset + 1].toInt() and 0xFF) shl 8)
    }

    fun readSyncsafeInt(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0x7F) shl 21) or
            ((data[offset + 1].toInt() and 0x7F) shl 14) or
            ((data[offset + 2].toInt() and 0x7F) shl 7) or
            (data[offset + 3].toInt() and 0x7F)
    }

    fun InputStream.readFully(buffer: ByteArray) {
        var readTotal = 0
        while (readTotal < buffer.size) {
            val count = this.read(buffer, readTotal, buffer.size - readTotal)
            if (count == -1) break
            readTotal += count
        }
    }

    fun InputStream.skipFully(bytesToSkip: Long) {
        var remaining = bytesToSkip
        while (remaining > 0) {
            val skipped = this.skip(remaining)
            if (skipped <= 0) {
                if (this.read() == -1) break
                remaining -= 1
            } else {
                remaining -= skipped
            }
        }
    }
}
