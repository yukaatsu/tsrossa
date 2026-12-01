package com.yuka.musicplayer.util

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import java.io.File

internal class BoundedLruCache<K, V>(private val maxEntries: Int) {
    private val map = object : LinkedHashMap<K, V>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(key: K): V? = map[key]

    @Synchronized
    fun put(key: K, value: V) {
        map[key] = value
    }

    @Synchronized
    fun containsKey(key: K): Boolean = map.containsKey(key)

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun evictAll() {
        map.clear()
    }
}

object TrackDominantColorCache {
    private const val MAX_COLOR_ENTRIES = 1024

    private val directPathColorMap = BoundedLruCache<String, Color>(MAX_COLOR_ENTRIES)
    private val colorCache = BoundedLruCache<String, Color>(MAX_COLOR_ENTRIES)
    private val directPathTriadMap = BoundedLruCache<String, ArtworkSwatchSelector.SwatchTriad>(MAX_COLOR_ENTRIES)
    private val triadCache = BoundedLruCache<String, ArtworkSwatchSelector.SwatchTriad>(MAX_COLOR_ENTRIES)

    fun hasCachedColor(filePath: String): Boolean =
        filePath.isNotEmpty() && directPathTriadMap.containsKey(filePath)

    fun getCachedAccentTriadFromRam(
        filePath: String,
        lastModified: Long = 0L
    ): ArtworkSwatchSelector.SwatchTriad? {
        if (filePath.isEmpty()) return null
        directPathTriadMap.get(filePath)?.let { if (it.primary.alpha > 0.5f) return it }
        if (lastModified > 0L) {
            val key = AlbumArtThumbnailCache.getCachedKeyIfPresent("$filePath:$lastModified")
            if (key != null) {
                val cached = triadCache.get(key)
                if (cached != null && cached.primary.alpha > 0.5f) {
                    directPathTriadMap.put(filePath, cached)
                    return cached
                }
            }
        }
        return null
    }

    fun getCachedDominantColorFromRam(filePath: String, lastModified: Long = 0L): Color? {
        getCachedAccentTriadFromRam(filePath, lastModified)?.let { return it.primary }
        if (filePath.isEmpty()) return null
        directPathColorMap.get(filePath)?.let { if (it.alpha > 0.5f) return it }
        if (lastModified > 0L) {
            val key = AlbumArtThumbnailCache.getCachedKeyIfPresent("$filePath:$lastModified")
            if (key != null) {
                val ramColor = colorCache.get(key)
                if (ramColor != null && ramColor.alpha > 0.5f) {
                    directPathColorMap.put(filePath, ramColor)
                    return ramColor
                }
            }
        }
        return null
    }

    fun getCachedAccentTriad(
        filePath: String,
        lastModified: Long,
        diskCacheDir: File?
    ): ArtworkSwatchSelector.SwatchTriad? {
        directPathTriadMap.get(filePath)?.let { if (it.primary.alpha > 0.5f) return it }
        val key = AlbumArtThumbnailCache.cacheKey(filePath, lastModified)
        triadCache.get(key)?.let { cached ->
            if (cached.primary.alpha > 0.5f) {
                directPathTriadMap.put(filePath, cached)
                return cached
            }
        }
        val dir = diskCacheDir ?: return null
        val paletteFile = File(dir, "${key}_palette_v5.txt")
        if (paletteFile.exists()) {
            try {
                val parts = paletteFile.readText().trim().split(',')
                if (parts.size >= 4) {
                    val p = Color(android.graphics.Color.parseColor(parts[0]))
                    val s = Color(android.graphics.Color.parseColor(parts[1]))
                    val t = Color(android.graphics.Color.parseColor(parts[2]))
                    val count = parts[3].toIntOrNull()?.coerceIn(1, 3) ?: 1
                    if (p.alpha >= 0.5f) {
                        val triad = ArtworkSwatchSelector.SwatchTriad(p, s, t, count)
                        triadCache.put(key, triad)
                        directPathTriadMap.put(filePath, triad)
                        colorCache.put(key, p)
                        directPathColorMap.put(filePath, p)
                        return triad
                    }
                }
                paletteFile.delete()
            } catch (_: Throwable) {
                paletteFile.delete()
            }
        }
        return null
    }

    fun getCachedDominantColor(filePath: String, lastModified: Long, diskCacheDir: File?): Color? {
        getCachedAccentTriad(filePath, lastModified, diskCacheDir)?.let { return it.primary }
        directPathColorMap.get(filePath)?.let { if (it.alpha > 0.5f) return it }
        val key = AlbumArtThumbnailCache.cacheKey(filePath, lastModified)
        val ramColor = colorCache.get(key)
        if (ramColor != null && ramColor.alpha > 0.5f) {
            directPathColorMap.put(filePath, ramColor)
            return ramColor
        }
        val dir = diskCacheDir ?: return null
        val colorFile = File(dir, "${key}_color_v4.txt")
        if (colorFile.exists()) {
            try {
                val hex = colorFile.readText().trim()
                if (hex.equals("#00000000", ignoreCase = true) || hex.equals("#000000", ignoreCase = true)) {
                    colorFile.delete()
                    return null
                }
                val parsed = Color(android.graphics.Color.parseColor(hex))
                if (parsed.alpha < 0.5f) {
                    colorFile.delete()
                    return null
                }
                colorCache.put(key, parsed)
                directPathColorMap.put(filePath, parsed)
                return parsed
            } catch (_: Throwable) {
                colorFile.delete()
            }
        }
        return null
    }

    fun putCachedAccentTriad(
        filePath: String,
        lastModified: Long,
        triad: ArtworkSwatchSelector.SwatchTriad,
        diskCacheDir: File?
    ) {
        if (triad.primary.alpha < 0.5f) return
        directPathTriadMap.put(filePath, triad)
        directPathColorMap.put(filePath, triad.primary)
        val key = AlbumArtThumbnailCache.cacheKey(filePath, lastModified)
        triadCache.put(key, triad)
        colorCache.put(key, triad.primary)
        val dir = diskCacheDir ?: return
        try {
            val paletteFile = File(dir, "${key}_palette_v5.txt")
            val content = "${String.format("#%08X", triad.primary.toArgb())}," +
                "${String.format("#%08X", triad.secondary.toArgb())}," +
                "${String.format("#%08X", triad.tertiary.toArgb())}," +
                "${triad.distinctCount}"
            paletteFile.writeText(content)
        } catch (_: Throwable) {}
    }

    fun putCachedDominantColor(filePath: String, lastModified: Long, color: Color, diskCacheDir: File?) {
        if (color.alpha < 0.5f) return
        directPathColorMap.put(filePath, color)
        val key = AlbumArtThumbnailCache.cacheKey(filePath, lastModified)
        colorCache.put(key, color)
        val dir = diskCacheDir ?: return
        try {
            val colorFile = File(dir, "${key}_color_v4.txt")
            val hex = String.format("#%08X", color.toArgb())
            colorFile.writeText(hex)
        } catch (_: Throwable) {}
    }

    fun ensureDominantColorCached(
        filePath: String,
        lastMod: Long,
        thumbnailBitmap: Bitmap,
        diskCacheDir: File?
    ) {
        if (directPathTriadMap.containsKey(filePath)) return
        val diskOrRamTriad = getCachedAccentTriad(filePath, lastMod, diskCacheDir)
        if (diskOrRamTriad != null) {
            directPathTriadMap.put(filePath, diskOrRamTriad)
            return
        }
        runCatching {
            val palette = Palette.from(thumbnailBitmap)
                .maximumColorCount(24)
                .clearFilters()
                .generate()
            val swatches = palette.swatches.map {
                ArtworkSwatchSelector.SwatchData(it.rgb, it.population)
            }
            if (swatches.isNotEmpty()) {
                val triad = ArtworkSwatchSelector.selectAccentTriad(swatches)
                putCachedAccentTriad(filePath, lastMod, triad, diskCacheDir)
            }
        }
    }

    fun clear() {
        directPathColorMap.evictAll()
        colorCache.evictAll()
        directPathTriadMap.evictAll()
        triadCache.evictAll()
    }
}
