package com.yuka.musicplayer.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.util.AlbumArtThumbnailCache

@Immutable
data class PreviewBackdropState(
    val bitmap: ImageBitmap,
    val dominantColor: Color?
)

internal fun resolveColdStartDominantColor(
    trackDominantColor: Color?,
    previewDominantColor: Color?,
    persistedDynamicAccent: Color?
): Color? {
    val sentinel = Color(0xFF00FF00)
    return trackDominantColor?.takeUnless { it == sentinel }
        ?: previewDominantColor?.takeUnless { it == sentinel }
        ?: persistedDynamicAccent?.takeUnless { it == sentinel }
}

/**
 * Resolves the active backdrop bitmap for Album Artwork canvas without leaking
 * the cold-start library preview onto actively playing tracks that lack embedded art.
 */
internal fun <T> resolveEffectiveBackdropBitmap(
    activeTrackPath: String,
    currentCoverBitmap: T?,
    lastValidCoverBitmap: T?,
    libraryPreviewBitmap: T?
): T? {
    return if (activeTrackPath.isEmpty()) {
        libraryPreviewBitmap
    } else {
        currentCoverBitmap ?: lastValidCoverBitmap
    }
}

@Stable
class AppBackdropState {
    var lastValidMainCoverBitmap by mutableStateOf<ImageBitmap?>(null)
    var previewBackdrop by mutableStateOf<PreviewBackdropState?>(null)
}

@Composable
fun rememberAppBackdropState(
    bgMode: String,
    currentTrack: TrackInfo?,
    scannedItems: List<ScannedMusicItem>,
    settingsState: AppSettingsStateHolder
): Pair<AppBackdropState, ImageBitmap?> {
    val state = remember { AppBackdropState() }
    val activeTrackPath = currentTrack?.file?.absolutePath ?: ""
    var asyncPreparedBackdrop by remember(activeTrackPath) { mutableStateOf<ImageBitmap?>(null) }

    val currentCoverBitmap = remember(
        activeTrackPath,
        currentTrack?.blurredCoverArt,
        asyncPreparedBackdrop
    ) {
        AlbumArtThumbnailCache.getBlurredBackdropImageBitmap(activeTrackPath)
            ?: currentTrack?.blurredCoverArt?.asImageBitmap()
            ?: asyncPreparedBackdrop
    }

    LaunchedEffect(activeTrackPath, currentCoverBitmap, currentTrack?.dominantColor) {
        if (activeTrackPath.isEmpty()) {
            state.lastValidMainCoverBitmap = null
        } else {
            val dom = currentTrack?.dominantColor?.takeUnless { it == Color(0xFF00FF00) }
            if (dom != null) {
                settingsState.persistLastDynamicVisuals(activeTrackPath, dom.toArgb())
            }
            if (currentCoverBitmap != null) {
                state.lastValidMainCoverBitmap = currentCoverBitmap
            } else {
                val prepared = AlbumArtThumbnailCache.prepareTrackVisuals(activeTrackPath)
                if (prepared != null) {
                    asyncPreparedBackdrop = prepared
                    state.lastValidMainCoverBitmap = prepared
                } else if (AlbumArtThumbnailCache.isKnownMissingArt(activeTrackPath)) {
                    state.lastValidMainCoverBitmap = null
                }
            }
        }
    }

    LaunchedEffect(bgMode, activeTrackPath, scannedItems, settingsState.lastBackdropTrackPath) {
        if ((bgMode == "ARTWORK" || bgMode == "BLUR") && activeTrackPath.isEmpty() && state.previewBackdrop == null && scannedItems.isNotEmpty()) {
            // Stagger slightly past Frame 1 so startup renders cleanly before any blur/Palette work
            kotlinx.coroutines.delay(220)
            val preferred = settingsState.lastBackdropTrackPath
            val orderedCandidates = buildList {
                if (preferred.isNotBlank()) {
                    scannedItems.firstOrNull {
                        val p = it.filePath.ifEmpty { it.file.absolutePath }
                        p == preferred && it.isSupported
                    }?.let { add(it) }
                }
                scannedItems.asSequence()
                    .filter { it.isSupported }
                    .take(2)
                    .forEach { if (it !in this) add(it) }
            }
            for (item in orderedCandidates) {
                val path = item.filePath.ifEmpty { item.file.absolutePath }
                val bmp = AlbumArtThumbnailCache.prepareTrackVisuals(path, item.dateModified)
                if (bmp != null) {
                    val domColor = AlbumArtThumbnailCache.getCachedDominantColorFromRam(path, item.dateModified)
                        ?.takeUnless { it == Color(0xFF00FF00) }
                    state.previewBackdrop = PreviewBackdropState(bitmap = bmp, dominantColor = domColor)
                    if (domColor != null) {
                        settingsState.persistLastDynamicVisuals(path, domColor.toArgb())
                    }
                    break
                }
            }
        }
    }

    val effectiveBitmap = resolveEffectiveBackdropBitmap(
        activeTrackPath = activeTrackPath,
        currentCoverBitmap = currentCoverBitmap,
        lastValidCoverBitmap = state.lastValidMainCoverBitmap,
        libraryPreviewBitmap = state.previewBackdrop?.bitmap
    )
    return state to effectiveBitmap
}
