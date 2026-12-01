package com.yuka.musicplayer.player

import androidx.compose.ui.graphics.Color
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import com.yuka.musicplayer.util.WallpaperBlurHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * Coordinates gapless next-track preloading, visual asset prewarming,
 * optimistic [TrackInfo] assembly, and off-thread blurred backdrop generation on [Dispatchers.Default].
 */
internal class GaplessPreloadCoordinator(
    private val coroutineScope: CoroutineScope,
    private val audioEngine: AudioEngine
) {
    private var prepareJob: Job? = null

    fun scheduleNextTrackPrepare(nextFile: File?) {
        prepareJob?.cancel()
        if (nextFile == null) {
            audioEngine.clearNextTrack()
            return
        }
        prepareJob = coroutineScope.launch(Dispatchers.IO) {
            AlbumArtThumbnailCache.prepareTrackVisuals(nextFile.absolutePath)
            delay(2200L)
            audioEngine.prepareNextTrack(nextFile.absolutePath)
        }
    }

    fun cancelAndClear() {
        prepareJob?.cancel()
        audioEngine.clearNextTrack()
    }

    fun precomputeBlurredBackdropAsync(file: File) {
        val targetPath = file.absolutePath
        if (AlbumArtThumbnailCache.getBlurredBackdropImageBitmap(targetPath) != null) return
        coroutineScope.launch(Dispatchers.Default) {
            runCatching {
                val source = AlbumArtThumbnailCache.loadBackdropSourceBitmap(targetPath, 256)
                    ?: AlbumArtThumbnailCache.getHeroCoverBitmap(targetPath)
                    ?: AlbumArtThumbnailCache.get(targetPath)
                    ?: return@launch
                val blur = WallpaperBlurHelper.createBlurredArtworkBackdrop(source)
                AlbumArtThumbnailCache.putBlurredBackdrop(targetPath, blur)
            }
        }
    }

    fun buildOptimisticTrackInfo(
        file: File,
        cachedItem: ScannedMusicItem?,
        fallbackDominantColor: Color?
    ): TrackInfo {
        val targetPath = file.absolutePath
        val knownLastMod = cachedItem?.dateModified ?: 0L
        val cachedTriad = AlbumArtThumbnailCache.getCachedAccentTriadFromRam(targetPath, knownLastMod)
        val cachedDominant = cachedTriad?.primary
            ?: AlbumArtThumbnailCache.getCachedDominantColorFromRam(targetPath, knownLastMod)
        val cachedHeroCover = AlbumArtThumbnailCache.getHeroCoverBitmap(targetPath)
        val primary = cachedDominant ?: fallbackDominantColor ?: Color(0xFF00FF00)
        return TrackInfo(
            file = file,
            title = cachedItem?.title?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension,
            artist = cachedItem?.artist?.takeIf { it.isNotBlank() } ?: "Loading...",
            album = cachedItem?.album ?: "",
            year = if (cachedItem != null && cachedItem.year > 0) cachedItem.year.toString() else "",
            durationSeconds = if (cachedItem != null && cachedItem.durationMs > 0L) cachedItem.durationMs / 1000.0 else 0.0,
            coverArt = cachedHeroCover,
            dominantColor = primary,
            secondaryColor = cachedTriad?.secondary ?: primary,
            tertiaryColor = cachedTriad?.tertiary ?: cachedTriad?.secondary ?: primary,
            accentColorCount = cachedTriad?.distinctCount ?: 1
        )
    }
}
