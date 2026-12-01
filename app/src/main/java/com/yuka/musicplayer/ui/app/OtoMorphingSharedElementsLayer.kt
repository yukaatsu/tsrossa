package com.yuka.musicplayer.ui.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.views.player.NowPlayingLayoutMetrics
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import kotlin.math.roundToInt

/**
 * Warm-mounted shared-element flight layer mediating artwork and metadata transitions
 * between MiniPlayer and Now Playing hero layouts purely in draw/layer phases.
 */
@Composable
internal fun OtoMorphingSharedElementsLayer(
    track: TrackInfo,
    progressProvider: () -> Float,
    boundsHolder: MorphBoundsHolder,
    sheetWidthPx: Float,
    sheetHeightPx: Float,
    statusBarTopPx: Float,
    isLyricsVisible: Boolean = false,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val accent = LocalAccentColor.current
    val controlMetrics = remember { NowPlayingLayoutMetrics.controlMetrics() }
    val currentProgressProvider by rememberUpdatedState(progressProvider)
    val currentIsLyricsVisible by rememberUpdatedState(isLyricsVisible)

    val fallbackMiniSizePx = with(density) { 42.5.dp.toPx() }
    val fallbackMiniLeftPx = with(density) { 16.dp.toPx() }
    val fallbackMiniTopPx = with(density) { 10.75.dp.toPx() }
    val fallbackMiniCornerPx = with(density) { 10.dp.toPx() }
    val artClearancePx = with(density) { 12.dp.toPx() }

    val cachedCornerShapes = remember {
        Array(49) { bucket ->
            if (bucket == 0) RectangleShape else RoundedCornerShape((bucket * 2).dp)
        }
    }

    val trackPath = track.file.absolutePath
    val morphBitmap = remember(trackPath, track.coverArt) {
        AlbumArtThumbnailCache.getHeroCoverImageBitmap(trackPath)
            ?: AlbumArtThumbnailCache.getImageBitmap(trackPath)
            ?: track.coverArt?.asImageBitmap()
    }

    val defaultMini = remember(fallbackMiniLeftPx, fallbackMiniTopPx, fallbackMiniSizePx, fallbackMiniCornerPx) {
        MorphRect(fallbackMiniLeftPx, fallbackMiniTopPx, fallbackMiniSizePx, fallbackMiniCornerPx)
    }
    val defaultHero = remember(sheetWidthPx, sheetHeightPx, statusBarTopPx, density.density) {
        OtoSheetChoreography.estimateHeroBounds(
            sheetWidthPx = sheetWidthPx,
            sheetHeightPx = sheetHeightPx,
            statusBarTopPx = statusBarTopPx,
            density = density.density
        )
    }

    val defaultMiniMeta = remember(sheetWidthPx, fallbackMiniLeftPx, fallbackMiniSizePx, density.density) {
        val left = fallbackMiniLeftPx + fallbackMiniSizePx + with(density) { 10.dp.toPx() }
        val rightReserved = with(density) { 72.dp.toPx() }
        MorphMetaRect(
            left = left,
            top = with(density) { 13.dp.toPx() },
            width = (sheetWidthPx - left - rightReserved).coerceAtLeast(120f),
            height = with(density) { 38.dp.toPx() },
            titleFontSizeSp = 14.5f,
            artistFontSizeSp = 12f,
            centered = false
        )
    }

    val defaultHeroMeta = remember(sheetWidthPx, sheetHeightPx, defaultHero, controlMetrics, density.density) {
        val padPx = with(density) { 28.dp.toPx() }
        val infoReservedPx = with(density) { 44.dp.toPx() }
        val widthPx = (sheetWidthPx - padPx * 2f - infoReservedPx).coerceAtLeast(160f)
        val estimatedTop = (defaultHero.top + defaultHero.size + with(density) { 16.dp.toPx() })
            .coerceAtMost(sheetHeightPx * 0.58f)
        MorphMetaRect(
            left = padPx,
            top = estimatedTop,
            width = widthPx,
            height = with(density) { 48.dp.toPx() },
            titleFontSizeSp = controlMetrics.titleFontSizeSp,
            artistFontSizeSp = controlMetrics.artistFontSizeSp,
            centered = controlMetrics.centeredMetadata
        )
    }

    val heroTitleSp = controlMetrics.titleFontSizeSp.coerceAtLeast(14.5f)
    val heroArtistSp = controlMetrics.artistFontSizeSp.coerceAtLeast(12f)
    val artistMiniDisplay = track.artist
    val artistHeroDisplay = remember(track.artist, track.album) {
        if (track.album.isNotEmpty() && !track.album.equals("Unknown Album", ignoreCase = true)) {
            "${track.artist}  •  ${track.album}"
        } else {
            track.artist
        }
    }

    val baseHeroPx = defaultHero.size.roundToInt().coerceAtLeast(1)
    val titleColor = m3OnSurface()
    val artistColor = m3OnSurfaceVariant()
    val liveHeroMetaWidthPx = boundsHolder.heroMetaMeasuredWidthPx

    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            Box(modifier = Modifier.layoutId("morphArt")) {
                if (morphBitmap != null) {
                    Image(
                        bitmap = morphBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(m3SurfaceContainerLow()),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphMusicNote(color = accent.copy(alpha = 0.7f), modifier = Modifier.fillMaxSize(0.36f))
                    }
                }
            }

            val titleClipMod = Modifier
                .layoutId("morphTitle")
                .drawWithContent {
                    val p = currentProgressProvider().coerceIn(0f, 1f)
                    val miniMeta = boundsHolder.miniMetaRect ?: defaultMiniMeta
                    val heroMeta = boundsHolder.heroMetaRect ?: defaultHeroMeta
                    val metaFrame = OtoSheetChoreography.computeMorphMetaFrame(p = p, mini = miniMeta, hero = heroMeta)
                    val titleScale = (metaFrame.titleFontSizeSp / heroTitleSp).coerceIn(0.35f, 1.5f)
                    val clipRight = (metaFrame.width / titleScale).coerceAtLeast(1f)
                    clipRect(right = minOf(size.width, clipRight)) {
                        this@drawWithContent.drawContent()
                    }
                }

            Text(
                text = track.title,
                color = titleColor,
                fontSize = heroTitleSp.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = OtoDisplayFont,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = titleClipMod
            )

            val artistClipMod = Modifier.drawWithContent {
                val p = currentProgressProvider().coerceIn(0f, 1f)
                val miniMeta = boundsHolder.miniMetaRect ?: defaultMiniMeta
                val heroMeta = boundsHolder.heroMetaRect ?: defaultHeroMeta
                val metaFrame = OtoSheetChoreography.computeMorphMetaFrame(p = p, mini = miniMeta, hero = heroMeta)
                val artistScale = (metaFrame.artistFontSizeSp / heroArtistSp).coerceIn(0.35f, 1.5f)
                val clipRight = (metaFrame.width / artistScale).coerceAtLeast(1f)
                clipRect(right = minOf(size.width, clipRight)) {
                    this@drawWithContent.drawContent()
                }
            }

            Text(
                text = artistMiniDisplay,
                color = artistColor,
                fontSize = heroArtistSp.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = OtoBodyFont,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .layoutId("morphArtistMini")
                    .then(artistClipMod)
            )

            Text(
                text = artistHeroDisplay,
                color = artistColor,
                fontSize = heroArtistSp.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = OtoBodyFont,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .layoutId("morphArtistHero")
                    .then(artistClipMod)
            )
        }
    ) { measurables, constraints ->
        val effectiveHeroMeta = boundsHolder.heroMetaRect ?: defaultHeroMeta
        val measuredHeroWidth = if (liveHeroMetaWidthPx > 1) {
            liveHeroMetaWidthPx.toFloat()
        } else {
            effectiveHeroMeta.width
        }

        val safeArtPx = baseHeroPx.coerceIn(1, constraints.maxWidth.coerceAtLeast(1))
        val artPlaceable = measurables.firstOrNull { it.layoutId == "morphArt" }
            ?.measure(Constraints.fixed(width = safeArtPx, height = safeArtPx))

        val maxMetaW = measuredHeroWidth.roundToInt().coerceIn(1, constraints.maxWidth.coerceAtLeast(1))
        val titlePlaceable = measurables.firstOrNull { it.layoutId == "morphTitle" }
            ?.measure(Constraints(maxWidth = maxMetaW))
        val artistMiniPlaceable = measurables.firstOrNull { it.layoutId == "morphArtistMini" }
            ?.measure(Constraints(maxWidth = maxMetaW))
        val artistHeroPlaceable = measurables.firstOrNull { it.layoutId == "morphArtistHero" }
            ?.measure(Constraints(maxWidth = maxMetaW))

        layout(constraints.maxWidth, constraints.maxHeight) {
            artPlaceable?.placeWithLayer(0, 0) {
                if (currentIsLyricsVisible) {
                    alpha = 0f
                    return@placeWithLayer
                }
                val p = currentProgressProvider().coerceIn(0f, 1f)
                val mini = boundsHolder.miniRect ?: defaultMini
                val hero = boundsHolder.heroRect ?: defaultHero
                val frame = OtoSheetChoreography.computeMorphArtworkFrame(p = p, mini = mini, hero = hero)
                if (!frame.visible) {
                    alpha = 0f
                } else {
                    val currentVisualSizePx = (hero.size * frame.scale).coerceAtLeast(1f)
                    val layerScale = (currentVisualSizePx / safeArtPx.toFloat()).coerceIn(0.05f, 3f)
                    alpha = 1f
                    translationX = frame.centerX - safeArtPx * 0.5f
                    translationY = frame.centerY - safeArtPx * 0.5f
                    scaleX = layerScale
                    scaleY = layerScale
                    val targetVisualCornerPx = mini.cornerRadiusPx + (hero.cornerRadiusPx - mini.cornerRadiusPx) * p
                    val cornerDp = (targetVisualCornerPx / layerScale) / density.density
                    val bucket = (cornerDp / 2f).roundToInt().coerceIn(0, 48)
                    shape = cachedCornerShapes[bucket]
                    clip = bucket > 0
                }
            }

            titlePlaceable?.placeWithLayer(0, 0) {
                val p = currentProgressProvider().coerceIn(0f, 1f)
                val mini = boundsHolder.miniRect ?: defaultMini
                val hero = boundsHolder.heroRect ?: defaultHero
                val artFrame = OtoSheetChoreography.computeMorphArtworkFrame(p = p, mini = mini, hero = hero)
                val miniMeta = boundsHolder.miniMetaRect ?: defaultMiniMeta
                val heroMeta = boundsHolder.heroMetaRect ?: defaultHeroMeta
                val metaFrame = OtoSheetChoreography.computeMorphMetaFrame(p = p, mini = miniMeta, hero = heroMeta)
                if (!metaFrame.visible) {
                    alpha = 0f
                } else {
                    val safeTop = OtoSheetChoreography.computeCollisionSafeMorphMetaTop(
                        p = p,
                        miniMeta = miniMeta,
                        heroMeta = heroMeta,
                        artFrame = artFrame,
                        heroArtSizePx = hero.size,
                        clearancePx = artClearancePx
                    )
                    val titleScale = (metaFrame.titleFontSizeSp / heroTitleSp).coerceIn(0.35f, 1.5f)
                    val startX = miniMeta.left
                    val endX = if (heroMeta.centered) {
                        heroMeta.left + ((heroMeta.width - titlePlaceable.width) * 0.5f).coerceAtLeast(0f)
                    } else {
                        heroMeta.left
                    }
                    alpha = 1f
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = titleScale
                    scaleY = titleScale
                    translationX = startX + (endX - startX) * p
                    translationY = safeTop
                }
            }

            artistMiniPlaceable?.placeWithLayer(0, 0) {
                val p = currentProgressProvider().coerceIn(0f, 1f)
                val mini = boundsHolder.miniRect ?: defaultMini
                val hero = boundsHolder.heroRect ?: defaultHero
                val artFrame = OtoSheetChoreography.computeMorphArtworkFrame(p = p, mini = mini, hero = hero)
                val miniMeta = boundsHolder.miniMetaRect ?: defaultMiniMeta
                val heroMeta = boundsHolder.heroMetaRect ?: defaultHeroMeta
                val metaFrame = OtoSheetChoreography.computeMorphMetaFrame(p = p, mini = miniMeta, hero = heroMeta)
                val fadeOut = 1f - OtoSheetChoreography.remapClamped(p, 0.16f, 0.42f, 0f, 1f)
                if (!metaFrame.visible || fadeOut <= 0.001f) {
                    alpha = 0f
                } else {
                    val safeTop = OtoSheetChoreography.computeCollisionSafeMorphMetaTop(
                        p = p,
                        miniMeta = miniMeta,
                        heroMeta = heroMeta,
                        artFrame = artFrame,
                        heroArtSizePx = hero.size,
                        clearancePx = artClearancePx
                    )
                    val titleScale = (metaFrame.titleFontSizeSp / heroTitleSp).coerceIn(0.35f, 1.5f)
                    val artistScale = (metaFrame.artistFontSizeSp / heroArtistSp).coerceIn(0.35f, 1.5f)
                    val titleVisualH = (titlePlaceable?.height ?: 0) * titleScale
                    val startX = miniMeta.left
                    val endX = if (heroMeta.centered) {
                        heroMeta.left + ((heroMeta.width - artistMiniPlaceable.width) * 0.5f).coerceAtLeast(0f)
                    } else {
                        heroMeta.left
                    }
                    alpha = (0.78f + 0.22f * p) * fadeOut
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = artistScale
                    scaleY = artistScale
                    translationX = startX + (endX - startX) * p
                    translationY = safeTop + titleVisualH + (1f + 3f * p) * density.density
                }
            }

            artistHeroPlaceable?.placeWithLayer(0, 0) {
                val p = currentProgressProvider().coerceIn(0f, 1f)
                val mini = boundsHolder.miniRect ?: defaultMini
                val hero = boundsHolder.heroRect ?: defaultHero
                val artFrame = OtoSheetChoreography.computeMorphArtworkFrame(p = p, mini = mini, hero = hero)
                val miniMeta = boundsHolder.miniMetaRect ?: defaultMiniMeta
                val heroMeta = boundsHolder.heroMetaRect ?: defaultHeroMeta
                val metaFrame = OtoSheetChoreography.computeMorphMetaFrame(p = p, mini = miniMeta, hero = heroMeta)
                val fadeIn = OtoSheetChoreography.remapClamped(p, 0.16f, 0.48f, 0f, 1f)
                if (!metaFrame.visible || fadeIn <= 0.001f) {
                    alpha = 0f
                } else {
                    val safeTop = OtoSheetChoreography.computeCollisionSafeMorphMetaTop(
                        p = p,
                        miniMeta = miniMeta,
                        heroMeta = heroMeta,
                        artFrame = artFrame,
                        heroArtSizePx = hero.size,
                        clearancePx = artClearancePx
                    )
                    val titleScale = (metaFrame.titleFontSizeSp / heroTitleSp).coerceIn(0.35f, 1.5f)
                    val artistScale = (metaFrame.artistFontSizeSp / heroArtistSp).coerceIn(0.35f, 1.5f)
                    val titleVisualH = (titlePlaceable?.height ?: 0) * titleScale
                    val startX = miniMeta.left
                    val endX = if (heroMeta.centered) {
                        heroMeta.left + ((heroMeta.width - artistHeroPlaceable.width) * 0.5f).coerceAtLeast(0f)
                    } else {
                        heroMeta.left
                    }
                    alpha = (0.78f + 0.22f * p) * fadeIn
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = artistScale
                    scaleY = artistScale
                    translationX = startX + (endX - startX) * p
                    translationY = safeTop + titleVisualH + (1f + 3f * p) * density.density
                }
            }
        }
    }
}
