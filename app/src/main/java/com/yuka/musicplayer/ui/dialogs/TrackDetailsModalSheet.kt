package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.metadata.buildInitialTrackMetadata
import com.yuka.musicplayer.metadata.extractDetailedTrackMetadata
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.glyphs.GlyphEqualizer
import com.yuka.musicplayer.ui.components.glyphs.GlyphList
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoM3ESheetChrome
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import kotlinx.coroutines.delay
import java.io.File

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
    var rememberedTarget by remember { mutableStateOf(target) }
    SideEffect {
        if (target != null) {
            rememberedTarget = target
        }
    }
    val activeTarget = target ?: rememberedTarget ?: return

    val accent = LocalAccentColor.current
    var metadata by remember(activeTarget, scannedItem) {
        mutableStateOf(buildInitialTrackMetadata(activeTarget, scannedItem))
    }

    val isSheetVisible = target != null
    LaunchedEffect(isSheetVisible, activeTarget, scannedItem) {
        if (!isSheetVisible) return@LaunchedEffect
        delay(160L)
        metadata = extractDetailedTrackMetadata(activeTarget, scannedItem)
    }

    CyberBottomSheet(
        visible = isSheetVisible,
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
                    modifier = Modifier.size(54.dp),
                    cornerRadius = 14.dp,
                    containerColor = m3SurfaceContainerHigh()
                ) {
                    GlyphMusicNote(color = accent, modifier = Modifier.size(24.dp))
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
                OtoSectionEyebrow(text = "AUDIO SPECIFICATIONS")

                val specTiles = listOf(
                    SongSpecTile("FORMAT", metadata.format, GroupedCardPosition.TOP),
                    SongSpecTile("SAMPLE RATE", metadata.sampleRate, GroupedCardPosition.TOP),
                    SongSpecTile("BIT DEPTH", metadata.bitDepth, GroupedCardPosition.BOTTOM),
                    SongSpecTile("BITRATE", metadata.bitrate, GroupedCardPosition.BOTTOM)
                )

                val accentCardBg = accent.copy(alpha = 0.06f).compositeOver(m3SurfaceContainerLow())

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
                                    containerColor = accentCardBg,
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

                OtoSectionEyebrow(text = "FILE & TAG METADATA")

                val rows = buildList {
                    add(Triple("Title", metadata.title, false))
                    add(Triple("Artist", metadata.artist, false))
                    add(Triple("Album", metadata.album, false))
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
                            containerColor = accentCardBg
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
