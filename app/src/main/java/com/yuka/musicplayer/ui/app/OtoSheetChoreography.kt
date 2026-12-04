package com.yuka.musicplayer.ui.app

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.layout.LayoutCoordinates
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.views.player.NowPlayingLayoutMetrics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt

internal data class MorphRect(
    val left: Float,
    val top: Float,
    val size: Float,
    val cornerRadiusPx: Float
)

internal data class MorphArtworkFrame(
    val centerX: Float,
    val centerY: Float,
    val scale: Float,
    val cornerRadiusPx: Float,
    val visible: Boolean
)

@Immutable
internal data class MorphMetaRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val titleFontSizeSp: Float,
    val artistFontSizeSp: Float,
    val centered: Boolean
)

@Immutable
internal data class MorphMetaFrame(
    val left: Float,
    val top: Float,
    val width: Float,
    val titleFontSizeSp: Float,
    val artistFontSizeSp: Float,
    val textAlignFraction: Float,
    val visible: Boolean
)

@Immutable
internal data class MiniPlayExitFrame(
    val alpha: Float,
    val translationXPx: Float,
    val counterTranslationYPx: Float,
    val visible: Boolean
)

@Immutable
internal data class SettleMotionSpec(
    val durationMs: Int,
    val useQuinticFlingCurve: Boolean
)

/**
 * Plain non-state reference holder for pointer coordinate mapping, preventing Compose
 * snapshot invalidation storms inside onGloballyPositioned callbacks.
 */
internal class LayoutCoordsRef(var value: LayoutCoordinates? = null)

/**
 * Exact 1:1 pure-Kotlin translation of Oto Music 5.1.8 PlayerSheet & MiniPlayerFragment
 * expansion/collapse choreography plus Round 07 shared metadata morph & docked chrome sync.
 */
internal object OtoSheetChoreography {
    const val COLLAPSED_SHEET_CORNER_DP = 18f // Oto Music dimen/af2

    fun remapClamped(
        value: Float,
        inStart: Float,
        inEnd: Float,
        outStart: Float,
        outEnd: Float
    ): Float {
        if (inEnd == inStart) return outEnd
        val t = ((value - inStart) / (inEnd - inStart)).coerceIn(0f, 1f)
        return outStart + (outEnd - outStart) * t
    }

    /** Oto Music ιޯ.ä: DecelerateInterpolator(1.0f) */
    fun decelerate1(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return 1f - (1f - c) * (1f - c)
    }

    /** Oto Music aۡ.å: DecelerateInterpolator(0.93f) */
    fun decelerate093(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return (1.0 - (1.0 - c).pow(2.0 * 0.93)).toFloat()
    }

    /** Oto Music ιޯ.ȧ: AccelerateDecelerateInterpolator */
    fun accelerateDecelerate(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return (cos((c + 1f) * PI) / 2.0 + 0.5).toFloat()
    }

    /** Oto Music ViewDragHelper.sQuinticInterpolator: (t - 1)^5 + 1 */
    fun quinticOut(t: Float): Float {
        val u = t.coerceIn(0f, 1f) - 1f
        return u * u * u * u * u + 1f
    }

    val OtoQuinticOutEasing: Easing = Easing { t -> quinticOut(t) }

    /**
     * Smooth deceleration curve for programmatic/tap-to-open sheet expansion so early frames
     * visibly travel from the bottom edge rather than jumping most of the screen on Frame 1.
     */
    val TapSheetEasing: Easing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1f)

    /**
     * Oto-calibrated settle duration in ms: fast flings finish crisply (~160..320ms),
     * slow drags or taps glide cleanly (~350ms), clamped to 160..420ms.
     */
    fun computeSettleDurationMs(
        currentProgress: Float,
        targetProgress: Float,
        velocityYPxPerSec: Float,
        travelHeightPx: Float,
        @Suppress("UNUSED_PARAMETER") screenWidthPx: Float = 1080f
    ): Int {
        val deltaP = abs(targetProgress - currentProgress)
        if (deltaP < 1e-4f) return 0
        val safeTravel = travelHeightPx.coerceAtLeast(1f)
        val distance = safeTravel * deltaP
        val absVel = abs(velocityYPxPerSec)
        val rawMs = if (absVel >= 300f) {
            ((distance / absVel) * 350f).toInt()
        } else {
            ((deltaP + 1f) * 175f).toInt()
        }
        return rawMs.coerceIn(160, 420)
    }

    /**
     * Distinguishes momentum touch flings (OtoQuinticOutEasing) from programmatic clicks
     * or slow release drags (OtoMotion.EmphasizedDecelerate) so click-to-play visibly glides
     * rather than front-loading 94% of travel into stalled frame 1.
     */
    fun selectSettleMotionSpec(
        currentProgress: Float,
        targetProgress: Float,
        velocityYPxPerSec: Float,
        travelHeightPx: Float
    ): SettleMotionSpec {
        val deltaP = abs(targetProgress - currentProgress)
        if (deltaP < 1e-4f) return SettleMotionSpec(durationMs = 0, useQuinticFlingCurve = false)
        val absVel = abs(velocityYPxPerSec)
        if (absVel >= 300f) {
            val safeTravel = travelHeightPx.coerceAtLeast(1f)
            val distance = safeTravel * deltaP
            val flingMs = ((distance / absVel) * 350f).toInt().coerceIn(160, 320)
            return SettleMotionSpec(durationMs = flingMs, useQuinticFlingCurve = true)
        }
        val expanding = targetProgress >= currentProgress
        val tapMs = if (expanding) {
            (380f * deltaP).roundToInt().coerceIn(220, 380)
        } else {
            (320f * deltaP).roundToInt().coerceIn(200, 320)
        }
        return SettleMotionSpec(durationMs = tapMs, useQuinticFlingCurve = false)
    }

    /** Background cross-fade across initial 0..0.25 drag before morph peaks */
    fun computeSheetSurfaceBlend(p: Float): Float =
        remapClamped(p, 0f, 0.25f, 0f, 1f)

    /** cܼ.â: Sheet top corner radius morphs linearly 18dp -> 0dp across 0..1 */
    fun computeSheetTopCornerDp(p: Float): Float =
        remapClamped(p, 0f, 1f, COLLAPSED_SHEET_CORNER_DP, 0f)

    /** cܻ.a̖: Backdrop dim scrim fades in across 0..0.50 */
    fun computeBackdropScrimAlpha(p: Float, maxAlpha: Float = 0.55f): Float =
        remapClamped(p, 0f, 0.50f, 0f, maxAlpha)

    /** cަ.a̖: BottomNavigationBar slides down 100% of its height across 0..0.30 */
    fun computeBottomNavSlideFraction(p: Float): Float =
        remapClamped(p, 0f, 0.30f, 0f, 1f)

    /** Combines Now Playing sheet slide with Settings/Search docked visibility fade/slide */
    fun computeDockedChromeOffsetY(
        sheetProgress: Float,
        dockedVisibility: Float,
        navBarHeightPx: Float
    ): Float {
        val sheetSlide = computeBottomNavSlideFraction(sheetProgress)
        val routeHide = 1f - dockedVisibility.coerceIn(0f, 1f)
        return maxOf(sheetSlide, routeHide) * navBarHeightPx.coerceAtLeast(0f)
    }

    /** MiniPlayerFragment.a̖: Top 1.5dp progress bar vanishes in first 1% */
    fun computeMiniProgressAlpha(p: Float): Float =
        remapClamped(p, 0f, 0.01f, 1f, 0f)

    /** aۡ.smali:446: MiniPlayer title, artist, and buttons vanish in first 8% */
    fun computeMiniContentAlpha(p: Float): Float =
        remapClamped(p, 0f, 0.08f, 1f, 0f)

    /** MiniPlayer action buttons fade rapidly (0..0.14) while Art+Title+Artist morph upward */
    fun computeMiniControlsAlpha(p: Float): Float =
        remapClamped(p, 0f, 0.14f, 1f, 0f)

    /**
     * Pure horizontal MiniPlayer Play/Pause choreography (0..0.25):
     * - Expanding (swipe-up): slides purely left -> right (`0 -> +maxSlideRightPx`) while fading out.
     * - Collapsing (swipe-down): slides purely right -> left (`+maxSlideRightPx -> 0`) while fading in.
     * [counterTranslationYPx] cancels sheet `translationY = (1 - p) * travelHeightPx` so vertical
     * screen position stays locked at 0px drift throughout the transition.
     */
    fun computeMiniPlayExitFrame(
        p: Float,
        maxSlideRightPx: Float,
        travelHeightPx: Float
    ): MiniPlayExitFrame {
        val clamped = p.coerceIn(0f, 1f)
        val visible = clamped > 0.0005f && clamped < 0.25f
        val t = remapClamped(clamped, 0f, 0.25f, 0f, 1f)
        return MiniPlayExitFrame(
            alpha = (1f - t).coerceIn(0f, 1f),
            translationXPx = maxSlideRightPx.coerceAtLeast(0f) * t,
            counterTranslationYPx = clamped * travelHeightPx.coerceAtLeast(0f),
            visible = visible
        )
    }

    /** aۡ.smali:467: Now Playing chrome fades in with AccelDecel across 0.30..0.90 */
    fun computeNowPlayingChromeAlpha(p: Float): Float =
        accelerateDecelerate(remapClamped(p, 0.30f, 0.90f, 0f, 1f))

    /** aۡ.smali:536-690: Screen-coherent linear-in-p Artwork Morph (42.5dp -> HeroArt)
     *  so drag follows finger 1:1 monotonically and tap/fling easing applies cleanly ONCE. */
    fun computeMorphArtworkFrame(
        p: Float,
        mini: MorphRect,
        hero: MorphRect
    ): MorphArtworkFrame {
        val clamped = p.coerceIn(0f, 1f)
        val visible = clamped > 0.0005f && clamped < 0.9995f
        val safeHeroSize = hero.size.coerceAtLeast(1f)
        val minScale = (mini.size / safeHeroSize).coerceIn(0.05f, 1f)

        val miniCx = mini.left + mini.size * 0.5f
        val miniCy = mini.top + mini.size * 0.5f
        val heroCx = hero.left + hero.size * 0.5f
        val heroCy = hero.top + hero.size * 0.5f
        val cx = miniCx + (heroCx - miniCx) * clamped
        val cy = miniCy + (heroCy - miniCy) * clamped

        val scale = minScale + (1f - minScale) * clamped

        val startCornerUnscaled = mini.cornerRadiusPx / minScale
        val cornerPx = startCornerUnscaled + (hero.cornerRadiusPx - startCornerUnscaled) * clamped

        return MorphArtworkFrame(
            centerX = cx,
            centerY = cy,
            scale = scale,
            cornerRadiusPx = cornerPx.coerceAtLeast(0f),
            visible = visible
        )
    }

    /** Coherent Title + Artist shared-element morph synchronized linearly with artwork flight */
    fun computeMorphMetaFrame(
        p: Float,
        mini: MorphMetaRect,
        hero: MorphMetaRect
    ): MorphMetaFrame {
        val clamped = p.coerceIn(0f, 1f)
        val visible = clamped > 0.0005f && clamped < 0.9995f

        val left = mini.left + (hero.left - mini.left) * clamped
        val top = mini.top + (hero.top - mini.top) * clamped
        val width = mini.width + (hero.width - mini.width) * clamped
        val titleSp = mini.titleFontSizeSp + (hero.titleFontSizeSp - mini.titleFontSizeSp) * clamped
        val artistSp = mini.artistFontSizeSp + (hero.artistFontSizeSp - mini.artistFontSizeSp) * clamped
        val alignFraction = if (hero.centered) remapClamped(clamped, 0.20f, 0.85f, 0f, 1f) else 0f

        return MorphMetaFrame(
            left = left,
            top = top,
            width = width.coerceAtLeast(1f),
            titleFontSizeSp = titleSp,
            artistFontSizeSp = artistSp,
            textAlignFraction = alignFraction,
            visible = visible
        )
    }

    /**
     * Collision-safe reversible vertical trajectory for portrait metadata morphing:
     * Keeps title & artist below the growing artwork (`artBottom + clearancePx`) throughout
     * the horizontal overlap zone while smoothly returning exact endpoints at `p = 0f` and `p = 1f`.
     */
    fun computeCollisionSafeMorphMetaTop(
        p: Float,
        miniMeta: MorphMetaRect,
        heroMeta: MorphMetaRect,
        artFrame: MorphArtworkFrame,
        heroArtSizePx: Float,
        clearancePx: Float
    ): Float {
        val clamped = p.coerceIn(0f, 1f)
        val linearTop = miniMeta.top + (heroMeta.top - miniMeta.top) * clamped
        if (clamped <= 0.0001f || clamped >= 0.9999f || heroMeta.top <= miniMeta.top) return linearTop
        val artHalf = heroArtSizePx * artFrame.scale * 0.5f
        val artRight = artFrame.centerX + artHalf
        val artBottom = artFrame.centerY + artHalf
        val metaLeft = miniMeta.left + (heroMeta.left - miniMeta.left) * clamped
        val safeClearance = clearancePx.coerceAtLeast(1f)
        val horizontalPenetration = artRight - metaLeft
        if (horizontalPenetration <= 0f) return linearTop

        val overlapFactor = (horizontalPenetration / (safeClearance * 0.5f)).coerceIn(0f, 1f)
        val safeFloor = artBottom + safeClearance
        val pushedTop = maxOf(linearTop, safeFloor)
        val blended = linearTop + (pushedTop - linearTop) * overlapFactor
        return blended.coerceAtMost(heroMeta.top)
    }

    /** Geometric fallback hero bounds used before TrackView completes its first layout pass */
    fun estimateDefaultHeroBounds(
        sheetWidthPx: Float,
        sheetHeightPx: Float,
        statusBarTopPx: Float,
        heroWidthFraction: Float,
        heroCornerPx: Float
    ): MorphRect {
        val size = (sheetWidthPx * heroWidthFraction)
            .coerceAtMost(sheetHeightPx * 0.42f)
            .coerceAtLeast(120f)
        val left = (sheetWidthPx - size) * 0.5f
        val top = statusBarTopPx + sheetHeightPx * 0.11f
        return MorphRect(left = left, top = top, size = size, cornerRadiusPx = heroCornerPx)
    }

    /** Unified fallback hero bounds matching NowPlayingLayoutMetrics */
    fun estimateHeroBounds(
        sheetWidthPx: Float,
        sheetHeightPx: Float,
        statusBarTopPx: Float,
        density: Float
    ): MorphRect {
        val safeDensity = density.coerceAtLeast(0.5f)
        val spec = NowPlayingLayoutMetrics.computeHeroArtSpec(
            screenWidthDp = sheetWidthPx / safeDensity,
            screenHeightDp = sheetHeightPx / safeDensity
        )
        val sizePx = (spec.sizeDp * safeDensity).coerceAtLeast(120f)
        val cornerPx = (spec.cornerRadiusDp * safeDensity).coerceAtLeast(0f)
        val left = (sheetWidthPx - sizePx) * 0.5f
        val top = statusBarTopPx + sheetHeightPx * 0.11f
        return MorphRect(left = left, top = top, size = sizePx, cornerRadiusPx = cornerPx)
    }
}

/**
 * Tracks true pointer movement in window/screen coordinates so vertical drag deltas never
 * oscillate when the host composable translates under the pointer.
 */
internal class RawWindowDragTracker {
    private var lastWindowY: Float = 0f
    var cumulativeDeltaY: Float = 0f
        private set

    fun start(windowY: Float) {
        lastWindowY = windowY
        cumulativeDeltaY = 0f
    }

    fun update(windowY: Float): Float {
        val delta = windowY - lastWindowY
        lastWindowY = windowY
        cumulativeDeltaY += delta
        return delta
    }
}
