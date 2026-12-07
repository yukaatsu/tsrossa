package com.yuka.musicplayer.ui.views.playlist

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.Playlist
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.AlbumArtCollage
import com.yuka.musicplayer.ui.components.glyphs.GlyphArrowBack
import com.yuka.musicplayer.ui.components.glyphs.GlyphDelete
import com.yuka.musicplayer.ui.components.glyphs.GlyphEdit
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlaylists
import com.yuka.musicplayer.ui.components.glyphs.GlyphQueue
import com.yuka.musicplayer.ui.components.glyphs.GlyphRepeat
import com.yuka.musicplayer.ui.components.glyphs.GlyphRepeatOne
import com.yuka.musicplayer.ui.components.glyphs.GlyphShuffle
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor
import com.yuka.musicplayer.ui.views.resolveAdaptiveTintColor
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import com.yuka.musicplayer.util.WallpaperBlurHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val DetailControlPillShape = RoundedCornerShape(20.dp)
private val HeroBannerShape = RoundedCornerShape(22.dp)
private val HeroCollageTileShape = RoundedCornerShape(14.dp)

@Composable
internal fun PlaylistDetailTopBar(
    hasTracks: Boolean,
    accent: Color,
    collapseFractionProvider: () -> Float = { 0f },
    onBackClick: () -> Unit,
    onPlaySequential: () -> Unit = {},
    onPlayShuffled: () -> Unit = {},
    onClearClick: () -> Unit,
    onRenameClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val onAccent = resolveOnAccentColor(accent)
    val isCompactScreen = LocalConfiguration.current.screenWidthDp < 390
    val isCollapsedCompact by remember(isCompactScreen) {
        derivedStateOf { isCompactScreen && collapseFractionProvider() > 0.65f }
    }
    val showCompactPlayActions by remember {
        derivedStateOf { collapseFractionProvider() > 0.50f && hasTracks }
    }
    val isScrolledEnoughForIconClear by remember {
        derivedStateOf { collapseFractionProvider() > 0.45f }
    }

    val solidPillBg = m3SurfaceContainerHigh().copy(alpha = 0.96f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TactileBox(
            onClick = onBackClick,
            pressedScale = 0.94f,
            contentPadding = PaddingValues(horizontal = if (isCollapsedCompact) 11.dp else 14.dp),
            modifier = Modifier
                .height(36.dp)
                .clip(DetailControlPillShape)
                .background(solidPillBg)
                .border(1.dp, m3SubtleFill(alpha = 0.14f), DetailControlPillShape)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphArrowBack(color = accent, modifier = Modifier.size(14.dp))
                if (!isCollapsedCompact) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Playlists",
                        color = m3OnSurface(),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = ModernSansFont,
                        maxLines = 1
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasTracks) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.graphicsLayer {
                        val cf = collapseFractionProvider().coerceIn(0f, 1f)
                        val compactAlpha = ((cf - 0.55f) / 0.45f).coerceIn(0f, 1f)
                        alpha = compactAlpha
                        val scale = 0.85f + 0.15f * compactAlpha
                        scaleX = scale
                        scaleY = scale
                        translationY = (1f - compactAlpha) * 8.dp.toPx()
                    }
                ) {
                    TactileBox(
                        onClick = {
                            if (showCompactPlayActions) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPlaySequential()
                            }
                        },
                        enabled = showCompactPlayActions,
                        pressedScale = 0.92f,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(DetailControlPillShape)
                            .background(accent)
                    ) {
                        GlyphPlay(color = onAccent, modifier = Modifier.size(15.dp), filled = true)
                    }

                    TactileBox(
                        onClick = {
                            if (showCompactPlayActions) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPlayShuffled()
                            }
                        },
                        enabled = showCompactPlayActions,
                        pressedScale = 0.92f,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(DetailControlPillShape)
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.30f), DetailControlPillShape)
                    ) {
                        GlyphShuffle(color = accent, modifier = Modifier.size(15.dp))
                    }
                }

                TactileBox(
                    onClick = onClearClick,
                    pressedScale = 0.92f,
                    contentPadding = PaddingValues(horizontal = if (isScrolledEnoughForIconClear) 10.dp else 12.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .clip(DetailControlPillShape)
                        .background(solidPillBg)
                        .border(1.dp, m3SubtleFill(alpha = 0.14f), DetailControlPillShape)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlyphDelete(color = Color(0xFFFF5252), modifier = Modifier.size(14.dp))
                        if (!isScrolledEnoughForIconClear) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Clear",
                                color = m3OnSurface(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = ModernSansFont,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            TactileBox(
                onClick = onRenameClick,
                pressedScale = 0.92f,
                contentPadding = PaddingValues(horizontal = if (isCollapsedCompact) 10.dp else 12.dp),
                modifier = Modifier
                    .height(36.dp)
                    .clip(DetailControlPillShape)
                    .background(solidPillBg)
                    .border(1.dp, m3SubtleFill(alpha = 0.14f), DetailControlPillShape)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphEdit(color = accent, modifier = Modifier.size(14.dp))
                    if (!isCollapsedCompact) {
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Rename",
                            color = m3OnSurface(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = ModernSansFont,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PlaylistHeroHeader(
    playlist: Playlist,
    trackCount: Int,
    currentTrack: TrackInfo?,
    repeatMode: RepeatMode,
    priorityQueueSize: Int,
    accent: Color,
    onAccent: Color,
    scannedItemsMap: Map<String, ScannedMusicItem> = emptyMap(),
    scrollPxProvider: () -> Float = { 0f },
    collapseFractionProvider: () -> Float = { 0f },
    onPlaySequential: () -> Unit,
    onPlayShuffled: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current
    val previewPaths = remember(playlist.trackPaths) { playlist.trackPaths.take(4) }
    val collagePaths = remember(playlist.trackPaths, scannedItemsMap) {
        val seenAlbums = HashSet<String>()
        buildList {
            for (path in playlist.trackPaths) {
                if (AlbumArtThumbnailCache.isKnownMissingArt(path)) continue
                val albumKey = scannedItemsMap[path]?.album?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                if (albumKey == null || seenAlbums.add(albumKey)) {
                    add(path)
                }
                if (size >= 4) break
            }
            if (isEmpty() && playlist.trackPaths.isNotEmpty()) {
                addAll(playlist.trackPaths.take(4))
            }
        }
    }
    var blurredCollageBitmap by remember(playlist.id, collagePaths) {
        mutableStateOf<ImageBitmap?>(null)
    }

    LaunchedEffect(playlist.id, collagePaths) {
        if (collagePaths.isEmpty()) {
            blurredCollageBitmap = null
            return@LaunchedEffect
        }
        val built = withContext(Dispatchers.IO) {
            val bitmaps = collagePaths.mapNotNull { path ->
                val lastMod = scannedItemsMap[path]?.dateModified ?: 0L
                AlbumArtThumbnailCache.get(path)
                    ?: AlbumArtThumbnailCache.loadThumbnail(path, targetSizePx = 96, knownLastModified = lastMod)
            }
            WallpaperBlurHelper.createBlurredCollageBackdrop(bitmaps)?.asImageBitmap()
        }
        blurredCollageBitmap = built
    }

    val adaptiveTint = resolveAdaptiveTintColor(accent, isDark)
    val baseTintSurface = lerp(m3SurfaceBase().copy(alpha = 1f), adaptiveTint, if (isDark) 0.28f else 0.22f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = (1f - collapseFractionProvider()).coerceIn(0f, 1f)
                }
                .clip(HeroBannerShape)
                .border(1.dp, m3GlassBorder(), HeroBannerShape)
        ) {
            if (blurredCollageBitmap != null) {
                Image(
                    bitmap = blurredCollageBitmap!!,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Medium,
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer {
                            scaleX = 1.15f
                            scaleY = 1.15f
                            translationY = scrollPxProvider() * 0.35f
                        }
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = if (isDark) {
                                    listOf(
                                        baseTintSurface.copy(alpha = 0.56f),
                                        lerp(Color(0xFF0A0A10), adaptiveTint, 0.32f).copy(alpha = 0.74f)
                                    )
                                } else {
                                    listOf(
                                        baseTintSurface.copy(alpha = 0.62f),
                                        lerp(Color.White, adaptiveTint, 0.24f).copy(alpha = 0.78f)
                                    )
                                }
                            )
                        )
                )
            } else {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    adaptiveTint.copy(alpha = if (isDark) 0.32f else 0.26f),
                                    m3SurfaceContainerHigh()
                                )
                            )
                        )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtCollage(
                    coverPaths = previewPaths,
                    accent = accent,
                    modifier = Modifier.size(84.dp),
                    shape = HeroCollageTileShape,
                    singleCoverCornerRadius = 14.dp,
                    currentTrackFilePath = currentTrack?.file?.absolutePath,
                    containerColor = m3SurfaceContainerHigh(),
                    emptyContent = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GlyphPlaylists(color = accent, modifier = Modifier.size(34.dp))
                        }
                    },
                    singleFallbackContent = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GlyphPlaylists(color = accent, modifier = Modifier.size(32.dp))
                        }
                    },
                    quarterFallbackContent = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GlyphMusicNote(color = accent.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                        }
                    }
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        color = m3OnSurface(),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = OtoDisplayFont,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$trackCount ${if (trackCount == 1) "song" else "songs"}",
                        color = m3OnSurfaceVariant(),
                        fontSize = 12.5.sp,
                        fontFamily = ModernSansFont
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OtoTonalButton(
                text = "",
                contentDescription = "Play",
                onClick = {
                    if (trackCount > 0) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPlaySequential()
                    }
                },
                filled = true,
                enabled = trackCount > 0,
                height = 48.dp,
                cornerRadius = 24.dp,
                leadingIcon = { GlyphPlay(color = onAccent, modifier = Modifier.size(19.dp), filled = true) },
                modifier = Modifier.weight(1f)
            )

            OtoTonalButton(
                text = "",
                contentDescription = "Shuffle",
                onClick = {
                    if (trackCount > 0) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onPlayShuffled()
                    }
                },
                filled = false,
                enabled = trackCount > 0,
                height = 48.dp,
                cornerRadius = 24.dp,
                leadingIcon = { GlyphShuffle(color = accent, modifier = Modifier.size(19.dp)) },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isRepActive = repeatMode != RepeatMode.OFF
            TactileBox(
                onClick = onCycleRepeat,
                pressedScale = 0.94f,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(DetailControlPillShape)
                    .background(if (isRepActive) accent.copy(alpha = 0.16f) else m3SurfaceContainerLow())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (repeatMode == RepeatMode.ONE) {
                        GlyphRepeatOne(color = accent, modifier = Modifier.size(14.dp))
                    } else {
                        GlyphRepeat(color = if (isRepActive) accent else m3OnSurfaceVariant(), modifier = Modifier.size(14.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    val repText = when (repeatMode) {
                        RepeatMode.OFF -> "Repeat"
                        RepeatMode.ALL -> "Repeat All"
                        RepeatMode.ONE -> "Repeat One"
                    }
                    Text(
                        text = repText,
                        color = if (isRepActive) accent else m3OnSurfaceVariant(),
                        fontSize = 11.5.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            TactileBox(
                onClick = onOpenQueue,
                pressedScale = 0.94f,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(DetailControlPillShape)
                    .background(if (priorityQueueSize > 0) accent.copy(alpha = 0.16f) else m3SurfaceContainerLow())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphQueue(color = if (priorityQueueSize > 0) accent else m3OnSurfaceVariant(), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Queue ($priorityQueueSize)",
                        color = if (priorityQueueSize > 0) accent else m3OnSurfaceVariant(),
                        fontSize = 11.5.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}
