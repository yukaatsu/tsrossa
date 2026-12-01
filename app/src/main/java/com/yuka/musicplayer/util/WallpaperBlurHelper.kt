package com.yuka.musicplayer.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import kotlin.math.roundToInt

/**
 * Utility to generate smooth high-precision pre-blurred backdrops on the CPU so the GPU never
 * has to run real-time full-screen blur shaders during Now Playing or list animations.
 */
object WallpaperBlurHelper {

    /**
     * C1-continuous soft-knee highlight luma compression (knee = 108, ceiling = 148).
     * Maps 0..108 identity (preserving rich midtone album colors) and 108..255 smoothly
     * to 108..148 with zero step discontinuity so pure-white covers still keep WCAG AA contrast.
     */
    internal fun compressHighlightLuma(luma: Int): Int {
        if (luma <= 108) return luma.coerceAtLeast(0)
        return (108 + ((luma - 108) * 40) / 147).coerceIn(108, 148)
    }

    /**
     * Downscales [source] to a [targetSize]x[targetSize] ARGB_8888 bitmap, applies continuous
     * dark-damped pre-blur chromatic vibrancy & soft-knee highlight luma normalization, and runs a
     * 2-pass separable FloatArray box blur with single final 8-bit quantization (no Bayer dither).
     */
    fun createBlurredArtworkBackdrop(
        source: Bitmap,
        targetSize: Int = 128,
        blurRadius: Int = 10
    ): Bitmap {
        val safeTarget = targetSize.coerceIn(64, 256)
        val minDim = minOf(safeTarget, 96)
        val ratio = source.width.toFloat() / source.height.toFloat().coerceAtLeast(1f)
        val w = if (ratio >= 1f) safeTarget else (safeTarget * ratio).roundToInt().coerceAtLeast(minDim)
        val h = if (ratio >= 1f) (safeTarget / ratio).roundToInt().coerceAtLeast(minDim) else safeTarget

        val scaled = Bitmap.createScaledBitmap(source, w, h, true)
        val small = if (scaled.config == Bitmap.Config.ARGB_8888 && scaled.isMutable) {
            scaled
        } else {
            val copy = scaled.copy(Bitmap.Config.ARGB_8888, true)
            if (scaled !== source && scaled !== copy) {
                try { scaled.recycle() } catch (_: Throwable) {}
            }
            copy
        }

        if (blurRadius <= 1) return small

        val effectiveRadius = blurRadius.coerceIn(2, minOf(w, h) / 2)
        val count = w * h
        val pixels = IntArray(count)
        small.getPixels(pixels, 0, w, 0, 0, w, h)

        val rBuf = FloatArray(count)
        val gBuf = FloatArray(count)
        val bBuf = FloatArray(count)

        // Stage 1 (PRE-BLUR): Dark-safe vibrancy boost + C1-continuous soft-knee highlight luma
        // compression in 32-bit float so dark compression macroblocks are never amplified.
        for (i in 0 until count) {
            val c = pixels[i]
            val r = ((c ushr 16) and 0xFF).toFloat()
            val g = ((c ushr 8) and 0xFF).toFloat()
            val b = (c and 0xFF).toFloat()

            val luma255 = r * 0.299f + g * 0.587f + b * 0.114f
            val lumaNorm = luma255 / 255f
            val satBoost = if (lumaNorm < 0.08f) {
                1.0f + (lumaNorm / 0.08f) * 0.32f
            } else {
                1.32f + ((lumaNorm - 0.08f) / 0.92f).coerceIn(0f, 1f) * 0.10f
            }

            var nr = (luma255 + (r - luma255) * satBoost).coerceIn(0f, 255f)
            var ng = (luma255 + (g - luma255) * satBoost).coerceIn(0f, 255f)
            var nb = (luma255 + (b - luma255) * satBoost).coerceIn(0f, 255f)

            val boostedLuma = nr * 0.299f + ng * 0.587f + nb * 0.114f
            if (boostedLuma > 108f) {
                val compressedLuma = 108f + ((boostedLuma - 108f) * 40f) / 147f
                val ratioL = compressedLuma.coerceIn(108f, 148f) / boostedLuma
                nr = (nr * ratioL).coerceIn(0f, 255f)
                ng = (ng * ratioL).coerceIn(0f, 255f)
                nb = (nb * ratioL).coerceIn(0f, 255f)
            }

            rBuf[i] = nr
            gBuf[i] = ng
            bBuf[i] = nb
        }

        val rTemp = FloatArray(count)
        val gTemp = FloatArray(count)
        val bTemp = FloatArray(count)
        val kernelSize = (effectiveRadius * 2 + 1).toFloat()
        val invKernel = 1f / kernelSize

        // Stage 2: 2-pass separable sliding-window FloatArray box blur (no intermediate 8-bit truncation
        // and zero Bayer dithering, eliminating blocky shadow checkerboard artifacts while reducing CPU load).
        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOffset = y * w
                var rSum = 0f
                var gSum = 0f
                var bSum = 0f
                for (dx in -effectiveRadius..effectiveRadius) {
                    val idx = rowOffset + dx.coerceIn(0, w - 1)
                    rSum += rBuf[idx]
                    gSum += gBuf[idx]
                    bSum += bBuf[idx]
                }
                for (x in 0 until w) {
                    val dstIdx = rowOffset + x
                    rTemp[dstIdx] = rSum * invKernel
                    gTemp[dstIdx] = gSum * invKernel
                    bTemp[dstIdx] = bSum * invKernel

                    val leavingIdx = rowOffset + (x - effectiveRadius).coerceIn(0, w - 1)
                    val enteringIdx = rowOffset + (x + effectiveRadius + 1).coerceIn(0, w - 1)
                    rSum += rBuf[enteringIdx] - rBuf[leavingIdx]
                    gSum += gBuf[enteringIdx] - gBuf[leavingIdx]
                    bSum += bBuf[enteringIdx] - bBuf[leavingIdx]
                }
            }

            // Vertical pass
            for (x in 0 until w) {
                var rSum = 0f
                var gSum = 0f
                var bSum = 0f
                for (dy in -effectiveRadius..effectiveRadius) {
                    val idx = dy.coerceIn(0, h - 1) * w + x
                    rSum += rTemp[idx]
                    gSum += gTemp[idx]
                    bSum += bTemp[idx]
                }
                for (y in 0 until h) {
                    val dstIdx = y * w + x
                    rBuf[dstIdx] = rSum * invKernel
                    gBuf[dstIdx] = gSum * invKernel
                    bBuf[dstIdx] = bSum * invKernel

                    val leavingIdx = (y - effectiveRadius).coerceIn(0, h - 1) * w + x
                    val enteringIdx = (y + effectiveRadius + 1).coerceIn(0, h - 1) * w + x
                    rSum += rTemp[enteringIdx] - rTemp[leavingIdx]
                    gSum += gTemp[enteringIdx] - gTemp[leavingIdx]
                    bSum += bTemp[enteringIdx] - bTemp[leavingIdx]
                }
            }
        }

        // Single final 8-bit quantization
        for (i in 0 until count) {
            val nr = rBuf[i].roundToInt().coerceIn(0, 255)
            val ng = gBuf[i].roundToInt().coerceIn(0, 255)
            val nb = bBuf[i].roundToInt().coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }

        small.setPixels(pixels, 0, w, 0, 0, w, h)
        return small
    }

    /**
     * Composes up to 4 cover bitmaps into a 2x2 collage (or single cover) and returns a
     * smooth blurred backdrop bitmap for Playlist hero headers.
     */
    fun createBlurredCollageBackdrop(
        bitmaps: List<Bitmap>,
        targetSize: Int = 128,
        blurRadius: Int = 10
    ): Bitmap? {
        if (bitmaps.isEmpty()) return null
        if (bitmaps.size == 1) {
            return createBlurredArtworkBackdrop(bitmaps[0], targetSize = targetSize, blurRadius = blurRadius)
        }
        val size = targetSize.coerceIn(64, 256)
        val half = size / 2
        val collage = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(collage)
        val items = bitmaps.take(4)
        val dstRects = if (items.size == 2) {
            listOf(
                Rect(0, 0, half, size),
                Rect(half, 0, size, size)
            )
        } else {
            listOf(
                Rect(0, 0, half, half),
                Rect(half, 0, size, half),
                Rect(0, half, half, size),
                Rect(half, half, size, size)
            )
        }
        items.forEachIndexed { idx, bmp ->
            val src = Rect(0, 0, bmp.width, bmp.height)
            canvas.drawBitmap(bmp, src, dstRects[idx], null)
        }
        if (items.size == 3) {
            val src = Rect(0, 0, items[0].width, items[0].height)
            canvas.drawBitmap(items[0], src, dstRects[3], null)
        }
        return try {
            createBlurredArtworkBackdrop(collage, targetSize = size, blurRadius = blurRadius)
        } finally {
            try { collage.recycle() } catch (_: Throwable) {}
        }
    }
}
