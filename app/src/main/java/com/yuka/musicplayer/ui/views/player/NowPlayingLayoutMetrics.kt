package com.yuka.musicplayer.ui.views.player

import androidx.compose.runtime.Immutable

@Immutable
internal data class HeroArtSpec(
    val sizeDp: Float,
    val cornerRadiusDp: Float,
    val horizontalPaddingDp: Float
)

@Immutable
internal data class PortraitStageVerticalSpec(
    val artTopDp: Float,
    val artToMetaGapDp: Float,
    val metadataHeightDp: Float,
    val metaToControlsGapDp: Float,
    val controlSectionSpacingDp: Float,
    val bottomPaddingDp: Float,
    val lyricsHeaderTopDp: Float
)

@Immutable
internal data class NowPlayingControlMetrics(
    val topBarButtonDp: Float = 38f,
    val topBarIconDp: Float = 20f,
    val playSizeDp: Float = 68f,
    val playIconDp: Float = 26f,
    val skipSizeDp: Float = 48f,
    val skipIconDp: Float = 20f,
    val modeButtonDp: Float = 40f,
    val modeIconDp: Float = 18f,
    val bottomRowHeightDp: Float = 50f,
    val volumeStepButtonDp: Float = 38f,
    val volumeIconDp: Float = 16f,
    val utilityIconDp: Float = 20f,
    val titleFontSizeSp: Float = 22f,
    val artistFontSizeSp: Float = 15f,
    val centeredMetadata: Boolean = false,
    val sectionSpacingDp: Float = 18f
)

/**
 * Single source of truth for the unified Now Playing layout metrics,
 * compact-screen artwork sizing, and USB DAC header name sanitization.
 */
internal object NowPlayingLayoutMetrics {

    private val DAC_NOISE_PATTERNS = listOf(
        Regex("\\bUSB\\s*2\\.0\\s*Audio\\b", RegexOption.IGNORE_CASE),
        Regex("\\bUSB\\s*Audio\\b", RegexOption.IGNORE_CASE),
        Regex("\\bHIFI\\s*AUDIO\\b", RegexOption.IGNORE_CASE),
        Regex("\\bHi-Res\\s*Audio\\b", RegexOption.IGNORE_CASE),
        Regex("\\b384\\s*kHz\\b", RegexOption.IGNORE_CASE),
        Regex("\\b32-?bit\\b", RegexOption.IGNORE_CASE),
        Regex("\\bDongle\\b", RegexOption.IGNORE_CASE)
    )
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val EDGE_PUNCT_CHARS = charArrayOf('-', '_', '/', ' ')

    private val UNIFIED_CONTROL_METRICS = NowPlayingControlMetrics()

    fun controlMetrics(): NowPlayingControlMetrics = UNIFIED_CONTROL_METRICS

    fun computeHeroArtSpec(
        screenWidthDp: Float,
        screenHeightDp: Float
    ): HeroArtSpec {
        val safeW = screenWidthDp.coerceAtLeast(240f)
        val safeH = screenHeightDp.coerceAtLeast(480f)
        val usableH = (safeH - 64f).coerceAtLeast(420f)
        val controlsDp = estimateControlsBlockHeightDp()
        val topAndChromeGapsDp = 54f + 22f
        val availableArtH = (usableH - topAndChromeGapsDp - controlsDp).coerceAtLeast(156f)

        val sidePad = 24f
        val maxWidthArt = ((safeW - sidePad * 2f) * 0.92f).coerceIn(156f, 360f)
        val size = minOf(maxWidthArt, availableArtH)
        return HeroArtSpec(
            sizeDp = size,
            cornerRadiusDp = 24f,
            horizontalPaddingDp = sidePad
        )
    }

    /**
     * Exact analytical vertical height budget (dp) of the unified portrait controls stack
     * (Metadata + Scrubber/Badge + Transport + 50dp Bottom Utility/Volume Row).
     */
    fun estimateControlsBlockHeightDp(): Float {
        val m = UNIFIED_CONTROL_METRICS
        val metadataRow = 52f
        val scrubberWithBadge = 50f
        val transport = m.playSizeDp
        val bottomRow = m.bottomRowHeightDp + 4f // top padding
        val gaps = m.sectionSpacingDp * 3f
        return metadataRow + scrubberWithBadge + transport + bottomRow + gaps
    }

    /**
     * Distributes portrait vertical surplus primarily across lower controls below the scrubber
     * (Seek Bar <-> Transport <-> Volume/Utility Row) so Title/Artist sits tightly above the Seek Bar
     * while Lyrics mode keeps generous, stable viewport height.
     */
    fun computePortraitStageLayout(
        stageHeightDp: Float,
        artSizeDp: Float,
        metadataHeightDp: Float = 52f,
        lowerControlsBaseHeightDp: Float = 208f
    ): PortraitStageVerticalSpec {
        val m = UNIFIED_CONTROL_METRICS
        val baseTopDp = 6f
        val baseArtToMetaDp = 12f
        val baseMetaToControlsDp = 8f
        val baseBottomPadDp = 10f
        val baseFrameOverheadDp = baseTopDp + baseArtToMetaDp + baseMetaToControlsDp + baseBottomPadDp
        val surplusDp = (stageHeightDp - artSizeDp - metadataHeightDp - lowerControlsBaseHeightDp - baseFrameOverheadDp)
            .coerceAtLeast(0f)

        val controlSectionSpacingDp = m.sectionSpacingDp + (surplusDp * 0.24f).coerceAtMost(22f)
        val bottomPaddingDp = baseBottomPadDp + (surplusDp * 0.20f).coerceAtMost(24f)
        val metaToControlsGapDp = baseMetaToControlsDp + (surplusDp * 0.03f).coerceAtMost(4f)
        val artToMetaGapDp = baseArtToMetaDp + (surplusDp * 0.08f).coerceAtMost(8f)
        val absorbedDp = (controlSectionSpacingDp - m.sectionSpacingDp) * 2f +
            (bottomPaddingDp - baseBottomPadDp) +
            (metaToControlsGapDp - baseMetaToControlsDp) +
            (artToMetaGapDp - baseArtToMetaDp)
        val artTopDp = baseTopDp + (surplusDp - absorbedDp).coerceAtLeast(0f)

        return PortraitStageVerticalSpec(
            artTopDp = artTopDp,
            artToMetaGapDp = artToMetaGapDp,
            metadataHeightDp = metadataHeightDp,
            metaToControlsGapDp = metaToControlsGapDp,
            controlSectionSpacingDp = controlSectionSpacingDp,
            bottomPaddingDp = bottomPaddingDp,
            lyricsHeaderTopDp = 4f
        )
    }

    fun sanitizeDacDisplayName(rawName: String, isDacConnected: Boolean): String {
        if (!isDacConnected) return "No USB DAC"
        var cleaned = rawName.trim()
        if (cleaned.isEmpty()) return "USB DAC"
        for (pattern in DAC_NOISE_PATTERNS) {
            cleaned = pattern.replace(cleaned, " ")
        }
        cleaned = MULTI_SPACE_REGEX.replace(cleaned, " ").trim(*EDGE_PUNCT_CHARS)
        return cleaned.ifEmpty { "USB DAC" }
    }
}
