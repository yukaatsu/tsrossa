package com.yuka.musicplayer.ui.views.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.app.OtoSheetChoreography
import com.yuka.musicplayer.ui.theme.LocalBgMode
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.views.AppBackgroundContainer
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import com.yuka.musicplayer.util.TrackBackdropAndHeroCache

/**
 * Unified Now Playing backdrop honoring the app's global Background Canvas setting
 * while caching blurred track artwork smoothly across transitions.
 */
@Composable
internal fun NowPlayingBackdrop(
    track: TrackInfo?,
    sheetProgressProvider: () -> Float,
    fallbackBackdropBitmap: ImageBitmap? = null,
    modifier: Modifier = Modifier
) {
    val activeTrackPath = track?.file?.absolutePath ?: ""
    val backdropRevision = TrackBackdropAndHeroCache.backdropVersion.intValue
    var lastValidCoverBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var asyncTrackBackdrop by remember(activeTrackPath) { mutableStateOf<ImageBitmap?>(null) }
    val trackCoverBitmap = remember(activeTrackPath, track?.blurredCoverArt, asyncTrackBackdrop, backdropRevision) {
        AlbumArtThumbnailCache.getBlurredBackdropImageBitmap(activeTrackPath)
            ?: track?.blurredCoverArt?.asImageBitmap()
            ?: asyncTrackBackdrop
    }

    LaunchedEffect(activeTrackPath, trackCoverBitmap, backdropRevision) {
        if (trackCoverBitmap != null) {
            lastValidCoverBitmap = trackCoverBitmap
        } else if (activeTrackPath.isNotEmpty() && AlbumArtThumbnailCache.isKnownMissingArt(activeTrackPath)) {
            lastValidCoverBitmap = null
        } else if (activeTrackPath.isNotEmpty()) {
            val prepared = AlbumArtThumbnailCache.getBlurredBackdropImageBitmap(activeTrackPath)
            if (prepared != null) {
                asyncTrackBackdrop = prepared
                lastValidCoverBitmap = prepared
            }
        }
    }

    val effectiveCoverBitmap = trackCoverBitmap ?: lastValidCoverBitmap ?: fallbackBackdropBitmap
    val bgMode = LocalBgMode.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = OtoSheetChoreography.remapClamped(sheetProgressProvider(), 0.0f, 0.25f, 0f, 1f)
            }
            .background(m3SurfaceBase().copy(alpha = 1f))
    ) {
        AppBackgroundContainer(
            bgMode = bgMode,
            coverArtBitmap = effectiveCoverBitmap,
            modifier = Modifier.fillMaxSize()
        ) {}
    }
}
