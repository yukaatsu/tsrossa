package com.yuka.musicplayer.ui.views.home

import androidx.compose.runtime.Immutable

@Immutable
internal data class HomeBentoRowMetrics(
    val rowHeightDp: Float,
    val tileGapDp: Float,
    val tileVerticalPaddingDp: Float,
    val tileInnerHeightDp: Float,
    val requiredContentHeightDp: Float
)

internal object BentoGridTokens {
    const val GUTTER_DP = 10f
    const val OUTER_RADIUS_DP = 22f
    const val INNER_PILL_RADIUS_DP = 14f
}

/**
 * Pure-Kotlin layout metrics for Home Bento hero & duo rows so cards and labels
 * never clip across default or elevated system font scales.
 */
internal object HomeBentoMetrics {
    const val TILE_GAP_DP = BentoGridTokens.GUTTER_DP
    const val TILE_VERTICAL_PADDING_DP = 10f
    const val ICON_SIZE_DP = 17f
    const val ICON_TO_COUNT_GAP_DP = 4f
    const val COUNT_LINE_HEIGHT_SP = 20f
    const val LABEL_LINE_HEIGHT_SP = 15f
    const val SAFETY_BUFFER_DP = 8f

    fun computeHeroRowMetrics(fontScale: Float): HomeBentoRowMetrics {
        val safeFontScale = fontScale.coerceIn(0.85f, 1.50f)
        val requiredContent = ICON_SIZE_DP + ICON_TO_COUNT_GAP_DP +
            (COUNT_LINE_HEIGHT_SP + LABEL_LINE_HEIGHT_SP) * safeFontScale
        val minTileHeight = requiredContent + (TILE_VERTICAL_PADDING_DP * 2f) + SAFETY_BUFFER_DP
        val computedRowHeight = (minTileHeight * 2f + TILE_GAP_DP).coerceAtLeast(176f)
        val actualTileInner = (computedRowHeight - TILE_GAP_DP) * 0.5f - (TILE_VERTICAL_PADDING_DP * 2f)
        return HomeBentoRowMetrics(
            rowHeightDp = computedRowHeight,
            tileGapDp = TILE_GAP_DP,
            tileVerticalPaddingDp = TILE_VERTICAL_PADDING_DP,
            tileInnerHeightDp = actualTileInner,
            requiredContentHeightDp = requiredContent
        )
    }

    fun computeBentoDuoRowHeightDp(fontScale: Float): Float {
        val safeFontScale = fontScale.coerceIn(0.85f, 1.50f)
        return (68f + 60f * safeFontScale).coerceAtLeast(128f)
    }
}
