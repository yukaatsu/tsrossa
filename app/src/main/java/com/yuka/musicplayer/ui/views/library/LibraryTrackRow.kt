package com.yuka.musicplayer.ui.views.library

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.components.glyphs.*
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail

private val TrackRowPlatformTextStyle = PlatformTextStyle(includeFontPadding = false)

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
    val thumbnailBg: Color,
    val titlePlayingStyle: TextStyle,
    val titleNormalStyle: TextStyle,
    val titleUnsupportedStyle: TextStyle,
    val subtitlePlayingStyle: TextStyle,
    val subtitleNormalStyle: TextStyle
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
        val secondaryPlayingColor = accent.copy(alpha = 0.85f)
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
            secondaryPlayingColor = secondaryPlayingColor,
            thumbnailBg = thumbnailBg,
            titlePlayingStyle = TextStyle(
                color = accent,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                platformStyle = TrackRowPlatformTextStyle
            ),
            titleNormalStyle = TextStyle(
                color = onSurface,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                platformStyle = TrackRowPlatformTextStyle
            ),
            titleUnsupportedStyle = TextStyle(
                color = onSurfaceVariant,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                platformStyle = TrackRowPlatformTextStyle
            ),
            subtitlePlayingStyle = TextStyle(
                color = secondaryPlayingColor,
                fontSize = 12.5.sp,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.Normal,
                platformStyle = TrackRowPlatformTextStyle
            ),
            subtitleNormalStyle = TextStyle(
                color = onSurfaceVariant,
                fontSize = 12.5.sp,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.Normal,
                platformStyle = TrackRowPlatformTextStyle
            )
        )
    }
}

/**
 * 100% Skippable track row for Compose 1.5.3 (no unstable Shape, HapticFeedback, or Modifier.composed clickables),
 * drawing active/selected highlights via drawWithCache and thumbnail corners via BitmapShader.
 */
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
    selectionModeProgress: Float = if (isSelectionMode) 1f else 0f,
    modifier: Modifier = Modifier
) {
    val isSupported = item.isSupported
    val displayTitle = item.displayTitle.ifEmpty { item.title }
    val secondaryMetadata = subtitleOverride ?: item.secondaryMetadata.ifEmpty {
        item.displayArtist.ifBlank { item.artist.ifBlank { "Unknown Artist" } }
    }
    val effectiveSelProgress = selectionModeProgress.coerceIn(0f, 1f)
    val rowBackground = when {
        isSelected -> palette.selectedRowBg.copy(alpha = palette.selectedRowBg.alpha * effectiveSelProgress)
        isPlaying -> palette.playingRowBg
        else -> Color.Transparent
    }
    val borderColor = if (isPlaying && (!isSelected || effectiveSelProgress < 0.05f)) {
        palette.accent.copy(alpha = 0.24f)
    } else Color.Transparent
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentOnMenuClick by rememberUpdatedState(onMenuClick)
    val currentIsSupported by rememberUpdatedState(isSupported)
    val currentIsSelectionMode by rememberUpdatedState(isSelectionMode)
    val pressScope = rememberCoroutineScope()
    val pressDepth = rememberTrackRowPressDepthState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .trackRowPressDepthLayer(
                depth = pressDepth,
                baseAlpha = if (isSupported) 1f else 0.42f
            )
            .drawWithCache {
                val outerPx = 16.dp.toPx()
                val innerPx = 4.dp.toPx()
                val topInset = if (isSelected && (selectionRole == ContiguousSelectionRole.MIDDLE || selectionRole == ContiguousSelectionRole.BOTTOM)) 1.dp.toPx() else 0f
                val bottomInset = if (isSelected && (selectionRole == ContiguousSelectionRole.TOP || selectionRole == ContiguousSelectionRole.MIDDLE)) 1.dp.toPx() else 0f
                val topR: Float
                val bottomR: Float
                when (selectionRole) {
                    ContiguousSelectionRole.TOP -> {
                        topR = outerPx
                        bottomR = innerPx
                    }
                    ContiguousSelectionRole.MIDDLE -> {
                        topR = innerPx
                        bottomR = innerPx
                    }
                    ContiguousSelectionRole.BOTTOM -> {
                        topR = innerPx
                        bottomR = outerPx
                    }
                    ContiguousSelectionRole.UNSELECTED,
                    ContiguousSelectionRole.SINGLE -> {
                        topR = outerPx
                        bottomR = outerPx
                    }
                }
                val pressCornerRadius = CornerRadius(outerPx, outerPx)
                val borderStroke = if (borderColor.alpha > 0f) Stroke(width = 1.dp.toPx()) else null
                if (topR == bottomR && topInset == 0f && bottomInset == 0f) {
                    val cr = CornerRadius(topR, topR)
                    onDrawBehind {
                        if (rowBackground.alpha > 0.001f) {
                            drawRoundRect(color = rowBackground, cornerRadius = cr)
                        }
                        if (borderStroke != null) {
                            drawRoundRect(
                                color = borderColor,
                                cornerRadius = cr,
                                style = borderStroke
                            )
                        }
                        val pressP = pressDepth.value
                        if (pressP > 0.001f) {
                            drawRoundRect(
                                color = palette.accent.copy(alpha = 0.08f * pressP),
                                cornerRadius = pressCornerRadius
                            )
                        }
                    }
                } else {
                    val rr = RoundRect(
                        left = 0f,
                        top = topInset,
                        right = size.width,
                        bottom = (size.height - bottomInset).coerceAtLeast(topInset + 1f),
                        topLeftCornerRadius = CornerRadius(topR, topR),
                        topRightCornerRadius = CornerRadius(topR, topR),
                        bottomRightCornerRadius = CornerRadius(bottomR, bottomR),
                        bottomLeftCornerRadius = CornerRadius(bottomR, bottomR)
                    )
                    val outline = Outline.Rounded(rr)
                    onDrawBehind {
                        if (rowBackground.alpha > 0.001f) {
                            drawOutline(outline = outline, color = rowBackground)
                        }
                        if (borderStroke != null) {
                            drawOutline(
                                outline = outline,
                                color = borderColor,
                                style = borderStroke
                            )
                        }
                        val pressP = pressDepth.value
                        if (pressP > 0.001f) {
                            drawRoundRect(
                                color = palette.accent.copy(alpha = 0.08f * pressP),
                                cornerRadius = pressCornerRadius
                            )
                        }
                    }
                }
            }
            .pointerInput(isSelectionMode) {
                detectTapGestures(
                    onPress = {
                        handleTrackRowPress(pressScope, pressDepth, currentIsSupported) {
                            tryAwaitRelease()
                        }
                    },
                    onTap = { currentOnClick() },
                    onLongPress = if (isSelectionMode) {
                        null
                    } else {
                        {
                            if (currentIsSupported) {
                                currentOnLongClick()
                            }
                        }
                    }
                )
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (effectiveSelProgress > 0.001f) {
            Box(
                modifier = Modifier
                    .width(36.dp * effectiveSelProgress)
                    .graphicsLayer {
                        alpha = effectiveSelProgress
                        val s = 0.7f + 0.3f * effectiveSelProgress
                        scaleX = s
                        scaleY = s
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(
                            color = if (isSelected) palette.accent else palette.subtleFill15,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        GlyphCheck(color = palette.onAccent, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        TrackAlbumThumbnail(
            filePath = item.filePath,
            isCurrentTrack = isPlaying,
            knownLastModified = item.dateModified,
            modifier = Modifier.size(50.dp),
            cornerRadius = 12.dp,
            containerColor = if (isPlaying) palette.nowPlayingThumbBg else palette.subtleFill08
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

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            BasicText(
                text = displayTitle,
                style = when {
                    isPlaying -> palette.titlePlayingStyle
                    isSupported -> palette.titleNormalStyle
                    else -> palette.titleUnsupportedStyle
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            BasicText(
                text = secondaryMetadata,
                style = if (isPlaying) palette.subtitlePlayingStyle else palette.subtitleNormalStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (inPlaylist && isSupported) {
            GlyphPin(
                color = palette.accent,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(13.dp)
            )
        }

        if (effectiveSelProgress < 0.999f) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .graphicsLayer { alpha = (1f - effectiveSelProgress).coerceIn(0f, 1f) }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (currentIsSupported && !currentIsSelectionMode) {
                                    currentOnMenuClick()
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                GlyphMoreVert(color = palette.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}
