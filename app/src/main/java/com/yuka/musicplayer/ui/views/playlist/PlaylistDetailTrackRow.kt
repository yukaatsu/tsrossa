package com.yuka.musicplayer.ui.views.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.yuka.musicplayer.ui.components.handleTrackRowPress
import com.yuka.musicplayer.ui.components.rememberTrackRowPressDepthState
import com.yuka.musicplayer.ui.components.trackRowPressDepthLayer
import com.yuka.musicplayer.ui.components.glyphs.GlyphCheck
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.components.glyphs.GlyphMoreVert
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.glyphs.GlyphNowPlaying
import com.yuka.musicplayer.ui.components.TrackAlbumThumbnail
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.ui.views.library.ContiguousSelectionRole

private val PlaylistRowPlatformTextStyle = PlatformTextStyle(includeFontPadding = false)

@Immutable
internal data class PlaylistTrackRowPalette(
    val accent: Color,
    val onAccent: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val selectedRowBg: Color,
    val playingRowBg: Color,
    val playingThumbBg: Color,
    val playingSubColor: Color,
    val idleThumbBg: Color,
    val subtleFill15: Color,
    val titlePlayingStyle: TextStyle,
    val titleNormalStyle: TextStyle,
    val subtitlePlayingStyle: TextStyle,
    val subtitleNormalStyle: TextStyle
)

@Composable
internal fun rememberPlaylistTrackRowPalette(): PlaylistTrackRowPalette {
    val accent = LocalAccentColor.current
    val onAccent = resolveOnAccentColor(accent)
    val onSurface = m3OnSurface()
    val onSurfaceVariant = m3OnSurfaceVariant()
    val idleThumbBg = m3SubtleFill(alpha = 0.08f)
    val subtleFill15 = m3SubtleFill(alpha = 0.15f)
    return remember(accent, onAccent, onSurface, onSurfaceVariant, idleThumbBg, subtleFill15) {
        val playingSubColor = accent.copy(alpha = 0.85f)
        PlaylistTrackRowPalette(
            accent = accent,
            onAccent = onAccent,
            onSurface = onSurface,
            onSurfaceVariant = onSurfaceVariant,
            selectedRowBg = accent.copy(alpha = 0.18f),
            playingRowBg = accent.copy(alpha = 0.13f),
            playingThumbBg = accent.copy(alpha = 0.22f),
            playingSubColor = playingSubColor,
            idleThumbBg = idleThumbBg,
            subtleFill15 = subtleFill15,
            titlePlayingStyle = TextStyle(
                color = accent,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                platformStyle = PlaylistRowPlatformTextStyle
            ),
            titleNormalStyle = TextStyle(
                color = onSurface,
                fontFamily = ModernSansFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                platformStyle = PlaylistRowPlatformTextStyle
            ),
            subtitlePlayingStyle = TextStyle(
                color = playingSubColor,
                fontSize = 12.5.sp,
                fontFamily = ModernSansFont,
                platformStyle = PlaylistRowPlatformTextStyle
            ),
            subtitleNormalStyle = TextStyle(
                color = onSurfaceVariant,
                fontSize = 12.5.sp,
                fontFamily = ModernSansFont,
                platformStyle = PlaylistRowPlatformTextStyle
            )
        )
    }
}

@Composable
internal fun PlaylistDetailTrackRow(
    path: String,
    knownLastModified: Long,
    title: String,
    subtitle: String,
    isPlaying: Boolean,
    palette: PlaylistTrackRowPalette,
    onRowClick: () -> Unit,
    onRowLongClick: () -> Unit,
    onRemoveClick: () -> Unit,
    onMenuClick: () -> Unit,
    isSelected: Boolean = false,
    isSelectionMode: Boolean = false,
    selectionModeProgress: Float = if (isSelectionMode) 1f else 0f,
    selectionRole: ContiguousSelectionRole = ContiguousSelectionRole.UNSELECTED,
    modifier: Modifier = Modifier
) {
    val currentOnRowClick by rememberUpdatedState(onRowClick)
    val currentOnRowLongClick by rememberUpdatedState(onRowLongClick)
    val currentOnRemoveClick by rememberUpdatedState(onRemoveClick)
    val currentOnMenuClick by rememberUpdatedState(onMenuClick)
    val currentIsSelectionMode by rememberUpdatedState(isSelectionMode)
    val effectiveSelProgress = selectionModeProgress.coerceIn(0f, 1f)
    val rowBg = when {
        isSelected -> palette.selectedRowBg.copy(alpha = palette.selectedRowBg.alpha * effectiveSelProgress)
        isPlaying -> palette.playingRowBg
        else -> Color.Transparent
    }
    val borderColor = if (isPlaying && (!isSelected || effectiveSelProgress < 0.05f)) {
        palette.accent.copy(alpha = 0.24f)
    } else Color.Transparent
    val pressScope = rememberCoroutineScope()
    val pressDepth = rememberTrackRowPressDepthState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .trackRowPressDepthLayer(pressDepth)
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
                        if (rowBg.alpha > 0.001f) {
                            drawRoundRect(color = rowBg, cornerRadius = cr)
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
                        if (rowBg.alpha > 0.001f) {
                            drawOutline(outline = outline, color = rowBg)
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
                        handleTrackRowPress(pressScope, pressDepth, true) {
                            tryAwaitRelease()
                        }
                    },
                    onTap = { currentOnRowClick() },
                    onLongPress = if (isSelectionMode) null else { { currentOnRowLongClick() } }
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
            filePath = path,
            isCurrentTrack = isPlaying,
            knownLastModified = knownLastModified,
            modifier = Modifier.size(50.dp),
            cornerRadius = 12.dp,
            containerColor = if (isPlaying) palette.playingThumbBg else palette.idleThumbBg
        ) {
            if (isPlaying) {
                GlyphNowPlaying(color = palette.accent, modifier = Modifier.size(20.dp))
            } else {
                GlyphMusicNote(color = palette.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            BasicText(
                text = title,
                style = if (isPlaying) palette.titlePlayingStyle else palette.titleNormalStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            BasicText(
                text = subtitle,
                style = if (isPlaying) palette.subtitlePlayingStyle else palette.subtitleNormalStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (effectiveSelProgress < 0.999f) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .graphicsLayer { alpha = (1f - effectiveSelProgress).coerceIn(0f, 1f) }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (!currentIsSelectionMode) currentOnRemoveClick()
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                GlyphClose(color = palette.onSurfaceVariant, modifier = Modifier.size(14.dp))
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer { alpha = (1f - effectiveSelProgress).coerceIn(0f, 1f) }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = {
                                if (!currentIsSelectionMode) currentOnMenuClick()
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
