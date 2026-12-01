package com.yuka.musicplayer.metadata

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File

class AudioTagReaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun readTags_wavEmbeddedId3Chunk_skips10ByteHeaderAndParsesTags_bug6() {
        val wavFile = File(tempFolder.root, "fallback_name.wav")
        val frames = ByteArrayOutputStream().apply {
            write(id3v23TextFrame("TIT2", "Crystal Resonance"))
            write(id3v23TextFrame("TPE1", "Yuka Ensemble"))
            write(id3v23TextFrame("TALB", "Live Reference"))
            write(id3v23TextFrame("TRCK", "03/12"))
            write(id3v23TextFrame("TYER", "2025"))
        }.toByteArray()

        val id3Tag = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(Charsets.US_ASCII))
            write(0x03) // ID3v2.3
            write(0x00)
            write(0x00)
            write(encodeSyncsafeInt(frames.size))
            write(frames)
        }.toByteArray()

        val fmtChunk = ByteArray(16).apply {
            // PCM formatTag = 1, 2 ch, 48000 Hz, 192000 B/s, blockAlign 4, 16-bit
            this[0] = 1; this[1] = 0
            this[2] = 2; this[3] = 0
            putLeInt(this, 4, 48_000)
            putLeInt(this, 8, 192_000)
            this[12] = 4; this[13] = 0
            this[14] = 16; this[15] = 0
        }
        val dataChunk = ByteArray(19_200) // 100 ms

        val riffBody = ByteArrayOutputStream().apply {
            write("WAVE".toByteArray(Charsets.US_ASCII))
            writeRiffChunk("fmt ", fmtChunk)
            writeRiffChunk("data", dataChunk)
            writeRiffChunk("id3 ", id3Tag)
        }.toByteArray()

        val wavBytes = ByteArrayOutputStream().apply {
            write("RIFF".toByteArray(Charsets.US_ASCII))
            val len = ByteArray(4)
            putLeInt(len, 0, riffBody.size)
            write(len)
            write(riffBody)
        }.toByteArray()

        wavFile.writeBytes(wavBytes)

        val tags = AudioTagReader.readTags(wavFile)
        assertEquals("Crystal Resonance", tags.title)
        assertEquals("Yuka Ensemble", tags.artist)
        assertEquals("Live Reference", tags.album)
        assertEquals(3, tags.trackNumber)
        assertEquals(2025, tags.year)
        assertEquals(48_000, tags.sampleRate)
        assertEquals(16, tags.bitsPerSample)
        assertEquals(100L, tags.durationMs)
    }

    @Test
    fun parseId3Bytes_id3v24SyncsafeFrameSizes_parsedCorrectly() {
        // Build a TIT2 frame with length 130 (> 127 so normal 32-bit int vs syncsafe differ!)
        val longTitle = "A".repeat(129)
        val payload = byteArrayOf(3) + longTitle.toByteArray(Charsets.UTF_8) // 130 bytes
        val frame = ByteArrayOutputStream().apply {
            write("TIT2".toByteArray(Charsets.US_ASCII))
            write(encodeSyncsafeInt(payload.size)) // syncsafe: 0x00, 0x00, 0x01, 0x02
            write(0x00)
            write(0x00)
            write(payload)
        }.toByteArray()

        val tags = Id3v2TagParser.parseId3Bytes(frame, isId3v24 = true)
        assertEquals(longTitle, tags.title)
    }

    private fun id3v23TextFrame(id: String, text: String): ByteArray {
        val textBytes = text.toByteArray(Charsets.UTF_8)
        val payloadSize = 1 + textBytes.size
        return ByteArrayOutputStream().apply {
            write(id.toByteArray(Charsets.US_ASCII))
            write((payloadSize ushr 24) and 0xFF)
            write((payloadSize ushr 16) and 0xFF)
            write((payloadSize ushr 8) and 0xFF)
            write(payloadSize and 0xFF)
            write(0x00)
            write(0x00)
            write(3) // UTF-8
            write(textBytes)
        }.toByteArray()
    }

    private fun encodeSyncsafeInt(value: Int): ByteArray = byteArrayOf(
        ((value ushr 21) and 0x7F).toByte(),
        ((value ushr 14) and 0x7F).toByte(),
        ((value ushr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )

    private fun ByteArrayOutputStream.writeRiffChunk(id: String, data: ByteArray) {
        write(id.toByteArray(Charsets.US_ASCII))
        val len = ByteArray(4)
        putLeInt(len, 0, data.size)
        write(len)
        write(data)
        if (data.size % 2 != 0) write(0)
    }

    private fun putLeInt(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }
}
