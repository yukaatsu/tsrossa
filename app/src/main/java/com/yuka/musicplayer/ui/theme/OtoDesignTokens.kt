package com.yuka.musicplayer.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp

/**
 * Shape & dimension constants extracted from Oto Music 5.1.8 drawables and layouts.
 */
object OtoRadii {
    val DragHandleWidth = 36.dp
    val DragHandleHeight = 4.dp
    val PlayerSheetTop = 18.dp
    val CardGroup = 24.dp
    val SheetTop = 28.dp
    val QueueSheetTop = 32.dp
    val GroupedOuter = 20.dp
    val GroupedInner = 8.dp
    val GroupedGap = 2.dp
}

private val GroupedShapeSingle = RoundedCornerShape(OtoRadii.GroupedOuter)
private val GroupedShapeTop = RoundedCornerShape(
    topStart = OtoRadii.GroupedOuter,
    topEnd = OtoRadii.GroupedOuter,
    bottomStart = OtoRadii.GroupedInner,
    bottomEnd = OtoRadii.GroupedInner
)
private val GroupedShapeMiddle = RoundedCornerShape(OtoRadii.GroupedInner)
private val GroupedShapeBottom = RoundedCornerShape(
    topStart = OtoRadii.GroupedInner,
    topEnd = OtoRadii.GroupedInner,
    bottomStart = OtoRadii.GroupedOuter,
    bottomEnd = OtoRadii.GroupedOuter
)

/**
 * Position of an item inside a Material 3 Expressive grouped card stack
 * matching Oto Music res/drawable/{h1,kb,kc,kd}.xml corner radii (20.dp outer / 8.dp inner).
 */
enum class GroupedCardPosition {
    SINGLE,
    TOP,
    MIDDLE,
    BOTTOM
}

fun resolveGroupedPosition(index: Int, totalCount: Int): GroupedCardPosition = when {
    totalCount <= 1 -> GroupedCardPosition.SINGLE
    index <= 0 -> GroupedCardPosition.TOP
    index >= totalCount - 1 -> GroupedCardPosition.BOTTOM
    else -> GroupedCardPosition.MIDDLE
}

fun otoGroupedCardShape(position: GroupedCardPosition): RoundedCornerShape = when (position) {
    GroupedCardPosition.SINGLE -> GroupedShapeSingle
    GroupedCardPosition.TOP -> GroupedShapeTop
    GroupedCardPosition.MIDDLE -> GroupedShapeMiddle
    GroupedCardPosition.BOTTOM -> GroupedShapeBottom
}

/**
 * Motion timing and easing curves extracted from Oto Music 5.1.8 animators, interpolators, and widgets.
 * Serves as the single source of truth across all 5 animation tiers in tsrossa.
 */
object OtoMotion {
    // Exact Easing Curves verified from Oto Music 5.1.8 (ιޯ.smali & res/interpolator/*)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.0f)
    val EmphasizedAccelerate = CubicBezierEasing(0.30f, 0.0f, 0.80f, 0.15f)
    val StandardEmphasized = CubicBezierEasing(0.20f, 0.0f, 0.0f, 1.0f)

    // Tier 1: Micro-feedback (icon swap, chips, toggles, ripples)
    const val MicroEnterMs = 160
    const val MicroExitMs = 120
    const val TextCrossfadeMs = 150
    val TactileSpring = spring<Float>(dampingRatio = 0.78f, stiffness = 580f)

    // Tier 2: Top-level Tab Switch (Home / Songs / Folders / Playlists)
    const val TabSwitchMs = 240

    // Tier 3: Hierarchical Drilldown (Folders, Playlist Detail, Settings Subpage, Search Drilldown)
    const val DrilldownEnterMs = 260
    const val DrilldownExitMs = 200

    // Tier 4: Overlays (Drawer, BottomSheet, Global Search, Dialogs)
    const val OverlayEnterMs = 250
    const val OverlayExitMs = 190
    const val NavBarEnterMs = 250
    const val NavBarExitMs = 190
    const val PopupEnterMs = 170
    const val PopupExitMs = 130
    const val SheetEnterMs = 280
    const val SheetExitMs = 210
    const val DrawerEnterMs = 280
    const val DrawerExitMs = 220
    val SheetSettleSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 420f)

    // Tier 5: Oto Music PlayerSheet (MiniPlayer <-> Now Playing)
    const val PlayerSheetExpandMs = 320
    const val PlayerSheetCollapseMs = 280
    val PlayerSheetSpring = spring<Float>(dampingRatio = 0.92f, stiffness = 360f)

    fun drilldownTransition(forward: Boolean): ContentTransform {
        val enterSlide = slideInHorizontally(
            animationSpec = tween(durationMillis = DrilldownEnterMs, easing = StandardEmphasized)
        ) { width -> if (forward) (width * 0.14f).toInt() else -(width * 0.08f).toInt() }
        val exitSlide = slideOutHorizontally(
            animationSpec = tween(durationMillis = DrilldownExitMs, easing = StandardEmphasized)
        ) { width -> if (forward) -(width * 0.08f).toInt() else (width * 0.14f).toInt() }
        return ContentTransform(
            targetContentEnter = enterSlide + fadeIn(tween(durationMillis = 220, easing = EmphasizedDecelerate)),
            initialContentExit = exitSlide + fadeOut(tween(durationMillis = 140, easing = EmphasizedAccelerate)),
            targetContentZIndex = if (forward) 1f else 0f,
            sizeTransform = null
        )
    }

    fun drilldownHeaderTransition(forward: Boolean): ContentTransform {
        val enterSlide = slideInHorizontally(
            animationSpec = tween(durationMillis = DrilldownEnterMs, easing = StandardEmphasized)
        ) { width -> if (forward) (width * 0.10f).toInt() else -(width * 0.06f).toInt() }
        val exitSlide = slideOutHorizontally(
            animationSpec = tween(durationMillis = DrilldownExitMs, easing = StandardEmphasized)
        ) { width -> if (forward) -(width * 0.06f).toInt() else (width * 0.10f).toInt() }
        return ContentTransform(
            targetContentEnter = enterSlide + fadeIn(tween(durationMillis = 200, easing = EmphasizedDecelerate)),
            initialContentExit = exitSlide + fadeOut(tween(durationMillis = 130, easing = EmphasizedAccelerate)),
            targetContentZIndex = if (forward) 1f else 0f,
            sizeTransform = null
        )
    }

    fun overlayDrilldownEnter(): EnterTransition =
        slideInHorizontally(
            initialOffsetX = { (it * 0.14f).toInt() },
            animationSpec = tween(durationMillis = DrilldownEnterMs, easing = StandardEmphasized)
        ) + fadeIn(animationSpec = tween(durationMillis = 220, easing = EmphasizedDecelerate))

    fun overlayDrilldownExit(): ExitTransition =
        slideOutHorizontally(
            targetOffsetX = { (it * 0.14f).toInt() },
            animationSpec = tween(durationMillis = DrilldownExitMs, easing = StandardEmphasized)
        ) + fadeOut(animationSpec = tween(durationMillis = 140, easing = EmphasizedAccelerate))

    fun microFadeScaleTransition(initialScale: Float = 0.96f): ContentTransform {
        return ContentTransform(
            targetContentEnter = fadeIn(tween(MicroEnterMs, easing = StandardEmphasized)) +
                scaleIn(initialScale = initialScale, animationSpec = tween(MicroEnterMs, easing = StandardEmphasized)),
            initialContentExit = fadeOut(tween(MicroExitMs, easing = EmphasizedAccelerate)) +
                scaleOut(targetScale = initialScale, animationSpec = tween(MicroExitMs, easing = EmphasizedAccelerate)),
            sizeTransform = null
        )
    }

    fun overlayFadeScaleEnter(): EnterTransition =
        fadeIn(tween(OverlayEnterMs, easing = EmphasizedDecelerate)) +
            scaleIn(initialScale = 0.96f, animationSpec = tween(OverlayEnterMs, easing = EmphasizedDecelerate))

    fun overlayFadeScaleExit(): ExitTransition =
        fadeOut(tween(OverlayExitMs, easing = EmphasizedAccelerate)) +
            scaleOut(targetScale = 0.97f, animationSpec = tween(OverlayExitMs, easing = EmphasizedAccelerate))
}

@Immutable
data class OtoSeedPalette(
    val name: String,
    val lightHex: String,
    val darkHex: String
)

/**
 * 6 curated Material You seed palettes extracted from Oto Music values-v31 & values-night-v31.
 */
val OtoCuratedPalettes: List<OtoSeedPalette> = listOf(
    OtoSeedPalette(name = "Steel Blue", lightHex = "#415F91", darkHex = "#AAC7FF"),
    OtoSeedPalette(name = "Sage", lightHex = "#4C662B", darkHex = "#B1D18A"),
    OtoSeedPalette(name = "Plum", lightHex = "#8C4A60", darkHex = "#E8B6EF"),
    OtoSeedPalette(name = "Ochre", lightHex = "#6D5E0F", darkHex = "#DBC66E"),
    OtoSeedPalette(name = "Terracotta", lightHex = "#8F4C38", darkHex = "#FFB5A0"),
    OtoSeedPalette(name = "Teal Rose", lightHex = "#006874", darkHex = "#FFB0C8")
)

val OtoShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
