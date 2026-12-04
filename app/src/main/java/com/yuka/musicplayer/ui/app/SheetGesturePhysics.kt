package com.yuka.musicplayer.ui.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt

@Stable
internal class NowPlayingProgressBridge {
    var progressProvider by mutableStateOf<() -> Float>({ 0f })
}

@Composable
fun rememberIsKeyboardOpen(): Boolean {
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val isOpen by remember(density, imeInsets) {
        derivedStateOf { imeInsets.getBottom(density) > 0 }
    }
    return isOpen
}

/**
 * Pure physics & Oto Music 5.1.8 curve delegates for the unified MiniPlayer <-> Now Playing sheet host.
 */
internal object NowPlayingSheetPhysics {
    fun computeSheetProgressDelta(dragDeltaY: Float, travelHeightPx: Float): Float {
        if (travelHeightPx <= 0f) return 0f
        return -dragDeltaY / travelHeightPx
    }

    fun shouldExpandOnRelease(
        currentProgress: Float,
        velocityY: Float,
        flingVelocityThresholdPxPerSec: Float = 480f
    ): Boolean {
        if (velocityY <= -flingVelocityThresholdPxPerSec) return true
        if (velocityY >= flingVelocityThresholdPxPerSec) return false
        return currentProgress >= 0.25f
    }

    fun shouldCollapseOnRelease(
        currentProgress: Float,
        velocityY: Float,
        flingVelocityThresholdPxPerSec: Float = 480f
    ): Boolean {
        if (velocityY >= flingVelocityThresholdPxPerSec) return true
        if (velocityY <= -flingVelocityThresholdPxPerSec) return false
        return currentProgress <= 0.78f
    }

    fun computeSheetTopCornerDp(sheetProgress: Float): Float =
        OtoSheetChoreography.computeSheetTopCornerDp(sheetProgress)

    fun computeBottomNavAlpha(sheetProgress: Float): Float =
        (1f - OtoSheetChoreography.computeBottomNavSlideFraction(sheetProgress)).coerceIn(0f, 1f)
}

internal class MorphBoundsHolder {
    var sheetCoords: LayoutCoordinates? = null
    var miniArtCoords: LayoutCoordinates? = null
    var heroArtCoords: LayoutCoordinates? = null
    var miniMetaCoords: LayoutCoordinates? = null
    var heroMetaCoords: LayoutCoordinates? = null
    private var miniArtCornerPx: Float = 0f
    private var heroArtCornerPx: Float = 0f
    private var heroTitleSp: Float = 21.5f
    private var heroArtistSp: Float = 13.5f
    private var heroCentered: Boolean = false

    var miniRect: MorphRect? = null
    var heroRect: MorphRect? = null
    var miniMetaRect: MorphMetaRect? = null
    var heroMetaRect: MorphMetaRect? = null
    var heroMetaMeasuredWidthPx by mutableIntStateOf(0)

    fun updateSheetCoords(coords: LayoutCoordinates) {
        sheetCoords = coords
        resolveMiniArtIfAttached()
        resolveHeroArtIfAttached()
        resolveMiniMetaIfAttached()
        resolveHeroMetaIfAttached()
    }

    fun updateMiniArt(coords: LayoutCoordinates, cornerPx: Float) {
        miniArtCoords = coords
        miniArtCornerPx = cornerPx
        resolveMiniArtIfAttached()
    }

    fun updateHeroArt(coords: LayoutCoordinates, cornerPx: Float) {
        heroArtCoords = coords
        heroArtCornerPx = cornerPx
        resolveHeroArtIfAttached()
    }

    fun updateMiniMeta(coords: LayoutCoordinates) {
        miniMetaCoords = coords
        resolveMiniMetaIfAttached()
    }

    fun updateHeroMeta(coords: LayoutCoordinates, titleSp: Float, artistSp: Float, centered: Boolean) {
        heroMetaCoords = coords
        heroTitleSp = titleSp
        heroArtistSp = artistSp
        heroCentered = centered
        resolveHeroMetaIfAttached()
    }

    private fun resolveMiniArtIfAttached() {
        val sheet = sheetCoords?.takeIf { it.isAttached } ?: return
        val child = miniArtCoords?.takeIf { it.isAttached } ?: return
        val rect = sheet.localBoundingBoxOf(child, clipBounds = false)
        if (rect.width > 1f && rect.height > 1f) {
            miniRect = MorphRect(rect.left, rect.top, rect.width, miniArtCornerPx)
        }
    }

    private fun resolveHeroArtIfAttached() {
        val sheet = sheetCoords?.takeIf { it.isAttached } ?: return
        val child = heroArtCoords?.takeIf { it.isAttached } ?: return
        val rect = sheet.localBoundingBoxOf(child, clipBounds = false)
        if (rect.width > 1f && rect.height > 1f) {
            heroRect = MorphRect(rect.left, rect.top, rect.width, heroArtCornerPx)
        }
    }

    private fun resolveMiniMetaIfAttached() {
        val sheet = sheetCoords?.takeIf { it.isAttached } ?: return
        val child = miniMetaCoords?.takeIf { it.isAttached } ?: return
        val rect = sheet.localBoundingBoxOf(child, clipBounds = false)
        if (rect.width > 1f && rect.height > 1f) {
            miniMetaRect = MorphMetaRect(
                left = rect.left,
                top = rect.top,
                width = rect.width,
                height = rect.height,
                titleFontSizeSp = 14.5f,
                artistFontSizeSp = 12f,
                centered = false
            )
        }
    }

    private fun resolveHeroMetaIfAttached() {
        val sheet = sheetCoords?.takeIf { it.isAttached } ?: return
        val child = heroMetaCoords?.takeIf { it.isAttached } ?: return
        val rect = sheet.localBoundingBoxOf(child, clipBounds = false)
        if (rect.width > 1f && rect.height > 1f) {
            heroMetaRect = MorphMetaRect(
                left = rect.left,
                top = rect.top,
                width = rect.width,
                height = rect.height,
                titleFontSizeSp = heroTitleSp,
                artistFontSizeSp = heroArtistSp,
                centered = heroCentered
            )
            val roundedW = rect.width.roundToInt()
            if (kotlin.math.abs(roundedW - heroMetaMeasuredWidthPx) > 1) {
                heroMetaMeasuredWidthPx = roundedW
            }
        }
    }
}
