package com.yuka.musicplayer.metadata

import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.util.AudioFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Immutable
data class DetailedTrackMetadata(
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val genre: String,
    val year: String,
    val trackNumber: String,
    val composer: String,
    val durationFormatted: String,
    val format: String,
    val sampleRate: String,
    val bitDepth: String,
    val bitrate: String,
    val fileSizeFormatted: String,
    val filePath: String
)

private val LOSSLESS_EXTENSIONS = setOf("flac", "wav", "aiff", "alac")

internal fun buildInitialTrackMetadata(
    target: File,
    scannedItem: ScannedMusicItem?
): DetailedTrackMetadata {
    val sampleRate = scannedItem?.sampleRateHz?.takeIf { it > 0 }
        ?.let { AudioFormatters.formatSampleRateKhz(it, zeroPlaceholder = "0 kHz") } ?: "--"
    val bitDepth = scannedItem?.bitDepth?.takeIf { it > 0 }?.let { "$it-bit" } ?: "--"
    val bitrate = scannedItem?.bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" } ?: "--"
    val extUpper = target.extension.uppercase()

    return DetailedTrackMetadata(
        title = scannedItem?.displayTitle?.ifBlank { scannedItem.title }
            ?: target.nameWithoutExtension.ifEmpty { target.name },
        artist = scannedItem?.displayArtist?.ifBlank { scannedItem.artist } ?: "Loading...",
        album = scannedItem?.album?.ifBlank { "Unknown Album" } ?: "Loading...",
        albumArtist = scannedItem?.albumArtist ?: "",
        genre = scannedItem?.genre ?: "",
        year = scannedItem?.year?.takeIf { it > 0 }?.toString() ?: "",
        trackNumber = scannedItem?.trackNumber?.takeIf { it > 0 }?.toString() ?: "",
        composer = scannedItem?.composer ?: "",
        durationFormatted = scannedItem?.durationMs?.takeIf { it > 0 }
            ?.let { AudioFormatters.formatDurationPadded(it, emptyPlaceholder = "--:--") } ?: "--:--",
        format = scannedItem?.formatLabel?.ifBlank { extUpper } ?: extUpper.ifEmpty { "AUDIO" },
        sampleRate = sampleRate,
        bitDepth = bitDepth,
        bitrate = bitrate,
        fileSizeFormatted = "--",
        filePath = target.absolutePath
    )
}

internal suspend fun extractDetailedTrackMetadata(
    target: File,
    scannedItem: ScannedMusicItem?
): DetailedTrackMetadata = withContext(Dispatchers.IO) {
    val fileSizeFormatted = runCatching {
        AudioFormatters.formatFileSizeShort(target.length(), mbDecimals = 2, kbDecimals = 1)
    }.getOrDefault("--")

    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(target.absolutePath)
        val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            ?: scannedItem?.title?.ifBlank { null }
            ?: target.nameWithoutExtension.ifEmpty { target.name }
        val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            ?: scannedItem?.artist?.ifBlank { null }
            ?: "Unknown Artist"
        val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            ?: scannedItem?.album?.ifBlank { null }
            ?: "Unknown Album"
        val albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
            ?: scannedItem?.albumArtist ?: ""
        val genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
            ?: scannedItem?.genre ?: ""
        val year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
            ?: scannedItem?.year?.takeIf { it > 0 }?.toString() ?: ""
        val trackNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
            ?: scannedItem?.trackNumber?.takeIf { it > 0 }?.toString() ?: ""
        val composer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER)
            ?: scannedItem?.composer ?: ""

        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            ?: scannedItem?.durationMs ?: 0L
        val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
        val bitrateStr = when {
            bitrateBps != null && bitrateBps > 0 -> "${bitrateBps / 1000} kbps"
            scannedItem != null && scannedItem.bitrateKbps > 0 -> "${scannedItem.bitrateKbps} kbps"
            else -> "--"
        }

        val sampleRateHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
        } else null
        val resolvedSampleRateHz = sampleRateHz?.takeIf { it > 0 } ?: scannedItem?.sampleRateHz?.takeIf { it > 0 }
        val sampleRateStr = resolvedSampleRateHz
            ?.let { AudioFormatters.formatSampleRateKhz(it, zeroPlaceholder = "0 kHz") } ?: "--"

        val bitsPerSample = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
        } else null
        val resolvedBitDepth = bitsPerSample?.takeIf { it > 0 } ?: scannedItem?.bitDepth?.takeIf { it > 0 }
        val bitDepthStr = resolvedBitDepth?.let { "$it-bit" }
            ?: if (target.extension.lowercase() in LOSSLESS_EXTENSIONS) "Lossless" else "--"

        DetailedTrackMetadata(
            title = title,
            artist = artist,
            album = album,
            albumArtist = albumArtist,
            genre = genre,
            year = year,
            trackNumber = trackNumber,
            composer = composer,
            durationFormatted = AudioFormatters.formatDurationPadded(durationMs, emptyPlaceholder = "--:--"),
            format = target.extension.uppercase().ifEmpty { "AUDIO" },
            sampleRate = sampleRateStr,
            bitDepth = bitDepthStr,
            bitrate = bitrateStr,
            fileSizeFormatted = fileSizeFormatted,
            filePath = target.absolutePath
        )
    } catch (_: Exception) {
        buildInitialTrackMetadata(target, scannedItem).copy(fileSizeFormatted = fileSizeFormatted)
    } finally {
        runCatching { retriever.release() }
    }
}
