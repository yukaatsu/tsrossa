package com.yuka.musicplayer.util

import android.graphics.Bitmap
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object TrackBackdropAndHeroCache {
    private const val MAX_HERO_ENTRIES = 8
    internal const val MAX_BLURRED_BACKDROP_ENTRIES = 12

    val backdropVersion = mutableIntStateOf(0)

    private val directPathHeroCoverMap = BoundedLruCache<String, ImageBitmap>(MAX_HERO_ENTRIES)
    private val directPathHeroBitmapMap = BoundedLruCache<String, Bitmap>(MAX_HERO_ENTRIES)
    private val directPathBlurredBackdropMap = BoundedLruCache<String, ImageBitmap>(MAX_BLURRED_BACKDROP_ENTRIES)

    fun getBlurredBackdropImageBitmap(filePath: String): ImageBitmap? {
        if (filePath.isEmpty()) return null
        return directPathBlurredBackdropMap.get(filePath)
    }

    fun putBlurredBackdrop(filePath: String, blurredBitmap: Bitmap?) {
        if (filePath.isEmpty() || blurredBitmap == null) return
        directPathBlurredBackdropMap.put(filePath, blurredBitmap.asImageBitmap())
        backdropVersion.intValue++
    }

    fun getHeroCoverBitmap(filePath: String): Bitmap? {
        if (filePath.isEmpty()) return null
        return directPathHeroBitmapMap.get(filePath)
    }

    fun getHeroCoverImageBitmap(filePath: String): ImageBitmap? {
        if (filePath.isEmpty()) return null
        return directPathHeroCoverMap.get(filePath)
    }

    fun putHeroCover(filePath: String, bitmap: Bitmap?) {
        if (filePath.isEmpty() || bitmap == null) return
        directPathHeroBitmapMap.put(filePath, bitmap)
        directPathHeroCoverMap.put(filePath, bitmap.asImageBitmap())
    }

    suspend fun prepareTrackVisuals(
        filePath: String,
        knownLastModified: Long = 0L,
        diskCacheDir: File?
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        if (filePath.isEmpty() || AlbumArtThumbnailCache.isKnownMissingArt(filePath)) return@withContext null
        directPathBlurredBackdropMap.get(filePath)?.let { existing ->
            if (TrackDominantColorCache.hasCachedColor(filePath)) return@withContext existing
        }
        val backdropSource = AlbumArtThumbnailCache.loadBackdropSourceBitmap(
            filePath = filePath,
            targetSizePx = 256
        ) ?: AlbumArtThumbnailCache.loadThumbnail(
            filePath = filePath,
            targetSizePx = 96,
            knownLastModified = knownLastModified
        ) ?: return@withContext null

        val lastMod = if (knownLastModified > 0L) {
            knownLastModified
        } else {
            runCatching { File(filePath).lastModified() }.getOrDefault(0L)
        }

        if (!directPathBlurredBackdropMap.containsKey(filePath)) {
            runCatching {
                val blurred = WallpaperBlurHelper.createBlurredArtworkBackdrop(backdropSource)
                directPathBlurredBackdropMap.put(filePath, blurred.asImageBitmap())
                backdropVersion.intValue++
            }
        }
        TrackDominantColorCache.ensureDominantColorCached(filePath, lastMod, backdropSource, diskCacheDir)
        return@withContext directPathBlurredBackdropMap.get(filePath)
    }

    fun clear() {
        directPathBlurredBackdropMap.evictAll()
        directPathHeroCoverMap.evictAll()
        directPathHeroBitmapMap.evictAll()
    }
}
