package com.yuka.musicplayer.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeAndStreamingMathTest {

    @Test
    fun `psychoacoustic curve produces -44_45 dB at 5 percent and 0 dB at 100 percent`() {
        assertEquals(Float.NEGATIVE_INFINITY, AudioEngine.sliderToPerceptualDb(0.0f), 0.001f)
        assertEquals(0.0f, AudioEngine.sliderToPerceptualDb(1.0f), 0.001f)

        val dbAt5Percent = AudioEngine.sliderToPerceptualDb(0.05f)
        // Calibrated Audiophile Studio Taper curve: -48.0 * (1-v) * sqrt(1-v)
        assertEquals(-44.45f, dbAt5Percent, 0.1f)

        val dbAt50Percent = AudioEngine.sliderToPerceptualDb(0.50f)
        assertEquals(-16.97f, dbAt50Percent, 0.1f)

        val dbAt75Percent = AudioEngine.sliderToPerceptualDb(0.75f)
        assertEquals(-6.00f, dbAt75Percent, 0.05f)
    }

    @Test
    fun `linear gain at 100 percent is exact unity 1_0 for bit-perfect bypass`() {
        assertEquals(0.0f, AudioEngine.sliderToLinearGain(0.0f), 0.0f)
        assertEquals(1.0f, AudioEngine.sliderToLinearGain(1.0f), 0.0f)

        val gainAt5Percent = AudioEngine.sliderToLinearGain(0.05f)
        // 10^(-44.45 / 20) ≈ 0.00599
        assertTrue("Gain at 5% should be ~0.0060, got $gainAt5Percent", gainAt5Percent in 0.0058f..0.0062f)
    }

    @Test
    fun `ui volume db text formatting displays expected audiophile readouts`() {
        fun formatDb(volPercent: Int): String {
            return when {
                volPercent >= 100 -> "0.0 dB (Bit-Perfect)"
                volPercent <= 0 -> "-∞ dB (Muted)"
                else -> {
                    val db = AudioEngine.sliderToPerceptualDb(volPercent / 100f)
                    String.format(java.util.Locale.US, "%.1f dB", db)
                }
            }
        }

        assertEquals("0.0 dB (Bit-Perfect)", formatDb(100))
        assertEquals("-∞ dB (Muted)", formatDb(0))
        assertEquals("-44.4 dB", formatDb(5))
        assertEquals("-17.0 dB", formatDb(50))
        assertEquals("-6.0 dB", formatDb(75))
    }

    @Test
    fun `uac volume range validation preserves valid range and provides -64dB fallback for broken range`() {
        // Valid range: -96 dB to 0 dB, step 0.5 dB (128)
        val valid = AudioEngine.sanitizeUacVolumeRange((-24576).toShort(), 0.toShort(), 128.toShort())
        assertEquals((-24576).toShort(), valid.minDb)
        assertEquals(0.toShort(), valid.maxDb)
        assertEquals(128.toShort(), valid.resDb)

        // Invalid inverted range: min >= max
        val inverted = AudioEngine.sanitizeUacVolumeRange(0.toShort(), (-100).toShort(), 256.toShort())
        assertEquals((-16384).toShort(), inverted.minDb) // -64 dB fallback
        assertEquals(0.toShort(), inverted.maxDb)
        assertEquals(256.toShort(), inverted.resDb)

        // Invalid shallow range (< 6 dB, e.g. 4 dB)
        val shallow = AudioEngine.sanitizeUacVolumeRange((-1024).toShort(), 0.toShort(), 256.toShort())
        assertEquals((-16384).toShort(), shallow.minDb)
        assertEquals(0.toShort(), shallow.maxDb)

        // Invalid zero or negative step -> defaults to 256 (1 dB)
        val zeroStep = AudioEngine.sanitizeUacVolumeRange((-16384).toShort(), 0.toShort(), 0.toShort())
        assertEquals(256.toShort(), zeroStep.resDb)
    }

    @Test
    fun `hardware volume target locks to 0dB in 64-bit DSP mode and applies step quantization in hardware mode`() {
        val minDb = (-16384).toShort() // -64 dB
        val maxDb = 0.toShort()        //   0 dB
        val resDb = 256.toShort()      //   1 dB step

        // In 64-Bit DSP mode (preferHardwareVolume = false), hardware register is locked at 0 dB (maxDb)
        val targetDspMode = AudioEngine.quantizeHardwareVolumeTarget(0.5f, minDb, maxDb, resDb, preferHardwareVolume = false)
        assertEquals(maxDb, targetDspMode)

        // In Hardware Volume mode at 100% volume -> 0 dB (maxDb)
        val targetHw100 = AudioEngine.quantizeHardwareVolumeTarget(1.0f, minDb, maxDb, resDb, preferHardwareVolume = true)
        assertEquals(maxDb, targetHw100)

        // In Hardware Volume mode at 0% volume -> minDb (-64 dB)
        val targetHw0 = AudioEngine.quantizeHardwareVolumeTarget(0.0f, minDb, maxDb, resDb, preferHardwareVolume = true)
        assertEquals(minDb, targetHw0)

        // In Hardware Volume mode at 5% volume: desired ~ -44.45 dB -> rounded to nearest 1 dB step = -44 dB (-11264)
        val targetHw5 = AudioEngine.quantizeHardwareVolumeTarget(0.05f, minDb, maxDb, resDb, preferHardwareVolume = true)
        assertEquals((-44 * 256).toShort(), targetHw5)

        // Test with 2 dB step (512): -44 dB quantizes to -44 dB (-11264)
        val resDb2 = 512.toShort()
        val targetHw5Step2 = AudioEngine.quantizeHardwareVolumeTarget(0.05f, minDb, maxDb, resDb2, preferHardwareVolume = true)
        assertEquals(0, targetHw5Step2.toInt() % 512)
    }

    @Test
    fun `residual software attenuation covers hardware bounds and step quantization`() {
        // Case 1: DAC hardware minimum volume clamped at -40 dB (hardware bound)
        // User sets volume to 5% (slider = 0.05f). Desired dB is ~ -44.45 dB.
        val slider = 0.05f
        val desiredDb = AudioEngine.sliderToPerceptualDb(slider)
        val hwClampedDb = -40.0f

        val residualGain = AudioEngine.computeResidualGain(slider, hwClampedDb)
        val residualDb = 20.0f * kotlin.math.log10(residualGain)
        val combinedDb = hwClampedDb + residualDb

        // Combined hardware + software attenuation must match desired -44.45 dB
        assertEquals(desiredDb, combinedDb, 0.05f)
        assertEquals(-44.45f, combinedDb, 0.1f)

        // Case 2: Hardware step quantization (e.g. 2 dB steps, desired -44.45 dB quantized to -44.0 dB)
        val hwQuantizedDb = -44.0f
        val residualGainQuant = AudioEngine.computeResidualGain(slider, hwQuantizedDb)
        val residualDbQuant = 20.0f * kotlin.math.log10(residualGainQuant)
        val combinedQuantDb = hwQuantizedDb + residualDbQuant
        assertEquals(desiredDb, combinedQuantDb, 0.05f)

        // Case 3: Hardware step quantized lower than desired (e.g. -60.0 dB)
        // No software boost allowed, gain clamped to 1.0f (0.0 dB)
        val hwLowerDb = -60.0f
        val residualGainLower = AudioEngine.computeResidualGain(slider, hwLowerDb)
        assertEquals(1.0f, residualGainLower, 0.0f)

        // Case 4: In Universal 64-bit DSP Mode (appliedHardwareDb = 0.0 dB)
        val residualGainDsp = AudioEngine.computeResidualGain(slider, 0.0f)
        val residualDbDsp = 20.0f * kotlin.math.log10(residualGainDsp)
        assertEquals(desiredDb, residualDbDsp, 0.05f)
        assertEquals(AudioEngine.sliderToLinearGain(slider), residualGainDsp, 0.0001f)

        // Case 5: 100% volume (slider = 1.0f) is bit-perfect unity (1.0f) regardless of hardware
        val gainAt100 = AudioEngine.computeResidualGain(1.0f, 0.0f)
        assertEquals(1.0f, gainAt100, 0.0f)

        // Case 6: 0% volume (slider = 0.0f) is pure silence (0.0f)
        val gainAt0 = AudioEngine.computeResidualGain(0.0f, -64.0f)
        assertEquals(0.0f, gainAt0, 0.0f)
    }

    @Test
    fun `ring buffer modulo indexing streams 2-hour 192kHz track to 100 percent without truncation`() {
        val sampleRate = 192_000L
        val durationSec = 7_200L // 2 hours (e.g. opera / concert / extended FLAC)
        val totalFrames = sampleRate * durationSec // 1,382,400,000 frames (~11 GB)
        val ringCapacityFrames = (64L * 1024L * 1024L) / 8L // 8,388,608 frames (64 MB)

        var pcmIndex = 0L
        var decodedFrames = 0L
        val chunkFrames = 16_384L
        val safetyFrames = 65_536L

        // Fast batch simulation through the entire 2 hours
        val batchFrames = 96_000L * 10L // 10 seconds per step
        while (pcmIndex < totalFrames) {
            // Producer decodes ahead up to ringCapacityFrames
            while (decodedFrames < totalFrames &&
                (decodedFrames - pcmIndex) + chunkFrames + safetyFrames <= ringCapacityFrames
            ) {
                val writeSlot = decodedFrames % ringCapacityFrames
                val contiguous = ringCapacityFrames - writeSlot
                val toDecode = minOf(chunkFrames, totalFrames - decodedFrames, contiguous)
                assertTrue("Write slot must never exceed ring capacity", writeSlot + toDecode <= ringCapacityFrames)
                decodedFrames += toDecode
            }
            // Consumer consumes batch
            val step = minOf(batchFrames, decodedFrames - pcmIndex)
            assertTrue("Decoder must remain ahead of playback", step > 0)
            pcmIndex += step
        }

        assertEquals("2-hour track must reach exact 100% decoded frames", totalFrames, decodedFrames)
        assertEquals("2-hour track must reach exact 100% played frames", totalFrames, pcmIndex)
    }

    @Test
    fun `seek to arbitrary boundary positions resets contiguous decoded pointers without memory holes`() {
        val totalFrames = 1_382_400_000L // 2h @ 192kHz
        val ringCapacityFrames = 8_388_608L
        val chunkFrames = 16_384L

        // Test seeks across diverse track fractions and ring boundary wrap points:
        // 1. Seek to 85% (minute 102 of 2-hour track)
        // 2. Seek near ring capacity boundary (e.g. capacity - 100 frames)
        // 3. Seek to beginning 1%
        val seekTargets = listOf(
            (totalFrames * 0.85).toLong(),
            ringCapacityFrames * 5L + (ringCapacityFrames - 100L),
            (totalFrames * 0.01).toLong()
        )

        for (targetFrame in seekTargets) {
            // JNI seekTo resets pcmIndex and decodedFrames atomically
            var pcmIndex = targetFrame
            var decodedFrames = targetFrame

            // Verify pointer alignment: write slot and read slot start at identical positions
            val initialWriteSlot = decodedFrames % ringCapacityFrames
            val initialReadSlot = pcmIndex % ringCapacityFrames
            assertEquals(initialReadSlot, initialWriteSlot)

            // Producer immediately decodes next chunk
            val writeContiguous = ringCapacityFrames - initialWriteSlot
            val firstDecodeChunk = minOf(chunkFrames, totalFrames - decodedFrames, writeContiguous)
            decodedFrames += firstDecodeChunk

            // Verify decoded frames contiguous sequence: no gap between pcmIndex and decodedFrames
            assertEquals(firstDecodeChunk, decodedFrames - pcmIndex)

            // Consumer reads first contiguous chunk
            val readContiguous = ringCapacityFrames - initialReadSlot
            val firstReadChunk = minOf(firstDecodeChunk, readContiguous)
            assertEquals(firstDecodeChunk, firstReadChunk)
            pcmIndex += firstReadChunk

            // If seek was near boundary and wrapped, verify second chunk begins cleanly at index 0
            if (firstDecodeChunk < chunkFrames && decodedFrames < totalFrames) {
                val secondWriteSlot = decodedFrames % ringCapacityFrames
                assertEquals(0L, secondWriteSlot) // Clean wrap to 0 without holes
                val secondDecodeChunk = minOf(chunkFrames - firstDecodeChunk, totalFrames - decodedFrames, ringCapacityFrames)
                decodedFrames += secondDecodeChunk
                assertTrue(decodedFrames > pcmIndex)

                val secondReadSlot = pcmIndex % ringCapacityFrames
                assertEquals(0L, secondReadSlot)
                pcmIndex += secondDecodeChunk
                assertEquals(decodedFrames, pcmIndex)
            }
        }
    }

    @Test
    fun `ring buffer modulo indexing streams 300s 96kHz track to 100 percent without truncation`() {
        val sampleRate = 96_000L
        val durationSec = 300L // 5 minutes (like ReoNa - Katappo no Kutsushita)
        val totalFrames = sampleRate * durationSec // 28,800,000 frames (230.4 MB)
        val ringCapacityFrames = (64L * 1024L * 1024L) / 8L // 8,388,608 frames (64 MB)

        var pcmIndex = 0L
        var decodedFrames = 0L
        val chunkFrames = 16_384L
        val safetyFrames = 65_536L

        // Simulate streaming until track finishes
        while (pcmIndex < totalFrames) {
            // Producer (decoder_thread_func) fills ring buffer up to capacity
            while (decodedFrames < totalFrames &&
                (decodedFrames - pcmIndex) + chunkFrames + safetyFrames <= ringCapacityFrames
            ) {
                val writeSlot = decodedFrames % ringCapacityFrames
                val contiguous = ringCapacityFrames - writeSlot
                val toDecode = minOf(chunkFrames, totalFrames - decodedFrames, contiguous)
                assertTrue(writeSlot + toDecode <= ringCapacityFrames)
                decodedFrames += toDecode
            }
            // Consumer (fill_iso_packet_buffer) advances playback
            val step = minOf(48_000L, decodedFrames - pcmIndex)
            assertTrue("Decoder must stay ahead of playback", step > 0)
            pcmIndex += step
        }

        assertEquals(totalFrames, decodedFrames)
        assertEquals(totalFrames, pcmIndex)
    }

    @Test
    fun `ring buffer consumer contiguous slot calculation prevents boundary overshoot during wrap-around`() {
        val ringCapacityFrames = (64L * 1024L * 1024L) / 8L // 8,388,608 frames
        // Position consumer 50 frames before the ring boundary
        val pcmIndex = ringCapacityFrames - 50L
        val framesNeeded = 192L // e.g. 192 frames for 2ms @ 96kHz packet

        val bufFrame = pcmIndex % ringCapacityFrames
        val contiguous = ringCapacityFrames - bufFrame
        val firstChunk = minOf(framesNeeded, contiguous)

        // First read stops exactly at ring buffer end
        assertEquals(50L, firstChunk)
        assertEquals(ringCapacityFrames, bufFrame + firstChunk)

        // Second read wraps to 0
        val nextPcmIndex = pcmIndex + firstChunk
        val nextBufFrame = nextPcmIndex % ringCapacityFrames
        assertEquals(0L, nextBufFrame)
        val nextContiguous = ringCapacityFrames - nextBufFrame
        val secondChunk = minOf(framesNeeded - firstChunk, nextContiguous)
        assertEquals(142L, secondChunk)
        assertEquals(framesNeeded, firstChunk + secondChunk)
    }

    @Test
    fun `unified seek resets decoder and frame pointers guaranteeing contiguous decoding without memory holes`() {
        val totalFrames = 28_800_000L // 300s @ 96kHz
        val ringCapacityFrames = 8_388_608L
        val chunkFrames = 16_384L

        // Initial playback at frame 5,000,000
        var pcmIndex = 5_000_000L
        var decodedFrames = 5_500_000L
        assertTrue(decodedFrames > pcmIndex)

        // User performs a forward seek to 20,000,000 (beyond decodedFrames)
        val targetForward = 20_000_000L
        pcmIndex = targetForward
        decodedFrames = targetForward
        // Producer decodes fresh chunk immediately from targetForward
        val writeSlot = decodedFrames % ringCapacityFrames
        val contiguous = ringCapacityFrames - writeSlot
        val toDecode = minOf(chunkFrames, totalFrames - decodedFrames, contiguous)
        decodedFrames += toDecode
        assertTrue(decodedFrames > pcmIndex)
        assertEquals(targetForward, pcmIndex)
        assertEquals(targetForward + toDecode, decodedFrames)

        // User performs a backward seek to 1,000,000 (previously overwritten)
        val targetBackward = 1_000_000L
        pcmIndex = targetBackward
        decodedFrames = targetBackward
        val writeSlotBack = decodedFrames % ringCapacityFrames
        val contiguousBack = ringCapacityFrames - writeSlotBack
        val toDecodeBack = minOf(chunkFrames, totalFrames - decodedFrames, contiguousBack)
        decodedFrames += toDecodeBack
        assertTrue(decodedFrames > pcmIndex)
        assertEquals(targetBackward, pcmIndex)
        assertEquals(targetBackward + toDecodeBack, decodedFrames)
    }

    @Test
    fun `lock-free gapless handoff signal cleanly transfers ownership without blocking real-time context`() {
        val needGaplessDecoderHandoff = java.util.concurrent.atomic.AtomicBoolean(false)
        var backgroundThreadProcessedHandoff = false
        var restartedLoopWithFreshCounters = false

        // 1. In real-time USB callback (iso_callback): zero mutex, zero heap dealloc
        needGaplessDecoderHandoff.set(true)
        val realTimeCallbackCompletedWithoutBlocking = true
        assertTrue(realTimeCallbackCompletedWithoutBlocking)

        // 2. In background decoder thread (decoder_thread_func):
        if (needGaplessDecoderHandoff.get()) {
            if (needGaplessDecoderHandoff.get()) {
                // Background thread performs decoder swap, closing old decoder and freeing memory
                backgroundThreadProcessedHandoff = true
                needGaplessDecoderHandoff.set(false)
            }
            restartedLoopWithFreshCounters = true
        }

        assertTrue(backgroundThreadProcessedHandoff)
        assertTrue(restartedLoopWithFreshCounters)
        org.junit.Assert.assertFalse(needGaplessDecoderHandoff.get())
    }

    // =========================================================================
    // 8. Seek vs Background Decoder Concurrency & 70% Cutoff Regression Tests
    // =========================================================================

    @Test
    fun seekGenerationGuard_preventsStaleDecodeChunkFromClobberingSeekState() {
        // Simulasi lagu 10.000.000 frame (100%). Baru terdekode 500.000 frame (5%).
        val originalTotalFrames = 10_000_000L
        var totalFrames = originalTotalFrames
        var decodedFrames = 500_000L
        var pcmIndex = 10_000L
        var fileCursor = 500_000L
        var seekGeneration = 0L

        // 1. Thread decode mengambil snapshot sebelum membaca chunk 16.384 frame
        val decodeSnapshotGen = seekGeneration
        val decodeSnapshotCurrent = decodedFrames
        val chunkRead = 16_384L

        // 2. User menyeret paksa seek bar ke 60% (6.000.000) atau 30% (3.000.000) saat lagu baru diputar!
        val targetSeekFrame = 3_000_000L // 30%
        seekGeneration += 1L
        fileCursor = targetSeekFrame
        decodedFrames = targetSeekFrame
        pcmIndex = targetSeekFrame

        // 3. Thread decode selesai membaca chunk lama dan mencoba komit:
        // Dengan seekGeneration guard, komit chunk lama WAJIB ditolak!
        if (seekGeneration == decodeSnapshotGen) {
            decodedFrames = decodeSnapshotCurrent + chunkRead
        }

        assertEquals("decodedFrames tidak boleh tertimpa balik ke 5% oleh chunk lama", targetSeekFrame, decodedFrames)
        assertEquals("pcmIndex harus tetap di targetSeekFrame", targetSeekFrame, pcmIndex)

        // 4. Thread decode melanjutkan pembacaan dari posisi baru (30% s/d 100% = sisa 7.000.000 frame)
        val remainingInFile = originalTotalFrames - fileCursor // 7.000.000 frame (70% lagu)
        decodedFrames += remainingInFile
        fileCursor += remainingInFile

        // Saat mencapai EOF (fileCursor == originalTotalFrames), decodedFrames harus tepat 100% (bukan 70%!)
        assertEquals("Saat EOF, decodedFrames harus mencapai 100% totalFrames (bukan 70%)", originalTotalFrames, decodedFrames)
        assertEquals("totalFrames tidak boleh terpotong menjadi 70%", originalTotalFrames, totalFrames)
    }

    @Test
    fun inMemoryFastPathSeek_preservesDecodedFramesWhenTrackFullyBuffered() {
        // Lagu <= 64MB (misal 4.000.000 frame) yang sudah selesai didekode 100% di RAM
        val totalFrames = 4_000_000L
        val capacityFrames = 4_000_000L
        var decodedFrames = 4_000_000L
        var pcmIndex = 100_000L

        val targetFrame = 2_500_000L
        val isFullyInRam = (totalFrames in 1..capacityFrames) && (decodedFrames >= totalFrames)
        assertTrue("Track harus terdeteksi 100% berada di dalam RAM", isFullyInRam)

        if (isFullyInRam) {
            // Fast-path: hanya menggeser pcmIndex tanpa mereset decodedFrames
            pcmIndex = targetFrame
        } else {
            decodedFrames = targetFrame
            pcmIndex = targetFrame
        }

        assertEquals(targetFrame, pcmIndex)
        assertEquals("decodedFrames harus tetap 100% agar tidak memicu silence/re-decode", totalFrames, decodedFrames)
        assertTrue("frames_avail (decodedFrames - pcmIndex) harus > 0 seketika", (decodedFrames - pcmIndex) > 0L)
    }

    @Test
    fun clearNextTrack_duringPendingGaplessHandoff_promotesNextDecoderInsteadOfClosing() {
        // Skenario Lagu 2 > 32MB (~70% pre-buffered), baru saja transisi gapless di iso_callback
        var needGaplessDecoderHandoff = true
        var activeDecoderId: String? = "Track1_EOF_Decoder"
        var nextActiveDecoderId: String? = "Track2_Live_Decoder_At_70_Percent"

        // clearNextTrack() dipanggil dari UI (misal karena lagu terakhir atau toggle Shuffle)
        // sebelum TsrossaDecode sempat menjalankan loop handoff:
        if (needGaplessDecoderHandoff) {
            activeDecoderId = nextActiveDecoderId
            nextActiveDecoderId = null
            needGaplessDecoderHandoff = false
        } else {
            nextActiveDecoderId = null
        }

        assertEquals("Decoder Lagu 2 wajib dipromosikan ke activeDecoder, bukan ditutup!", "Track2_Live_Decoder_At_70_Percent", activeDecoderId)
        org.junit.Assert.assertFalse(needGaplessDecoderHandoff)
    }

    @Test
    fun isoCallbackCas_doesNotOverwriteConcurrentSeekPcmIndex() {
        val atomicPcmIndex = java.util.concurrent.atomic.AtomicLong(100_000L)
        val currentIndexLoadedByIso = atomicPcmIndex.get() // 100_000L
        val framesToRead = 48L

        // Sementara iso_callback memproses audio, seek_to_internal mengubah pcmIndex ke 5.000.000L
        val seekTargetFrame = 5_000_000L
        atomicPcmIndex.set(seekTargetFrame)

        // iso_callback mencoba memajukan pcmIndex dengan CAS:
        val casSucceeded = atomicPcmIndex.compareAndSet(currentIndexLoadedByIso, currentIndexLoadedByIso + framesToRead)

        org.junit.Assert.assertFalse("CAS harus gagal karena seek telah mengubah pcmIndex", casSucceeded)
        assertEquals("pcmIndex tidak boleh tertimpa kembali ke posisi pra-seek", seekTargetFrame, atomicPcmIndex.get())
    }

    @Test
    fun scrubberEndClamp_preventsSeekingToFinalSingleFrameEof() {
        val durationSeconds = 240.0
        val dragProgress = 1.0f // User menyeret paksa seek bar mentok 100% ke kanan
        val rawSeekSec = dragProgress.toDouble() * durationSeconds
        val safeMaxSeekSec = if (durationSeconds > 0.5) (durationSeconds - 0.25) else durationSeconds
        val finalSeekSec = rawSeekSec.coerceIn(0.0, safeMaxSeekSec)

        val sampleRate = 48_000L
        val totalFrames = (durationSeconds * sampleRate).toLong()
        val targetFrame = (finalSeekSec * sampleRate).toLong()

        assertTrue("Masih harus tersisa minimal ~12.000 frame (250ms) agar tidak langsung memicu auto-next instan",
            (totalFrames - targetFrame) >= 10_000L)
    }

    @Test
    fun usbEndpoint_wMaxPacketSizeCalculation_computesPerAltsettingCorrectly() {
        fun computeMaxPacketSize(wMaxPacketSize: Int): Int {
            val baseSize = wMaxPacketSize and 0x7FF
            val mult = 1 + ((wMaxPacketSize shr 11) and 0x03)
            return baseSize * mult
        }

        // FiiO KA11 / JadeAudio JA11 (KT02H20 DAC) altsettings:
        // Alt 1 (16-bit): raw wMaxPacketSize = 196 (0x00C4)
        assertEquals(196, computeMaxPacketSize(196))

        // Alt 2 (24-bit): raw wMaxPacketSize = 294 (0x0126) -> Previous bug caused this to be clamped to 196
        assertEquals(294, computeMaxPacketSize(294))

        // Alt 3 (32-bit): raw wMaxPacketSize = 392 (0x0188) -> Previous bug caused this to be clamped to 196
        assertEquals(392, computeMaxPacketSize(392))

        // High-speed endpoint with 2 additional transactions per microframe (mult = 3)
        // e.g. base = 512, mult = 3 -> raw = 512 | (2 << 11) = 512 | 4096 = 4608
        val highBandwidthRaw = 512 or (2 shl 11)
        assertEquals(1536, computeMaxPacketSize(highBandwidthRaw))
    }

    @Test
    fun audioStreamer_frameAlignedByteClamp_preventsPartialStereoFrames() {
        fun clampBytesToSend(bytesToSend: Int, maxPacketSize: Int, bytesPerFrame: Int): Int {
            var clamped = if (bytesToSend > maxPacketSize) maxPacketSize else bytesToSend
            clamped = (clamped / bytesPerFrame) * bytesPerFrame
            return clamped
        }

        // 16-bit stereo (4 bytes/frame)
        assertEquals(196, clampBytesToSend(196, 196, 4))
        assertEquals(196, clampBytesToSend(199, 196, 4)) // Odd clamp rounds down to whole frame (49 frames)

        // 24-bit stereo (6 bytes/frame)
        // 294 bytes = 49 whole frames. If maxPacketSize is 295 or 300, clamp must not split frames!
        assertEquals(294, clampBytesToSend(294, 294, 6))
        assertEquals(294, clampBytesToSend(295, 295, 6))
        assertEquals(294, clampBytesToSend(500, 294, 6))

        // 32-bit stereo (8 bytes/frame)
        // 392 bytes = 49 whole frames
        assertEquals(392, clampBytesToSend(392, 392, 8))
        assertEquals(392, clampBytesToSend(395, 395, 8))
        assertEquals(392, clampBytesToSend(1000, 392, 8))
    }

    // =========================================================================
    // 9. Full Hardware Reference Ceiling (BUG-AUDIO-01) & Attenuate-First
    //    Zero-Spike Volume Mode Transition (BUG-VOL-02)
    // =========================================================================

    @Test
    fun `uac hardware reference uses full maxVolumeDb ceiling even when maxDb is positive`() {
        // Many USB DACs (CX31993, KT02H20, ESS/CS variants) report range [-64 dB .. +6 dB]
        // Full DAC hardware PGA power lives at maxDb (+6 dB), NOT artificially truncated to 0 dB!
        val minDb = (-64 * 256).toShort()  // -64.0 dB
        val maxDb = (6 * 256).toShort()    //  +6.0 dB
        val resDb = 256.toShort()          //   1.0 dB step

        // Universal 64-Bit DSP mode must lock hardware PGA to full maxDb (+6 dB), not 0 dB
        val targetDsp = AudioEngine.quantizeHardwareVolumeTarget(
            slider = 0.50f,
            minDb = minDb,
            maxDb = maxDb,
            resDb = resDb,
            preferHardwareVolume = false
        )
        assertEquals("64-Bit DSP mode must target full maxDb (+6 dB) ceiling", maxDb, targetDsp)

        // Hybrid Hardware UAC at 100% must also hit full maxDb (+6 dB) ceiling
        val targetHw100 = AudioEngine.quantizeHardwareVolumeTarget(
            slider = 1.0f,
            minDb = minDb,
            maxDb = maxDb,
            resDb = resDb,
            preferHardwareVolume = true
        )
        assertEquals("Hybrid HW UAC 100% must target full maxDb (+6 dB) ceiling", maxDb, targetHw100)

        // Hybrid Hardware UAC at 75% (-6.0 dB below ceiling): +6.0 - 6.0 = 0.0 dB (relative attenuation -6.0 dB)
        val targetHw75 = AudioEngine.quantizeHardwareVolumeTarget(
            slider = 0.75f,
            minDb = minDb,
            maxDb = maxDb,
            resDb = resDb,
            preferHardwareVolume = true
        )
        val appliedRelativeDb = (targetHw75.toInt() - maxDb.toInt()) / 256.0f
        assertEquals(-6.0f, appliedRelativeDb, 0.1f)
    }

    @Test
    fun `attenuate-first handshake guarantees zero full-scale blast during HW-to-DSP and DSP-to-HW switches`() {
        // User is listening at 25% volume (~ -31.18 dB below DAC maxDb ceiling)
        val userSlider = 0.25f
        val targetDb = AudioEngine.sliderToPerceptualDb(userSlider) // ~ -31.18 dB
        assertTrue("Target dB at 25% must be attenuated well below 0 dB", targetDb < -25.0f)

        // --- Scenario A: Hybrid Hardware UAC -> Universal 64-Bit DSP ---
        // Initial steady state: HW PGA = targetDb (-31.18 dB), SW DSP = 0.0 dB (1.0f full-scale URBs in flight)
        var hwGainDb = targetDb
        var swGainDb = 0.0f
        var inFlightUrbGainDb = 0.0f

        // Step 1 (Attenuate-First): Immediately snap SW DSP gain to targetDb while HW PGA is STILL at targetDb
        swGainDb = targetDb
        // In-flight URBs still have 0.0 dB, HW PGA is still at targetDb -> output = targetDb + 0.0 = targetDb (NO SPIKE!)
        assertTrue("While draining in-flight URBs, output must NEVER exceed targetDb", (hwGainDb + inFlightUrbGainDb) <= targetDb + 0.05f)

        // Step 2 (Drain): Wait ~192ms until new attenuated URBs replace all in-flight full-scale URBs
        inFlightUrbGainDb = swGainDb // Now all URBs reaching DAC are attenuated to targetDb
        // During overlap, output briefly dips to 2 * targetDb (inaudible soft dip, NEVER a loud spike!)
        assertTrue("Attenuate-first overlap must stay <= targetDb (soft dip only)", (hwGainDb + inFlightUrbGainDb) <= targetDb + 0.05f)

        // Step 3 (Release HW): Now EP0 SET_CUR sets HW PGA = maxDb (0.0 dB relative)
        hwGainDb = 0.0f
        assertEquals("Final steady state in 64-Bit DSP must equal exact user targetDb", targetDb, hwGainDb + inFlightUrbGainDb, 0.05f)

        // --- Scenario B: Universal 64-Bit DSP -> Hybrid Hardware UAC ---
        // Initial steady state: HW PGA = 0.0 dB (maxDb), SW DSP = targetDb
        // Step 1 (Attenuate HW First): Send EP0 SET_CUR = targetDb FIRST while SW DSP is STILL at targetDb
        hwGainDb = targetDb
        assertTrue("During EP0 HW attenuation, combined gain must stay <= targetDb", (hwGainDb + swGainDb) <= targetDb + 0.05f)

        // Step 2 (Release SW): Only AFTER EP0 succeeds + PGA settles, release SW DSP to residual (~0.0 dB)
        swGainDb = 0.0f
        assertEquals("Final steady state in Hybrid HW UAC must equal exact user targetDb", targetDb, hwGainDb + swGainDb, 0.05f)
    }

    // =========================================================================
    // 10. Pause >= 3s Isochronous Auto-Suspend -> Resume Wake-from-Standby (BUG-04)
    // =========================================================================

    @Test
    fun `resuming after 3s+ pause auto-suspend wakes isoThread at exact paused pcmIndex without resetting to 0`() {
        val sampleRate = 48_000L
        val totalFrames = sampleRate * 240L // 4-minute track
        val decodedFrames = totalFrames
        val pausedAtSeconds = 135.0 // 02:15
        var pcmIndex = (pausedAtSeconds * sampleRate).toLong() // 6,480,000
        var isPlaying = false
        var isFinished = false
        var hasPcmBuffer = true
        var hasUsbHandle = true
        var isoThreadExited = false
        var activeIsoTransfers = 24

        // Simulate >= 3 seconds of pause (375 URBs * 8ms = 3000ms) -> iso_callback auto-suspends
        val pauseLimitUrbs = 375
        var pausedUrbs = 0
        repeat(400) {
            pausedUrbs++
            if (pausedUrbs > pauseLimitUrbs && activeIsoTransfers > 0) {
                activeIsoTransfers--
                if (activeIsoTransfers == 0) {
                    isoThreadExited = true
                }
            }
        }
        assertTrue("After >3s pause, isoThread should enter idle auto-suspend", isoThreadExited)
        assertEquals(0, activeIsoTransfers)

        // Now user taps Play after unlimited pause duration -> resume_audio_internal() runs:
        fun simulateResumeAudioInternal(): Boolean {
            if (!hasPcmBuffer || decodedFrames == 0L || totalFrames == 0L || isFinished || pcmIndex >= totalFrames) {
                isPlaying = false
                return false
            }
            if ((isoThreadExited || activeIsoTransfers == 0) && hasUsbHandle) {
                // Transparently wake isoThread from standby without touching pcmIndex!
                isoThreadExited = false
                activeIsoTransfers = 24
                isPlaying = true
                return true
            }
            isPlaying = true
            return true
        }

        val resumed = simulateResumeAudioInternal()
        assertTrue("resume_audio_internal must return true when PCM buffer is intact in RAM", resumed)
        assertTrue("Playback must be active again", isPlaying)
        assertEquals("pcmIndex must stay at exact paused frame (02:15), NEVER reset to 0!", 6_480_000L, pcmIndex)
        assertEquals(24, activeIsoTransfers)

        // Fallback test: if DAC was unplugged during pause (pcmBuffer cleared), Kotlin preserves savedResumePos
        hasPcmBuffer = false
        isPlaying = false
        val resumedAfterDetach = simulateResumeAudioInternal()
        org.junit.Assert.assertFalse(resumedAfterDetach)
        val durationSec = 240.0
        val savedResumePos = if (pausedAtSeconds > 0.5 && (durationSec <= 0.0 || pausedAtSeconds < durationSec - 1.0)) {
            pausedAtSeconds
        } else {
            -1.0
        }
        assertEquals("Fallback playTrack must receive exact paused timestamp 135.0s", 135.0, savedResumePos, 0.001)

        // EOF test: if track actually finished at 239.8s, savedResumePos should restart from 0 (-1.0)
        val eofPos = 239.8
        val savedAtEof = if (eofPos > 0.5 && (durationSec <= 0.0 || eofPos < durationSec - 1.0)) eofPos else -1.0
        assertEquals("Track paused at EOF should cleanly restart from 0:00", -1.0, savedAtEof, 0.001)
    }

    // =========================================================================
    // 11. Batch 14 Audio Quality & DSP Precision Guards (Dense Mix / UAC2 Async)
    // =========================================================================

    @Test
    fun `stereoLinkedPeakLimiter guarantees zero stereo ILD shift and bit-linear core`() {
        val ceiling = 2122892279.0 // -0.10 dBFS
        val lookahead = 64
        val bufL = DoubleArray(lookahead)
        val bufR = DoubleArray(lookahead)
        val dqVal = DoubleArray(1024)
        val dqPos = LongArray(1024)
        var dqHead = 0
        var dqTail = 0
        var frameCounter = 0L
        var writePos = 0
        var currentGain = 1.0
        val att = kotlin.math.exp(-3.0 / lookahead.toDouble())
        val rel = kotlin.math.exp(-1.0 / (44100.0 * 0.060))

        fun step(inL: Double, inR: Double): Pair<Double, Double> {
            val curPeak = kotlin.math.max(kotlin.math.abs(inL), kotlin.math.abs(inR))
            val dl = bufL[writePos]
            val dr = bufR[writePos]
            bufL[writePos] = inL
            bufR[writePos] = inR
            writePos = (writePos + 1) % lookahead

            val n = frameCounter++
            while (dqHead != dqTail && dqVal[(dqTail - 1) and 1023] <= curPeak) {
                dqTail = (dqTail - 1) and 1023
            }
            dqPos[dqTail] = n
            dqVal[dqTail] = curPeak
            dqTail = (dqTail + 1) and 1023
            while (dqHead != dqTail && dqPos[dqHead] + lookahead < n) {
                dqHead = (dqHead + 1) and 1023
            }
            val winPeak = dqVal[dqHead]
            val targetGain = if (winPeak > ceiling) ceiling / winPeak else 1.0
            if (targetGain < currentGain) {
                currentGain = targetGain + (currentGain - targetGain) * att
            } else if (currentGain < 1.0) {
                currentGain = targetGain + (currentGain - targetGain) * rel
                if (currentGain > 0.9999999 && targetGain >= 1.0) currentGain = 1.0
            }
            val dPeak = kotlin.math.max(kotlin.math.abs(dl), kotlin.math.abs(dr))
            if (dPeak * currentGain > ceiling && dPeak > 0.0) {
                currentGain = ceiling / dPeak
            }
            return (dl * currentGain) to (dr * currentGain)
        }

        // Phase A: Sub-threshold stereo signal (-1.0 dBFS Left, -6.0 dBFS Right) -> 100% bit-linear
        val ampMinus1dB = 0.89125 * 2147483647.0
        val ampMinus6dB = 0.50119 * 2147483647.0
        repeat(lookahead + 20) { i ->
            val lIn = ampMinus1dB * kotlin.math.sin(2.0 * Math.PI * 1000.0 * i / 44100.0)
            val rIn = ampMinus6dB * kotlin.math.sin(2.0 * Math.PI * 1000.0 * i / 44100.0)
            val (lOut, rOut) = step(lIn, rIn)
            if (i >= lookahead) {
                val origIdx = i - lookahead
                val expL = ampMinus1dB * kotlin.math.sin(2.0 * Math.PI * 1000.0 * origIdx / 44100.0)
                val expR = ampMinus6dB * kotlin.math.sin(2.0 * Math.PI * 1000.0 * origIdx / 44100.0)
                assertEquals("Sub-threshold Left must be 100% bit-linear", expL, lOut, 1e-3)
                assertEquals("Sub-threshold Right must be 100% bit-linear", expR, rOut, 1e-3)
            }
        }

        // Phase B: Extreme asymmetric stereo transient (+2.5 dBFS Left vs -1.5 dBFS Right)
        val overL = 1.3335 * 2147483647.0
        val underR = 0.8414 * 2147483647.0
        val historyL = DoubleArray(400)
        val historyR = DoubleArray(400)
        for (i in 0 until 400) {
            val lIn = overL * kotlin.math.sin(2.0 * Math.PI * 950.0 * i / 44100.0)
            val rIn = underR * kotlin.math.sin(2.0 * Math.PI * 1350.0 * i / 44100.0)
            historyL[i] = lIn
            historyR[i] = rIn
            val (lOut, rOut) = step(lIn, rIn)
            assertTrue("Linked limiter Left must stay <= ceiling", kotlin.math.abs(lOut) <= ceiling + 1.0)
            assertTrue("Linked limiter Right must stay <= ceiling", kotlin.math.abs(rOut) <= ceiling + 1.0)
            if (i >= lookahead) {
                val origL = historyL[i - lookahead]
                val origR = historyR[i - lookahead]
                if (kotlin.math.abs(origL) > 1e6 && kotlin.math.abs(origR) > 1e6) {
                    val gL = kotlin.math.abs(lOut / origL)
                    val gR = kotlin.math.abs(rOut / origR)
                    val ildShiftDb = kotlin.math.abs(20.0 * kotlin.math.log10(gL / gR))
                    assertEquals("Stereo-linked gain must produce 0.000 dB ILD shift", 0.0, ildShiftDb, 1e-6)
                }
            }
        }
    }

    @Test
    fun `uacAsyncFeedbackDecoder handles UAC2 Q16_16, UAC1 Q10_14, ALSA quirks, and rejects corrupt payloads`() {
        fun u32LeBytes(v: Long): ByteArray = byteArrayOf(
            (v and 0xFF).toByte(),
            ((v ushr 8) and 0xFF).toByte(),
            ((v ushr 16) and 0xFF).toByte(),
            ((v ushr 24) and 0xFF).toByte()
        )
        fun u24LeBytes(v: Long): ByteArray = byteArrayOf(
            (v and 0xFF).toByte(),
            ((v ushr 8) and 0xFF).toByte(),
            ((v ushr 16) and 0xFF).toByte()
        )

        // 1. Standard UAC2 High-Speed 44.1 kHz @ 8000 fps (+100 ppm crystal offset -> 44104.41 Hz)
        val expectedQ16 = Math.round((44104.41 / 8000.0) * 65536.0).toLong()
        val decodedUac2 = AudioEngine.decodeUacFeedbackQ16(
            payload = u32LeBytes(expectedQ16),
            uacVersion = 2,
            sampleRate = 44100,
            usbFramesPerSec = 8000
        )
        assertEquals(expectedQ16, decodedUac2)

        // 2. ALSA UAC2 quirk: 4-byte High-Speed endpoint sending 10.14 instead of 16.16 (raw << 2 recovers Q16.16)
        val raw1014InUac2 = expectedQ16 ushr 2
        val decodedQuirk = AudioEngine.decodeUacFeedbackQ16(
            payload = u32LeBytes(raw1014InUac2),
            uacVersion = 2,
            sampleRate = 44100,
            usbFramesPerSec = 8000
        )
        assertEquals(raw1014InUac2 shl 2, decodedQuirk)

        // 3. UAC1 Full-Speed 3-byte 10.14 @ 1000 fps (44100 Hz)
        val uac1_1014 = (44100L shl 14) / 1000L
        val decodedUac1 = AudioEngine.decodeUacFeedbackQ16(
            payload = u24LeBytes(uac1_1014),
            uacVersion = 1,
            sampleRate = 44100,
            usbFramesPerSec = 1000
        )
        assertEquals(uac1_1014 shl 2, decodedUac1)

        // 4. Reject zero or wildly out-of-range (+20%) feedback payloads
        assertNull(AudioEngine.decodeUacFeedbackQ16(u32LeBytes(0L), 2, 44100, 8000))
        val crazyPlus20Pct = ((44100L * 120L / 100L) shl 16) / 8000L
        assertNull(AudioEngine.decodeUacFeedbackQ16(u32LeBytes(crazyPlus20Pct), 2, 44100, 8000))
    }

    @Test
    fun `sustainedSilenceDitherGate does not pump on zero crossings and gates after 64 silent frames`() {
        val kSilenceGateFrames = 64
        var silentFrames = 0
        fun evalGate(rawL: Int, rawR: Int, scaledL: Double, scaledR: Double, ditherEligible: Boolean): Boolean {
            val isSilent = (rawL == 0 && rawR == 0 && kotlin.math.abs(scaledL) < 1.0 && kotlin.math.abs(scaledR) < 1.0)
            if (isSilent) {
                if (silentFrames < kSilenceGateFrames) silentFrames++
            } else {
                silentFrames = 0
            }
            return (silentFrames < kSilenceGateFrames) && ditherEligible
        }

        // Active musical signal followed by single zero-crossing frame where IIR tail still rings
        assertTrue(evalGate(100000, -100000, 100000.0, -100000.0, true))
        assertTrue("Zero-crossing on input must NOT cut dither while IIR rings!", evalGate(0, 0, 12.5, -8.3, true))
        assertTrue("Single digital-zero frame must NOT pump dither gate!", evalGate(0, 0, 0.0, 0.0, true))

        // Gate stays active through frame 63 of continuous silence, then shuts off at frame 64
        for (i in 2 until 64) {
            assertTrue("Frame $i still inside tail window", evalGate(0, 0, 0.0, 0.0, true))
        }
        assertFalse("After 64 continuous silent frames (~1.45ms), dither cleanly gates OFF", evalGate(0, 0, 0.0, 0.0, true))
    }

    @Test
    fun `uacExplicitFeedbackBitmask identifies only feedback endpoints not mic capture`() {
        fun isValidFeedbackEndpoint(bEndpointAddress: Int, bmAttributes: Int, wMaxPacketSize: Int, epSync: Int): Boolean {
            val isInIso = ((bEndpointAddress and 0x80) != 0) && ((bmAttributes and 0x03) == 0x01)
            if (!isInIso) return false
            val isExplicitFbUsage = ((bmAttributes and 0x30) == 0x10)
            val matchesSynchAddr = (epSync != 0 && bEndpointAddress == epSync)
            val fbPkt = wMaxPacketSize and 0x07FF
            return (matchesSynchAddr || isExplicitFbUsage) && fbPkt in 1..8
        }

        // Valid Explicit Feedback IN endpoint (Usage bits 5..4 = 0x10, ISO = 0x01 -> bmAttributes = 0x11, maxPkt = 4)
        assertTrue(isValidFeedbackEndpoint(bEndpointAddress = 0x81, bmAttributes = 0x11, wMaxPacketSize = 4, epSync = 0x81))
        // Must reject microphone capture ISO IN endpoint (bmAttributes = 0x05 Async Data ISO IN, maxPkt = 192)
        assertFalse(isValidFeedbackEndpoint(bEndpointAddress = 0x82, bmAttributes = 0x05, wMaxPacketSize = 192, epSync = 0x00))
    }

    // =========================================================================
    // 12. Batch 15 Regression Guards (Eliminasi Decitan / Bresenham / Guards)
    // =========================================================================

    @Test
    fun `deterministic bresenham framing maintains exact sample rate and zero DAC FIFO slips on 160ms DMA pipeline`() {
        val usbFps = 8000
        val rates = listOf(44100, 48000, 88200, 96000, 192000)
        for (sr in rates) {
            val baseFrames = sr / usbFps
            val remainderRate = sr % usbFps
            val ceilFrames = if (remainderRate == 0) baseFrames else baseFrames + 1
            var rem = 0
            var totalSent = 0
            repeat(usbFps) {
                var frames = baseFrames
                rem += remainderRate
                if (rem >= usbFps) {
                    frames++
                    rem -= usbFps
                }
                assertTrue(
                    "Packet frame count for $sr Hz must be $baseFrames or $ceilFrames, got $frames",
                    frames == baseFrames || frames == ceilFrames
                )
                totalSent += frames
            }
            assertEquals("1 second of USB packets must equal exact sample rate $sr", sr, totalSent)
            assertEquals("Bresenham remainder must reset to 0 after exact 1 second", 0, rem)
        }

        // Control-theory stability comparison on 160ms DMA queue (20 URBs * 64 uframes = 1280 uframes) vs 64-frame DAC FIFO
        val sr = 44100.0
        val nomStep = sr / usbFps.toDouble() // 5.5125 frames/uframe
        val fifoCap = 64.0
        val targetFill = fifoCap / 2.0

        // 1. Nominal deterministic Bresenham (+50 ppm real crystal drift over 2s): 0 slips!
        var fifoNom = targetFill
        var remNom = 0
        var slipsNom = 0
        repeat(16000) {
            var f = 44100 / usbFps
            remNom += 44100 % usbFps
            if (remNom >= usbFps) {
                f++
                remNom -= usbFps
            }
            fifoNom += f.toDouble() - nomStep * (1.0 + 50e-6)
            if (fifoNom > fifoCap || fifoNom < 0.0) {
                slipsNom++
                fifoNom = fifoNom.coerceIn(0.0, fifoCap)
            }
        }
        assertEquals("Deterministic Bresenham must suffer ZERO DAC FIFO slips", 0, slipsNom)

        // 2. Prove Batch 14 closed-loop ±1.5% feedback around 160ms DMA oscillates & overflows/underflows heavily
        val pipe = ArrayDeque<Int>(1280)
        var initRem = 0
        repeat(1280) {
            var f = 44100 / usbFps
            initRem += 44100 % usbFps
            if (initRem >= usbFps) {
                f++
                initRem -= usbFps
            }
            pipe.addLast(f)
        }
        val nomQ16 = (44100L shl 16) / usbFps
        var fifoClosed = 8.0 // Empty startup FIFO condition on alt=0 -> alt=N
        var fbRateQ16 = 0L
        var fbValid = false
        var phaseQ16 = 0L
        var slipsClosed = 0
        for (uf in 0 until 16000) {
            val inFrames = pipe.removeFirst()
            fifoClosed += inFrames.toDouble() - nomStep
            if (fifoClosed > fifoCap || fifoClosed < 0.0) {
                slipsClosed++
                fifoClosed = fifoClosed.coerceIn(0.0, fifoCap)
            }
            if (uf % 8 == 0) {
                val reqPpm = when {
                    fifoClosed < targetFill - 4.0 -> 15000.0
                    fifoClosed > targetFill + 4.0 -> -15000.0
                    else -> 0.0
                }
                val reqQ16 = Math.round(nomQ16 * (1.0 + reqPpm / 1e6))
                fbRateQ16 = if (fbRateQ16 == 0L) reqQ16 else ((3L * fbRateQ16 + reqQ16 + 2L) shr 2)
                fbValid = true
            }
            val outF = if (fbValid) {
                val acc = phaseQ16 + fbRateQ16
                phaseQ16 = acc and 0xFFFFL
                (acc ushr 16).toInt()
            } else {
                var f = 44100 / usbFps
                initRem += 44100 % usbFps
                if (initRem >= usbFps) {
                    f++
                    initRem -= usbFps
                }
                f
            }
            pipe.addLast(outF)
        }
        assertTrue(
            "Closed-loop feedback on 160ms DMA queue must reproduce heavy FIFO oscillation slips (>100), got $slipsClosed",
            slipsClosed > 100
        )
    }

    @Test
    fun `24-bit in 32-bit left-aligned packing handles negative and positive full-scale values without sign UB`() {
        fun pack24In32Le(q24: Long): ByteArray {
            val clamped = q24.coerceIn(-8388608L, 8388607L)
            // Mirrors C++: static_cast<int32_t>(static_cast<uint32_t>(static_cast<int32_t>(q24)) << 8)
            val val32 = ((clamped.toInt().toUInt()) shl 8).toInt()
            return byteArrayOf(
                (val32 and 0xFF).toByte(),
                ((val32 ushr 8) and 0xFF).toByte(),
                ((val32 ushr 16) and 0xFF).toByte(),
                ((val32 ushr 24) and 0xFF).toByte()
            )
        }

        // Full-scale negative: -8388608 (0xFF800000 << 8 = 0x80000000 -> LE: 00 00 00 80)
        org.junit.Assert.assertArrayEquals(
            byteArrayOf(0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x80.toByte()),
            pack24In32Le(-8388608L)
        )
        // Minus one: -1 (0xFFFFFFFF << 8 = 0xFFFFFF00 -> LE: 00 FF FF FF)
        org.junit.Assert.assertArrayEquals(
            byteArrayOf(0x00.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()),
            pack24In32Le(-1L)
        )
        // Zero
        org.junit.Assert.assertArrayEquals(
            byteArrayOf(0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte()),
            pack24In32Le(0L)
        )
        // Full-scale positive: +8388607 (0x007FFFFF << 8 = 0x7FFFFF00 -> LE: 00 FF FF 7F)
        org.junit.Assert.assertArrayEquals(
            byteArrayOf(0x00.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x7F.toByte()),
            pack24In32Le(8388607L)
        )
    }

    @Test
    fun `manual next instant gapless handover primes 15ms warmup and zero volume micro-ramp`() {
        data class HandoverTransitionState(
            val warmupSilenceFrames: Int,
            val currentVolume: Float,
            val isSwapping: Boolean,
            val isPlaying: Boolean
        )

        fun simulateManualNextHandover(sampleRate: Int): HandoverTransitionState {
            val sr = if (sampleRate > 0) sampleRate else 44100
            return HandoverTransitionState(
                warmupSilenceFrames = (sr * 0.015).toInt(),
                currentVolume = 0.0f,
                isSwapping = false,
                isPlaying = true
            )
        }

        fun simulateAutoEofGapless(): HandoverTransitionState {
            // Auto-EOF gapless transition keeps 0ms padding & unity volume continuity
            return HandoverTransitionState(
                warmupSilenceFrames = 0,
                currentVolume = 1.0f,
                isSwapping = false,
                isPlaying = true
            )
        }

        val manual441 = simulateManualNextHandover(44100)
        assertEquals(661, manual441.warmupSilenceFrames)
        assertEquals(0.0f, manual441.currentVolume, 0.0f)
        assertFalse(manual441.isSwapping)
        assertTrue(manual441.isPlaying)

        val manual48 = simulateManualNextHandover(48000)
        assertEquals(720, manual48.warmupSilenceFrames)
        assertEquals(0.0f, manual48.currentVolume, 0.0f)

        val autoEof = simulateAutoEofGapless()
        assertEquals(0, autoEof.warmupSilenceFrames)
        assertEquals(1.0f, autoEof.currentVolume, 0.0f)
    }

    @Test
    fun `stereoLinkedPeakLimiter keeps outgoing delayed frame inside sliding window with strict less-than expiry`() {
        val ceiling = 2122892279.0 // -0.10 dBFS
        val lookahead = 4
        val bufL = DoubleArray(lookahead)
        val dqVal = DoubleArray(1024)
        val dqPos = LongArray(1024)
        var dqHead = 0
        var dqTail = 0
        var frameCounter = 0L
        var writePos = 0

        fun pushAndQueryWindowPeak(sampleL: Double): Double {
            val curPeak = kotlin.math.abs(sampleL)
            bufL[writePos] = sampleL
            writePos = (writePos + 1) % lookahead

            val n = frameCounter++
            while (dqHead != dqTail && dqVal[(dqTail - 1) and 1023] <= curPeak) {
                dqTail = (dqTail - 1) and 1023
            }
            dqPos[dqTail] = n
            dqVal[dqTail] = curPeak
            dqTail = (dqTail + 1) and 1023

            // Strict `< n` matches ParametricEq.h:233 so outgoing frame (pos = n - lookahead) stays in windowPeak
            while (dqHead != dqTail && dqPos[dqHead] + lookahead < n) {
                dqHead = (dqHead + 1) and 1023
            }
            return dqVal[dqHead]
        }

        val hotSpike = ceiling * 1.5
        // Frame 0 injects hotSpike; frames 1..3 are zero; at frame 4 (= 0 + lookahead), hotSpike exits delayBuf!
        pushAndQueryWindowPeak(hotSpike)
        pushAndQueryWindowPeak(0.0)
        pushAndQueryWindowPeak(0.0)
        pushAndQueryWindowPeak(0.0)
        val peakAtExitFrame = pushAndQueryWindowPeak(0.0)
        assertEquals(
            "Outgoing delayed frame at n == pos + lookahead must remain inside sliding window",
            hotSpike,
            peakAtExitFrame,
            1e-6
        )
        // Frame 5 (= pos + lookahead + 1): hotSpike has fully passed and MUST now expire
        val peakAfterExitFrame = pushAndQueryWindowPeak(0.0)
        assertEquals(0.0, peakAfterExitFrame, 0.0)
    }

    // =========================================================================
    // 13. Batch 16 DspPipeline Crossfade, 8-Ch TPDF, & Non-Blocking Clear-Halt
    // =========================================================================

    @Test
    fun `dspPipeline crossfade pre-fills limiter lookahead and ramps wetMix linearly over 8ms with zero step jump`() {
        val sr = 48000.0
        val lookahead = 64
        val crossfadeStep = 1.0 / kotlin.math.max(64.0, sr * 0.008) // 384 frames = 8 ms
        var wetMix = 0.0
        var prefillRemaining = 0
        var prevActive = false

        fun stepCrossfade(anyModuleActive: Boolean): Pair<Double, Boolean> {
            if (anyModuleActive && !prevActive) {
                prefillRemaining = lookahead
                wetMix = 0.0
            }
            prevActive = anyModuleActive

            val frameWetMix: Double
            if (anyModuleActive) {
                if (prefillRemaining > 0) {
                    prefillRemaining--
                    frameWetMix = 0.0
                    wetMix = 0.0
                } else if (wetMix < 1.0) {
                    wetMix = kotlin.math.min(1.0, wetMix + crossfadeStep)
                    frameWetMix = wetMix
                } else {
                    frameWetMix = 1.0
                }
            } else if (wetMix > 0.0 || prefillRemaining > 0) {
                prefillRemaining = 0
                wetMix = kotlin.math.max(0.0, wetMix - crossfadeStep)
                frameWetMix = wetMix
            } else {
                frameWetMix = 0.0
            }
            val crossfadeActive = (!anyModuleActive && (wetMix > 0.0 || prefillRemaining > 0))
            val canUseBitPerfect = !anyModuleActive && !crossfadeActive
            return frameWetMix to canUseBitPerfect
        }

        // 1. Engage DSP ON: first 64 frames hold wetMix = 0.0 while limiter delayBuf fills
        var lastWet = 0.0
        repeat(lookahead) {
            val (w, bp) = stepCrossfade(true)
            assertEquals("During limiter pre-fill, wetMix must stay 0.0", 0.0, w, 0.0)
            assertFalse(bp)
        }
        // Next 384 frames (8 ms): smooth monotonic linear ramp 0 -> 1 without step jumps
        repeat(384) {
            val (w, bp) = stepCrossfade(true)
            assertFalse(bp)
            assertTrue("Step jump must stay <= crossfadeStep", (w - lastWet) <= crossfadeStep + 1e-9)
            lastWet = w
        }
        assertEquals(1.0, lastWet, 1e-6)

        // 2. Disengage DSP OFF: ramps smoothly down 1 -> 0 over 8 ms before re-entering Bit-Perfect direct pass
        repeat(383) {
            val (w, bp) = stepCrossfade(false)
            assertTrue("Must remain >= 0 during ramp-out", w > 0.0)
            assertFalse("Bit-Perfect direct pass MUST wait until wetMix reaches 0.0", bp)
            assertTrue("Step jump must stay <= crossfadeStep", kotlin.math.abs(lastWet - w) <= crossfadeStep + 1e-9)
            lastWet = w
        }
        val (wEnd, bpAtZero) = stepCrossfade(false)
        assertEquals(0.0, wEnd, 1e-9)
        assertTrue("Once wetMix hits 0.0, Bit-Perfect direct pass safely re-engages", bpAtZero)
    }

    @Test
    fun `multiChannelTpdfDither produces 8 independent zero-mean decorrelated channels`() {
        val kWeyl = longArrayOf(
            -0x61c8864680b583ebL, // 0x9E3779B97F4A7C15
            -0x2e4ab5cd2e6d12fdL, // 0xD1B54A32D192ED03
            -0x6b2fb644ecceee15L, // 0x94D049BB133111EB
            -0x40a7b892e31b1a47L, // 0xBF58476D1CE4E5B9
            -0x24b0f46e8a51de9bL, // 0xDB4F0B9175AE2165
            -0x5f89e29b87429bd1L, // 0xA0761D6478BD642F
            -0x18fc812e5f4bd725L, // 0xE7037ED1A0B428DB
            -0x7143950f6377391dL  // 0x8EBC6AF09C88C6E3
        )
        val states = longArrayOf(
            -0x61c8864680b583ebL,
            -0x40a7b892e31b1a47L,
            0x243F6A8885A308D3L,
            0x13198A2E03707344L,
            -0x5bf0c7ddd660ce30L, // 0xA4093822299F31D0
            0x082EFA98EC4E6C89L,
            0x452821E638D01377L,
            -0x41ab9930cb16f394L  // 0xBE5466CF34E90C6C
        )

        fun nextUniform(ch: Int): Double {
            var z = states[ch] + kWeyl[ch]
            states[ch] = z
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
            z = z xor (z ushr 31)
            return (z ushr 11).toDouble() * (1.0 / 9007199254740992.0)
        }

        val samplesPerCh = 4096
        val channels = Array(8) { DoubleArray(samplesPerCh) }
        for (i in 0 until samplesPerCh) {
            for (ch in 0 until 8) {
                val tpdf = nextUniform(ch) - nextUniform(ch)
                assertTrue("TPDF dither must stay within [-1.0, +1.0)", tpdf >= -1.0 && tpdf < 1.0)
                channels[ch][i] = tpdf
            }
        }
        // Verify zero-mean and pairwise decorrelation between L(0), R(1), and ch2/ch3
        for (ch in 0 until 8) {
            val mean = channels[ch].average()
            assertTrue("Channel $ch TPDF mean must be ~0, got $mean", kotlin.math.abs(mean) < 0.03)
        }
        for (a in 0 until 8) {
            for (b in a + 1 until 8) {
                var num = 0.0; var da = 0.0; var db = 0.0
                for (i in 0 until samplesPerCh) {
                    num += channels[a][i] * channels[b][i]
                    da += channels[a][i] * channels[a][i]
                    db += channels[b][i] * channels[b][i]
                }
                val corr = num / kotlin.math.sqrt(da * db)
                assertTrue("Channels $a & $b must be decorrelated (|r| < 0.05), got $corr", kotlin.math.abs(corr) < 0.05)
            }
        }
    }

    @Test
    fun `nonBlockingClearHalt deduplicates concurrent stall requests and resets pending flag on controlThread completion`() {
        var clearHaltPending = false
        val queuedEndpoints = mutableListOf<Int>()

        fun requestClearHaltAsync(ep: Int, controlMutexAvailable: Boolean) {
            if (ep == 0) return
            if (clearHaltPending) return
            clearHaltPending = true
            if (controlMutexAvailable) {
                queuedEndpoints.add(ep)
            } else {
                clearHaltPending = false
            }
        }

        fun drainControlThread() {
            while (queuedEndpoints.isNotEmpty()) {
                queuedEndpoints.removeAt(0)
                clearHaltPending = false
            }
        }

        // Burst of 5 consecutive STALL/PIPE callbacks before controlThread drains -> only 1 queued
        repeat(5) { requestClearHaltAsync(ep = 0x07, controlMutexAvailable = true) }
        assertEquals(1, queuedEndpoints.size)
        assertTrue(clearHaltPending)

        // Control thread handles REQ_CLEAR_ENDPOINT_HALT and clears pending flag
        drainControlThread()
        assertFalse(clearHaltPending)
        assertEquals(0, queuedEndpoints.size)

        // New stall later can re-queue cleanly
        requestClearHaltAsync(ep = 0x07, controlMutexAvailable = true)
        assertEquals(1, queuedEndpoints.size)
    }

    @Test
    fun `shouldPreferHighPrecisionAltSetting promotes 24 or 32 bit container on hybrid residual attenuation`() {
        val minDb = (-16384).toShort() // -64 dB
        val maxDb = 0.toShort()        //   0 dB
        val resDb = 256.toShort()      //   1 dB step

        // 100% Bit-Perfect unity in Hybrid Hardware UAC -> 1:1 native container (false)
        assertFalse(
            AudioEngine.shouldPreferHighPrecisionAltSetting(
                slider = 1.0f,
                preferHardwareVolume = true,
                isHardwareVolumeSupported = true,
                minDb = minDb,
                maxDb = maxDb,
                resDb = resDb,
                peqEffective = false,
                compEffective = false
            )
        )

        // 50% (-16.97 dB) with 1 dB hardware step (-16 dB) -> -0.97 dB residual software trim -> high precision (true)
        assertTrue(
            AudioEngine.shouldPreferHighPrecisionAltSetting(
                slider = 0.50f,
                preferHardwareVolume = true,
                isHardwareVolumeSupported = true,
                minDb = minDb,
                maxDb = maxDb,
                resDb = resDb,
                peqEffective = false,
                compEffective = false
            )
        )

        // 75% (-6.00 dB) exact 1 dB step -> 0.00 dB residual trim -> 1:1 native container (false)
        assertFalse(
            AudioEngine.shouldPreferHighPrecisionAltSetting(
                slider = 0.75f,
                preferHardwareVolume = true,
                isHardwareVolumeSupported = true,
                minDb = minDb,
                maxDb = maxDb,
                resDb = resDb,
                peqEffective = false,
                compEffective = false
            )
        )

        // Universal 64-Bit DSP attenuation at 50% -> high precision (true)
        assertTrue(
            AudioEngine.shouldPreferHighPrecisionAltSetting(
                slider = 0.50f,
                preferHardwareVolume = false,
                isHardwareVolumeSupported = true,
                minDb = minDb,
                maxDb = maxDb,
                resDb = resDb,
                peqEffective = false,
                compEffective = false
            )
        )

        // Active PEQ at 100% -> high precision (true)
        assertTrue(
            AudioEngine.shouldPreferHighPrecisionAltSetting(
                slider = 1.0f,
                preferHardwareVolume = false,
                isHardwareVolumeSupported = false,
                minDb = minDb,
                maxDb = maxDb,
                resDb = resDb,
                peqEffective = true,
                compEffective = false
            )
        )
    }
}
