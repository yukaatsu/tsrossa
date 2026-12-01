package com.yuka.musicplayer.ui.components

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@Composable
fun TrackAlbumThumbnail(
    filePath: String,
    isCurrentTrack: Boolean,
    knownLastModified: Long = 0L,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    containerColor: Color = m3SurfaceContainerLow(),
    highResCard: Boolean = false,
    fallback: @Composable () -> Unit
) {
    val batchCoordinator = if (highResCard) null else LocalListThumbnailCoordinator.current
    val initialCached = remember(filePath, highResCard) {
        if (highResCard) AlbumArtThumbnailCache.getCardImageBitmap(filePath)
        else AlbumArtThumbnailCache.getImageBitmap(filePath)
    }

    val activeImg: ImageBitmap?
    if (batchCoordinator != null) {
        val missingAtCompose = initialCached == null &&
            filePath.isNotEmpty() &&
            !AlbumArtThumbnailCache.isKnownMissingArt(filePath)
        val batchRevision = if (missingAtCompose) batchCoordinator.revision.intValue else 0
        activeImg = remember(filePath, batchRevision) {
            initialCached ?: AlbumArtThumbnailCache.getImageBitmap(filePath)
        }
        if (activeImg == null && filePath.isNotEmpty() && !AlbumArtThumbnailCache.isKnownMissingArt(filePath)) {
            batchCoordinator.registerMissing(filePath, knownLastModified)
        }
    } else {
        var loadedImg by remember(filePath, highResCard) { mutableStateOf(initialCached) }
        val scrollStateFlow = LocalListScrollStateFlow.current
        if (loadedImg == null && filePath.isNotEmpty() && !AlbumArtThumbnailCache.isKnownMissingArt(filePath)) {
            LaunchedEffect(filePath, highResCard) {
                if (!scrollStateFlow.value) {
                    delay(16)
                }
                while (scrollStateFlow.value) {
                    scrollStateFlow.first { !it }
                    delay(24)
                }
                val bmp = if (highResCard) {
                    AlbumArtThumbnailCache.loadCardThumbnail(
                        filePath = filePath,
                        targetSizePx = 288,
                        knownLastModified = knownLastModified
                    )
                } else {
                    AlbumArtThumbnailCache.loadThumbnail(
                        filePath = filePath,
                        targetSizePx = 96,
                        knownLastModified = knownLastModified
                    )
                }
                if (bmp != null) {
                    while (scrollStateFlow.value) {
                        scrollStateFlow.first { !it }
                        delay(16)
                    }
                    loadedImg = if (highResCard) {
                        AlbumArtThumbnailCache.getCardImageBitmap(filePath) ?: bmp.asImageBitmap()
                    } else {
                        AlbumArtThumbnailCache.getImageBitmap(filePath) ?: bmp.asImageBitmap()
                    }
                }
            }
        }
        activeImg = loadedImg
    }

    Box(
        modifier = modifier.drawWithCache {
            val radiusPx = cornerRadius.toPx().coerceAtMost(size.minDimension * 0.5f)
            val cr = CornerRadius(radiusPx, radiusPx)
            val img = activeImg
            if (img != null && size.width > 0f && size.height > 0f) {
                val shader = BitmapShader(
                    img.asAndroidBitmap(),
                    Shader.TileMode.CLAMP,
                    Shader.TileMode.CLAMP
                )
                val bw = img.width.toFloat().coerceAtLeast(1f)
                val bh = img.height.toFloat().coerceAtLeast(1f)
                val scale = maxOf(size.width / bw, size.height / bh)
                val dx = (size.width - bw * scale) * 0.5f
                val dy = (size.height - bh * scale) * 0.5f
                val matrix = Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(dx, dy)
                }
                shader.setLocalMatrix(matrix)
                val shaderBrush = ShaderBrush(shader)
                onDrawBehind {
                    drawRoundRect(brush = shaderBrush, cornerRadius = cr)
                    if (isCurrentTrack) {
                        drawRoundRect(color = Color.Black, alpha = 0.40f, cornerRadius = cr)
                    }
                }
            } else {
                onDrawBehind {
                    drawRoundRect(color = containerColor, cornerRadius = cr)
                }
            }
        },
        contentAlignment = Alignment.Center
    ) {
        if (activeImg == null || isCurrentTrack) {
            fallback()
        }
    }
}
