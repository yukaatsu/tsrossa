package com.yuka.musicplayer.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.yuka.musicplayer.model.ScannedMusicItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

object AlbumArtThumbnailCache {
    private const val MAX_NEGATIVE_CACHE_ENTRIES = 4096

    private val decodeSemaphore = Semaphore(3)
    private val diskDecodeSemaphore = Semaphore(4)
    private val maxMemory = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSize = (maxMemory / 8).coerceIn(16 * 1024, 48 * 1024)

    private val ramImageBitmapMap = ConcurrentHashMap<String, ImageBitmap>(512)
    private val cardRamImageBitmapMap = ConcurrentHashMap<String, ImageBitmap>(128)
    private val negativeCache = ConcurrentHashMap<String, Boolean>(512)
    private val inFlightLoads = ConcurrentHashMap<String, CompletableDeferred<Bitmap?>>()
    private val fileKeyCache = BoundedLruCache<String, String>(2048)

    private class BitmapLruCache(
        private val maxKb: Int,
        private val companionMap: ConcurrentHashMap<String, ImageBitmap>
    ) {
        private var currentKb = 0
        private val map = LinkedHashMap<String, Bitmap>(128, 0.75f, true)

        @Synchronized
        fun get(key: String): Bitmap? = map[key]

        @Synchronized
        fun put(key: String, value: Bitmap) {
            val sizeKb = try { value.byteCount / 1024 } catch (_: Throwable) { 18 }
            map.remove(key)?.let { old ->
                currentKb -= try { old.byteCount / 1024 } catch (_: Throwable) { 18 }
            }
            map[key] = value
            currentKb += sizeKb
            val it = map.entries.iterator()
            while (currentKb > maxKb && it.hasNext()) {
                val entry = it.next()
                currentKb -= try { entry.value.byteCount / 1024 } catch (_: Throwable) { 18 }
                companionMap.remove(entry.key)
                it.remove()
            }
        }

        @Synchronized
        fun evictAll() {
            map.clear()
            companionMap.clear()
            currentKb = 0
        }
    }

    private val lruCache = BitmapLruCache(cacheSize, ramImageBitmapMap)
    private val cardLruCache = BitmapLruCache((cacheSize / 2).coerceIn(8 * 1024, 24 * 1024), cardRamImageBitmapMap)

    @Volatile
    private var diskCacheDir: File? = null

    fun init(context: Context) {
        if (diskCacheDir == null) {
            synchronized(this) {
                if (diskCacheDir == null) {
                    val dir = File(context.cacheDir, "album_art_cache")
                    if (!dir.exists()) {
                        dir.mkdirs()
                    }
                    diskCacheDir = dir
                }
            }
        }
    }

    fun get(filePath: String): Bitmap? = lruCache.get(filePath)

    fun getImageBitmap(filePath: String): ImageBitmap? {
        if (filePath.isEmpty()) return null
        return ramImageBitmapMap[filePath]
    }

    fun getCardImageBitmap(filePath: String): ImageBitmap? {
        if (filePath.isEmpty()) return null
        return cardRamImageBitmapMap[filePath]
    }

    fun isKnownMissingArt(filePath: String): Boolean =
        filePath.isNotEmpty() && negativeCache[filePath] == true

    private fun markMissingArt(filePath: String) {
        if (filePath.isEmpty()) return
        if (negativeCache.size >= MAX_NEGATIVE_CACHE_ENTRIES) {
            negativeCache.clear()
        }
        negativeCache[filePath] = true
    }

    fun put(filePath: String, bitmap: Bitmap) {
        negativeCache.remove(filePath)
        lruCache.put(filePath, bitmap)
        ramImageBitmapMap[filePath] = bitmap.asImageBitmap()
    }

    fun getBlurredBackdropImageBitmap(filePath: String): ImageBitmap? =
        TrackBackdropAndHeroCache.getBlurredBackdropImageBitmap(filePath)

    fun putBlurredBackdrop(filePath: String, blurredBitmap: Bitmap?) =
        TrackBackdropAndHeroCache.putBlurredBackdrop(filePath, blurredBitmap)

    fun getHeroCoverBitmap(filePath: String): Bitmap? =
        TrackBackdropAndHeroCache.getHeroCoverBitmap(filePath)

    fun getHeroCoverImageBitmap(filePath: String): ImageBitmap? =
        TrackBackdropAndHeroCache.getHeroCoverImageBitmap(filePath)

    fun putHeroCover(filePath: String, bitmap: Bitmap?) =
        TrackBackdropAndHeroCache.putHeroCover(filePath, bitmap)

    fun getCachedDominantColorFromRam(filePath: String, lastModified: Long = 0L): Color? =
        TrackDominantColorCache.getCachedDominantColorFromRam(filePath, lastModified)

    fun getCachedDominantColor(filePath: String, lastModified: Long): Color? =
        TrackDominantColorCache.getCachedDominantColor(filePath, lastModified, diskCacheDir)

    fun putCachedDominantColor(filePath: String, lastModified: Long, color: Color) =
        TrackDominantColorCache.putCachedDominantColor(filePath, lastModified, color, diskCacheDir)

    fun getCachedAccentTriadFromRam(filePath: String, lastModified: Long = 0L): ArtworkSwatchSelector.SwatchTriad? =
        TrackDominantColorCache.getCachedAccentTriadFromRam(filePath, lastModified)

    fun getCachedAccentTriad(filePath: String, lastModified: Long): ArtworkSwatchSelector.SwatchTriad? =
        TrackDominantColorCache.getCachedAccentTriad(filePath, lastModified, diskCacheDir)

    fun putCachedAccentTriad(filePath: String, lastModified: Long, triad: ArtworkSwatchSelector.SwatchTriad) =
        TrackDominantColorCache.putCachedAccentTriad(filePath, lastModified, triad, diskCacheDir)

    internal fun getCachedKeyIfPresent(memoryKey: String): String? = fileKeyCache.get(memoryKey)

    private val hexDigits = "0123456789abcdef".toCharArray()

    fun cacheKey(filePath: String, lastModified: Long): String {
        val memoryKey = "$filePath:$lastModified"
        fileKeyCache.get(memoryKey)?.let { return it }
        val computed = try {
            val md = MessageDigest.getInstance("MD5")
            val digest = md.digest(memoryKey.toByteArray(Charsets.UTF_8))
            val chars = CharArray(digest.size * 2)
            for (i in digest.indices) {
                val b = digest[i].toInt() and 0xFF
                chars[i * 2] = hexDigits[b ushr 4]
                chars[i * 2 + 1] = hexDigits[b and 0x0F]
            }
            String(chars)
        } catch (_: Throwable) {
            (memoryKey.hashCode().toLong() and 0xFFFFFFFFL).toString(16)
        }
        if (lastModified > 0L) {
            fileKeyCache.put(memoryKey, computed)
        }
        return computed
    }

    suspend fun prepareTrackVisuals(filePath: String, knownLastModified: Long = 0L): ImageBitmap? =
        TrackBackdropAndHeroCache.prepareTrackVisuals(filePath, knownLastModified, diskCacheDir)

    suspend fun prewarmLibraryThumbnails(items: List<ScannedMusicItem>) = withContext(Dispatchers.IO) {
        delay(600)
        var coldDecodeCount = 0
        var prewarmedCount = 0
        for (item in items) {
            if (!item.isSupported) continue
            val path = item.filePath.ifEmpty { item.file.absolutePath }
            if (ramImageBitmapMap.containsKey(path) || negativeCache[path] == true) continue
            val key = if (item.dateModified > 0L) cacheKey(path, item.dateModified) else null
            val dir = diskCacheDir
            val hasDiskHit = dir != null && key != null && File(dir, "${key}_thumb_96.jpg").exists()
            if (!hasDiskHit && coldDecodeCount >= 16) continue
            if (hasDiskHit) {
                loadDiskCachedThumbnailOnly(path, knownLastModified = item.dateModified)
            } else {
                loadThumbnail(path, targetSizePx = 96, knownLastModified = item.dateModified)
                coldDecodeCount++
            }
            prewarmedCount++
            if (prewarmedCount % 4 == 0) {
                yield()
                delay(12)
            }
            if (prewarmedCount >= 120) break
        }
    }

    /**
     * Zero-audio-extraction fast-path reading only already-cached `96x96 RGB_565` JPEG thumbnails from disk.
     * Safe to run while a LazyColumn/LazyGrid fling is active without triggering `MediaMetadataRetriever`.
     */
    suspend fun loadDiskCachedThumbnailOnly(
        filePath: String,
        knownLastModified: Long = 0L
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (filePath.isEmpty() || negativeCache[filePath] == true) return@withContext null

        lruCache.get(filePath)?.let { bmp ->
            if (!ramImageBitmapMap.containsKey(filePath)) {
                ramImageBitmapMap[filePath] = bmp.asImageBitmap()
            }
            return@withContext bmp
        }

        val dir = diskCacheDir ?: return@withContext null
        val lastMod = resolveLastModified(filePath, knownLastModified) ?: return@withContext null
        val key = cacheKey(filePath, lastMod)
        readDiskThumbnailOrNegativeMarker(
            filePath = filePath,
            key = key,
            dir = dir,
            diskSuffix = "thumb_96.jpg",
            isHighResCard = false,
            targetLru = lruCache,
            targetRamMap = ramImageBitmapMap
        ).first
    }

    private fun resolveLastModified(filePath: String, knownLastModified: Long): Long? {
        if (knownLastModified > 0L) return knownLastModified
        val f = File(filePath)
        if (!f.exists()) {
            markMissingArt(filePath)
            return null
        }
        return f.lastModified()
    }

    private suspend fun readDiskThumbnailOrNegativeMarker(
        filePath: String,
        key: String,
        dir: File,
        diskSuffix: String,
        isHighResCard: Boolean,
        targetLru: BitmapLruCache,
        targetRamMap: ConcurrentHashMap<String, ImageBitmap>
    ): Pair<Bitmap?, Boolean> = diskDecodeSemaphore.withPermit {
        val noArtMarker = File(dir, "${key}.noart")
        if (noArtMarker.exists()) {
            markMissingArt(filePath)
            return@withPermit null to true
        }

        val diskThumb = File(dir, "${key}_$diskSuffix")
        if (diskThumb.exists() && diskThumb.length() > 0) {
            try {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = if (isHighResCard) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
                }
                val decoded = BitmapFactory.decodeFile(diskThumb.absolutePath, opts)
                if (decoded != null) {
                    targetLru.put(filePath, decoded)
                    targetRamMap[filePath] = decoded.asImageBitmap()
                    return@withPermit decoded to true
                }
            } catch (_: Throwable) {}
        }
        null to false
    }

    suspend fun loadBackdropSourceBitmap(
        filePath: String,
        targetSizePx: Int = 256
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (filePath.isEmpty() || negativeCache[filePath] == true) return@withContext null
        decodeSemaphore.withPermit {
            var retriever: MediaMetadataRetriever? = null
            try {
                retriever = MediaMetadataRetriever()
                retriever.setDataSource(filePath)
                val picture = retriever.embeddedPicture
                if (picture == null || picture.isEmpty() || picture.size > 16 * 1024 * 1024) {
                    markMissingArt(filePath)
                    return@withPermit null
                }

                val bounds = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeByteArray(picture, 0, picture.size, bounds)

                var sampleSize = 1
                val (width, height) = bounds.outWidth to bounds.outHeight
                if (width > targetSizePx || height > targetSizePx) {
                    val halfWidth = width / 2
                    val halfHeight = height / 2
                    while ((halfWidth / sampleSize) >= targetSizePx && (halfHeight / sampleSize) >= targetSizePx) {
                        sampleSize *= 2
                    }
                }

                val opts = BitmapFactory.Options().apply {
                    inJustDecodeBounds = false
                    inSampleSize = sampleSize.coerceAtLeast(1)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }

                val decodedRaw = BitmapFactory.decodeByteArray(picture, 0, picture.size, opts)
                    ?: return@withPermit null
                downscaleThumbnailToBounds(decodedRaw, targetSizePx)
            } catch (_: Throwable) {
                null
            } finally {
                try {
                    retriever?.release()
                } catch (_: Throwable) {}
            }
        }
    }

    suspend fun loadThumbnail(
        filePath: String,
        targetSizePx: Int = 96,
        knownLastModified: Long = 0L
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (filePath.isEmpty() || negativeCache[filePath] == true) return@withContext null

        lruCache.get(filePath)?.let { bmp ->
            if (!ramImageBitmapMap.containsKey(filePath)) {
                ramImageBitmapMap[filePath] = bmp.asImageBitmap()
            }
            return@withContext bmp
        }

        val ownDeferred = CompletableDeferred<Bitmap?>()
        val inflightKey = if (targetSizePx >= 200) "$filePath#card_$targetSizePx" else filePath
        val existingDeferred = inFlightLoads.putIfAbsent(inflightKey, ownDeferred)
        if (existingDeferred != null) {
            return@withContext existingDeferred.await()
        }

        var loadedResult: Bitmap? = null
        try {
            loadedResult = performLoadThumbnail(filePath, targetSizePx, knownLastModified)
            return@withContext loadedResult
        } finally {
            inFlightLoads.remove(inflightKey, ownDeferred)
            if (!ownDeferred.isCompleted) {
                ownDeferred.complete(loadedResult)
            }
        }
    }

    suspend fun loadCardThumbnail(
        filePath: String,
        targetSizePx: Int = 288,
        knownLastModified: Long = 0L
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (filePath.isEmpty()) return@withContext null
        if (negativeCache[filePath] == true) return@withContext null
        cardLruCache.get(filePath)?.let { bmp ->
            if (!cardRamImageBitmapMap.containsKey(filePath)) {
                cardRamImageBitmapMap[filePath] = bmp.asImageBitmap()
            }
            return@withContext bmp
        }

        val ownDeferred = CompletableDeferred<Bitmap?>()
        val inflightKey = "$filePath#card_$targetSizePx"
        val existingDeferred = inFlightLoads.putIfAbsent(inflightKey, ownDeferred)
        if (existingDeferred != null) {
            return@withContext existingDeferred.await()
        }

        var loadedResult: Bitmap? = null
        try {
            loadedResult = performLoadThumbnail(
                filePath = filePath,
                targetSizePx = targetSizePx,
                knownLastModified = knownLastModified,
                isHighResCard = true
            )
            return@withContext loadedResult
        } finally {
            inFlightLoads.remove(inflightKey, ownDeferred)
            if (!ownDeferred.isCompleted) {
                ownDeferred.complete(loadedResult)
            }
        }
    }

    private suspend fun performLoadThumbnail(
        filePath: String,
        targetSizePx: Int,
        knownLastModified: Long,
        isHighResCard: Boolean = targetSizePx >= 200
    ): Bitmap? {
        val targetLru = if (isHighResCard) cardLruCache else lruCache
        val targetRamMap = if (isHighResCard) cardRamImageBitmapMap else ramImageBitmapMap
        val diskSuffix = if (isHighResCard) "card_288.jpg" else "thumb_96.jpg"
        val diskTmpSuffix = if (isHighResCard) "card_288.tmp" else "thumb_96.tmp"

        targetLru.get(filePath)?.let { bmp ->
            if (!targetRamMap.containsKey(filePath)) {
                targetRamMap[filePath] = bmp.asImageBitmap()
            }
            return bmp
        }

        val dir = diskCacheDir
        val lastMod = resolveLastModified(filePath, knownLastModified) ?: return null
        val key = cacheKey(filePath, lastMod)

        if (dir != null) {
            val diskDecoded = readDiskThumbnailOrNegativeMarker(
                filePath = filePath,
                key = key,
                dir = dir,
                diskSuffix = diskSuffix,
                isHighResCard = isHighResCard,
                targetLru = targetLru,
                targetRamMap = targetRamMap
            )
            if (diskDecoded.second) {
                return diskDecoded.first
            }
        }

        return decodeSemaphore.withPermit {
            targetLru.get(filePath)?.let { return@withPermit it }

            var retriever: MediaMetadataRetriever? = null
            try {
                retriever = MediaMetadataRetriever()
                retriever.setDataSource(filePath)
                val picture = retriever.embeddedPicture
                if (picture == null || picture.isEmpty() || picture.size > 16 * 1024 * 1024) {
                    markMissingArt(filePath)
                    if (dir != null) {
                        try { File(dir, "${key}.noart").createNewFile() } catch (_: Throwable) {}
                    }
                    return@withPermit null
                }

                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeByteArray(picture, 0, picture.size, options)

                var sampleSize = 1
                val (width, height) = options.outWidth to options.outHeight
                if (width > targetSizePx || height > targetSizePx) {
                    val halfWidth = width / 2
                    val halfHeight = height / 2
                    while ((halfWidth / sampleSize) >= targetSizePx && (halfHeight / sampleSize) >= targetSizePx) {
                        sampleSize *= 2
                    }
                }

                options.inJustDecodeBounds = false
                options.inSampleSize = sampleSize.coerceAtLeast(1)
                options.inPreferredConfig = if (isHighResCard) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565

                val decodedRaw = BitmapFactory.decodeByteArray(picture, 0, picture.size, options)
                if (decodedRaw != null) {
                    val decoded = downscaleThumbnailToBounds(decodedRaw, targetSizePx)
                    targetLru.put(filePath, decoded)
                    targetRamMap[filePath] = decoded.asImageBitmap()
                    if (dir != null) {
                        try {
                            val tmp = File(dir, "${key}_$diskTmpSuffix")
                            FileOutputStream(tmp).use { fos ->
                                decoded.compress(Bitmap.CompressFormat.JPEG, if (isHighResCard) 92 else 85, fos)
                            }
                            tmp.renameTo(File(dir, "${key}_$diskSuffix"))
                        } catch (_: Throwable) {}
                    }
                    decoded
                } else {
                    markMissingArt(filePath)
                    null
                }
            } catch (_: Throwable) {
                markMissingArt(filePath)
                null
            } finally {
                try {
                    retriever?.release()
                } catch (_: Throwable) {}
            }
        }
    }

    fun clearCache() {
        lruCache.evictAll()
        cardLruCache.evictAll()
        TrackDominantColorCache.clear()
        TrackBackdropAndHeroCache.clear()
        negativeCache.clear()
        inFlightLoads.clear()
        fileKeyCache.evictAll()
        diskCacheDir?.let { dir ->
            try {
                dir.listFiles()?.forEach { it.delete() }
            } catch (_: Throwable) {}
        }
    }

    private fun downscaleThumbnailToBounds(source: Bitmap, maxDimPx: Int): Bitmap {
        val w = source.width
        val h = source.height
        val safeMax = maxDimPx.coerceAtLeast(1)
        if (w <= safeMax && h <= safeMax) return source
        val scale = safeMax.toFloat() / maxOf(w, h).toFloat()
        val dstW = (w * scale).toInt().coerceAtLeast(1)
        val dstH = (h * scale).toInt().coerceAtLeast(1)
        val scaled = try {
            Bitmap.createScaledBitmap(source, dstW, dstH, true)
        } catch (_: Throwable) {
            return source
        }
        if (scaled !== source) {
            try { source.recycle() } catch (_: Throwable) {}
        }
        return scaled
    }
}
