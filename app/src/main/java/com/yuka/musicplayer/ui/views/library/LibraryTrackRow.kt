package com.yuka.musicplayer.ui.views

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.util.TrackAlbumThumbnail

@Immutable
internal data class LibraryTrackRowPalette(
    val accent: Color,
    val onAccent: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val subtleFill08: Color,
    val subtleFill15: Color,
    val playingRowBg: Color,
    val selectedRowBg: Color,
    val nowPlayingThumbBg: Color,
    val secondaryPlayingColor: Color,
    val thumbnailBg: Color
)

@Composable
internal fun rememberLibraryTrackRowPalette(): LibraryTrackRowPalette {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val onSurface = m3OnSurface()
    val onSurfaceVariant = m3OnSurfaceVariant()
    val subtleFill08 = m3SubtleFill(alpha = 0.08f)
    val subtleFill15 = m3SubtleFill(alpha = 0.15f)
    val thumbnailBg = m3SurfaceContainerLow()
    return remember(accent, onAccent, onSurface, onSurfaceVariant, subtleFill08, subtleFill15, thumbnailBg) {
        LibraryTrackRowPalette(
            accent = accent,
            onAccent = onAccent,
            onSurface = onSurface,
            onSurfaceVariant = onSurfaceVariant,
            subtleFill08 = subtleFill08,
            subtleFill15 = subtleFill15,
            playingRowBg = accent.copy(alpha = 0.13f),
            selectedRowBg = accent.copy(alpha = 0.22f),
            nowPlayingThumbBg = accent.copy(alpha = 0.22f),
            secondaryPlayingColor = accent.copy(alpha = 0.85f),
            thumbnailBg = thumbnailBg
        )
    }
}

/**
 * 100% Skippable track row for Compose 1.5.3 (no unstable Shape or HapticFeedback parameters),
 * drawing active/selected highlights via drawBehind with zero GPU stencil clipping overhead.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibraryTrackRow(
    item: ScannedMusicItem,
    isPlaying: Boolean,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    inPlaylist: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit,
    palette: LibraryTrackRowPalette = rememberLibraryTrackRowPalette(),
    selectionRole: ContiguousSelectionRole = ContiguousSelectionRole.UNSELECTED,
    subtitleOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val isSupported = item.isSupported
    val displayTitle = item.displayTitle.ifEmpty { item.title }
    val secondaryMetadata = subtitleOverride ?: item.secondaryMetadata.ifEmpty {
        item.displayArtist.ifBlank { item.artist.ifBlank { "Unknown Artist" } }
    }
    val rowBackground = when {
        isSelected -> palette.selectedRowBg
        isPlaying -> palette.playingRowBg
        else -> Color.Transparent
    }
    val borderColor = if (isPlaying && !isSelected) palette.accent.copy(alpha = 0.24f) else Color.Transparent

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .then(if (isSupported) Modifier else Modifier.alpha(0.42f))
            .drawBehind {
                if (rowBackground.alpha > 0f || borderColor.alpha > 0f) {
                    val outerPx = 16.dp.toPx()
                    val innerPx = 4.dp.toPx()
                    val (topR, bottomR) = when (selectionRole) {
                        ContiguousSelectionRole.TOP -> outerPx to innerPx
                        ContiguousSelectionRole.MIDDLE -> innerPx to innerPx
                        ContiguousSelectionRole.BOTTOM -> innerPx to outerPx
                        ContiguousSelectionRole.UNSELECTED,
                        ContiguousSelectionRole.SINGLE -> outerPx to outerPx
                    }
                    if (topR == bottomR) {
                        val cr = CornerRadius(topR, topR)
                        if (rowBackground.alpha > 0f) {
                            drawRoundRect(color = rowBackground, cornerRadius = cr)
                        }
                        if (borderColor.alpha > 0f) {
                            drawRoundRect(
                                color = borderColor,
                                cornerRadius = cr,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    } else {
                        val rr = RoundRect(
                            left = 0f,
                            top = 0f,
                            right = size.width,
                            bottom = size.height,
                            topLeftCornerRadius = CornerRadius(topR, topR),
                            topRightCornerRadius = CornerRadius(topR, topR),
                            bottomRightCornerRadius = CornerRadius(bottomR, bottomR),
                            bottomLeftCornerRadius = CornerRadius(bottomR, bottomR)
                        )
                        val outline = Outline.Rounded(rr)
                        if (rowBackground.alpha > 0f) {
                            drawOutline(outline = outline, color = rowBackground)
                        }
                        if (borderColor.alpha > 0f) {
                            drawOutline(
                                outline = outline,
                                color = borderColor,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }
                }
            }
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    if (isSupported) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                }
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) palette.accent else palette.subtleFill15
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    GlyphCheck(color = palette.onAccent, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
        }

        TrackAlbumThumbnail(
            filePath = item.filePath,
            isCurrentTrack = isPlaying,
            currentTrackArt = null,
            knownLastModified = item.dateModified,
            modifier = Modifier.size(50.dp),
            cornerRadius = 12.dp,
            containerColor = palette.thumbnailBg
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isPlaying) palette.nowPlayingThumbBg else palette.subtleFill08
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isPlaying) {
                    GlyphNowPlaying(color = palette.accent, modifier = Modifier.size(20.dp))
                } else {
                    GlyphMusicNote(
                        color = if (isSupported) palette.onSurfaceVariant else Color(0xFFFF5252),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayTitle,
                color = when {
                    isPlaying -> palette.accent
                    isSupported -> palette.onSurface
                    else -> palette.onSurfaceVariant
                },
                fontFamily = ModernSansFont,
                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = secondaryMetadata,
                color = if (isPlaying) palette.secondaryPlayingColor else palette.onSurfaceVariant,
                fontSize = 12.5.sp,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (inPlaylist && isSupported) {
            Spacer(modifier = Modifier.width(6.dp))
            GlyphPin(color = palette.accent, modifier = Modifier.size(13.dp))
        }

        if (!isSelectionMode) {
            Spacer(modifier = Modifier.width(2.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (isSupported) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onMenuClick()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                GlyphMoreVert(color = palette.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}
