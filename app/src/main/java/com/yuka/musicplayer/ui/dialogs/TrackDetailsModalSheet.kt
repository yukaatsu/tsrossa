package com.yuka.musicplayer.ui.dialogs

import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.GlyphEqualizer
import com.yuka.musicplayer.ui.components.GlyphList
import com.yuka.musicplayer.ui.components.GlyphMusicNote
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.util.TrackAlbumThumbnail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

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

private data class SongSpecTile(
    val label: String,
    val value: String,
    val position: GroupedCardPosition
)

/**
 * Oto Music bi.xml inspired 4-Tile Song Info sheet + audiophile Signal Path & Logs jump.
 */
@Composable
fun TrackDetailsModalSheet(
    target: File?,
    scannedItem: ScannedMusicItem? = null,
    onDismissRequest: () -> Unit,
    onOpenSignalPath: (() -> Unit)? = null,
    onOpenSystemLogs: (() -> Unit)? = null
) {
    var rememberedTarget by remember { mutableStateOf<File?>(null) }
    if (target != null) {
        rememberedTarget = target
    }
    val activeTarget = rememberedTarget ?: return

    val accent = LocalAccentColor.current
    val initialSampleRate = scannedItem?.sampleRateHz?.takeIf { it > 0 }?.let { formatSampleRate(it) } ?: "--"
    val initialBitDepth = scannedItem?.bitDepth?.takeIf { it > 0 }?.let { "$it-bit" } ?: "--"
    val initialBitrate = scannedItem?.bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" } ?: "--"

    var metadata by remember(activeTarget, scannedItem) {
        mutableStateOf(
            DetailedTrackMetadata(
                title = scannedItem?.displayTitle?.ifBlank { scannedItem.title }
                    ?: activeTarget.nameWithoutExtension.ifEmpty { activeTarget.name },
                artist = scannedItem?.displayArtist?.ifBlank { scannedItem.artist } ?: "Loading...",
                album = scannedItem?.album?.ifBlank { "Unknown Album" } ?: "Loading...",
                albumArtist = scannedItem?.albumArtist ?: "",
                genre = scannedItem?.genre ?: "",
                year = scannedItem?.year?.takeIf { it > 0 }?.toString() ?: "",
                trackNumber = scannedItem?.trackNumber?.takeIf { it > 0 }?.toString() ?: "",
                composer = scannedItem?.composer ?: "",
                durationFormatted = scannedItem?.durationMs?.takeIf { it > 0 }?.let { formatDuration(it) } ?: "--:--",
                format = scannedItem?.formatLabel?.ifBlank { activeTarget.extension.uppercase() }
                    ?: activeTarget.extension.uppercase().ifEmpty { "AUDIO" },
                sampleRate = initialSampleRate,
                bitDepth = initialBitDepth,
                bitrate = initialBitrate,
                fileSizeFormatted = formatFileSize(activeTarget.length()),
                filePath = activeTarget.absolutePath
            )
        )
    }

    LaunchedEffect(activeTarget, scannedItem) {
        withContext(Dispatchers.IO) {
            delay(160L)
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(activeTarget.absolutePath)
                val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?: scannedItem?.title?.ifBlank { null }
                    ?: activeTarget.nameWithoutExtension.ifEmpty { activeTarget.name }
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
                val sampleRateStr = resolvedSampleRateHz?.let { formatSampleRate(it) } ?: "--"

                val bitsPerSample = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
                } else null
                val resolvedBitDepth = bitsPerSample?.takeIf { it > 0 } ?: scannedItem?.bitDepth?.takeIf { it > 0 }
                val bitDepthStr = resolvedBitDepth?.let { "$it-bit" }
                    ?: if (activeTarget.extension.lowercase() in setOf("flac", "wav", "aiff", "alac")) "Lossless" else "--"

                metadata = DetailedTrackMetadata(
                    title = title,
                    artist = artist,
                    album = album,
                    albumArtist = albumArtist,
                    genre = genre,
                    year = year,
                    trackNumber = trackNumber,
                    composer = composer,
                    durationFormatted = formatDuration(durationMs),
                    format = activeTarget.extension.uppercase().ifEmpty { "AUDIO" },
                    sampleRate = sampleRateStr,
                    bitDepth = bitDepthStr,
                    bitrate = bitrateStr,
                    fileSizeFormatted = formatFileSize(activeTarget.length()),
                    filePath = activeTarget.absolutePath
                )
            } catch (_: Exception) {
                // Keep scanned metadata fallback
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {}
            }
        }
    }

    CyberBottomSheet(
        visible = target != null,
        onDismissRequest = onDismissRequest,
        maxHeightFraction = 0.84f,
        wrapHeight = false
    ) {
        OtoM3ESheetChrome(
            eyebrow = "SONG INFO",
            title = metadata.title,
            description = "${metadata.artist} • ${metadata.album}",
            trailing = {
                TrackAlbumThumbnail(
                    filePath = activeTarget.absolutePath,
                    isCurrentTrack = false,
                    currentTrackArt = null,
                    modifier = Modifier.size(54.dp),
                    cornerRadius = 14.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(m3SubtleFill(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphMusicNote(color = accent, modifier = Modifier.size(24.dp))
                    }
                }
            },
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Oto bi.xml 4-Tile Audiophile Spec Grid (2x2 M3E tiles)
                OtoSectionEyebrow(text = "AUDIO SPECIFICATIONS")

                val specTiles = listOf(
                    SongSpecTile("FORMAT", metadata.format, GroupedCardPosition.TOP),
                    SongSpecTile("SAMPLE RATE", metadata.sampleRate, GroupedCardPosition.TOP),
                    SongSpecTile("BIT DEPTH", metadata.bitDepth, GroupedCardPosition.BOTTOM),
                    SongSpecTile("BITRATE", metadata.bitrate, GroupedCardPosition.BOTTOM)
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (row in 0..1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (col in 0..1) {
                                val tile = specTiles[row * 2 + col]
                                OtoGroupedCard(
                                    position = tile.position,
                                    containerColor = m3SurfaceContainerLow(),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        Text(
                                            text = tile.label,
                                            color = accent,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = OtoMonoFont,
                                            letterSpacing = 0.6.sp
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = tile.value,
                                            color = m3OnSurface(),
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = ModernSansFont,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Deep Audiophile Actions Row (if wired)
                if (onOpenSignalPath != null || onOpenSystemLogs != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onOpenSignalPath != null) {
                            OtoTonalButton(
                                text = "Signal Path",
                                onClick = {
                                    onDismissRequest()
                                    onOpenSignalPath()
                                },
                                height = 42.dp,
                                leadingIcon = {
                                    GlyphEqualizer(color = accent, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (onOpenSystemLogs != null) {
                            OtoTonalButton(
                                text = "Engine Logs",
                                onClick = {
                                    onDismissRequest()
                                    onOpenSystemLogs()
                                },
                                height = 42.dp,
                                leadingIcon = {
                                    GlyphList(color = accent, modifier = Modifier.size(16.dp))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Grouped Tags & Storage Info
                OtoSectionEyebrow(text = "FILE & TAG METADATA")

                val rows = buildList {
                    add(Triple("Title", metadata.title, false))
                    add(Triple("Artist", metadata.artist, false))
                    add(Triple("Album", metadata.album, false))
                    if (metadata.albumArtist.isNotEmpty()) add(Triple("Album Artist", metadata.albumArtist, false))
                    if (metadata.genre.isNotEmpty()) add(Triple("Genre", metadata.genre, false))
                    if (metadata.year.isNotEmpty()) add(Triple("Year", metadata.year, false))
                    if (metadata.trackNumber.isNotEmpty()) add(Triple("Track No.", metadata.trackNumber, false))
                    if (metadata.composer.isNotEmpty()) add(Triple("Composer", metadata.composer, false))
                    add(Triple("Duration", metadata.durationFormatted, false))
                    add(Triple("File Size", metadata.fileSizeFormatted, false))
                    add(Triple("File Path", metadata.filePath, true))
                }

                Column(verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)) {
                    rows.forEachIndexed { index, (label, value, isMono) ->
                        OtoGroupedCard(
                            position = resolveGroupedPosition(index, rows.size),
                            containerColor = m3SurfaceContainerLow()
                        ) {
                            MetadataDetailRow(
                                label = label,
                                value = value,
                                isMono = isMono,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun MetadataDetailRow(
    label: String,
    value: String,
    isMono: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = m3OnSurfaceVariant(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = ModernSansFont
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value.ifEmpty { "-" },
            color = m3OnSurface(),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Normal,
            fontFamily = if (isMono) OtoMonoFont else ModernSansFont,
            lineHeight = 18.sp
        )
    }
}

private fun formatSampleRate(hz: Int): String {
    val khz = hz / 1000.0
    return if (khz == khz.toInt().toDouble()) {
        "${khz.toInt()} kHz"
    } else {
        String.format(Locale.US, "%.1f kHz", khz)
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0) return "--:--"
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.2f MB", mb)
    } else {
        String.format(Locale.US, "%.1f KB", kb)
    }
}
