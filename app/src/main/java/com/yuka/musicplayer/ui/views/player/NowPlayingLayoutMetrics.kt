package com.yuka.musicplayer.ui.views.player

import androidx.compose.runtime.Immutable
import com.yuka.musicplayer.ui.theme.NowPlayingStyle

internal enum class NowPlayingTransportStyle {
    EDITORIAL_FRAMELESS,
    MIST_POWERAMP_RING,
    MATERIAL_EXPRESSIVE_TILES
}

internal enum class NowPlayingDockStyle {
    EDITORIAL_GHOST_CHIPS,
    MIST_GLASS_CONSOLE_PADS,
    MATERIAL_MID_RIBBON
}

internal enum class NowPlayingBadgePlacement {
    INLINE_METADATA_RIGHT,
    ARTWORK_BOTTOM_OVERLAY,
    ARTWORK_TOP_RIGHT_OVERLAY
}

internal enum class NowPlayingUtilityPlacement {
    BOTTOM_LABELED_PILLS,
    BOTTOM_CONSOLE_PADS,
    MID_SCREEN_UNDER_ART_RIBBON
}

internal enum class NowPlayingSurfaceArchitecture {
    FULL_BLEED_EDITORIAL_BLUR,
    LIVING_AURORA_PRO_DECK,
    SOLID_M3_SPLIT_CARD_DECK
}

@Immutable
internal data class HeroArtSpec(
    val sizeDp: Float,
    val cornerRadiusDp: Float,
    val horizontalPaddingDp: Float
)

@Immutable
internal data class NowPlayingControlMetrics(
    val topBarButtonDp: Float,
    val topBarIconDp: Float,
    val playWidthDp: Float,
    val playHeightDp: Float,
    val playIconDp: Float,
    val playCornerPlayingDp: Float,
    val playCornerPausedDp: Float,
    val skipWidthDp: Float,
    val skipHeightDp: Float,
    val skipCornerDp: Float,
    val skipIconDp: Float,
    val modeButtonDp: Float,
    val modeIconDp: Float,
    val volumeCapsuleHeightDp: Float,
    val volumeStepButtonDp: Float,
    val volumeIconDp: Float,
    val dockButtonHeightDp: Float,
    val dockIconDp: Float,
    val useLabeledEditorialChips: Boolean,
    val titleFontSizeSp: Float,
    val artistFontSizeSp: Float,
    val centeredMetadata: Boolean,
    val sectionSpacingDp: Float,
    val transportStyle: NowPlayingTransportStyle,
    val dockStyle: NowPlayingDockStyle,
    val badgePlacement: NowPlayingBadgePlacement,
    val utilityPlacement: NowPlayingUtilityPlacement,
    val surfaceArchitecture: NowPlayingSurfaceArchitecture
)

/**
 * Single source of truth for high-density Now Playing artwork sizing (eliminating empty dead void),
 * 3 radically distinct player architectures (Oto Studio, Poweramp Pro, Lark M3E),
 * and editorial DAC header sanitization.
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

    fun computeHeroArtSpec(
        screenWidthDp: Float,
        screenHeightDp: Float,
        style: NowPlayingStyle
    ): HeroArtSpec {
        val safeW = screenWidthDp.coerceAtLeast(240f)
        val safeH = screenHeightDp.coerceAtLeast(480f)
        val usableH = (safeH - 64f).coerceAtLeast(420f)
        val controlsDp = estimateControlsBlockHeightDp(style)
        val midRibbonDp = if (style == NowPlayingStyle.MATERIAL_YOU) 52f else 0f
        val topAndChromeGapsDp = when (style) {
            NowPlayingStyle.MATERIAL_YOU -> 42f + 24f
            else -> 44f + 26f
        }
        val availableArtH = (usableH - topAndChromeGapsDp - controlsDp - midRibbonDp).coerceAtLeast(156f)

        return when (style) {
            NowPlayingStyle.EDITORIAL_BLUR -> {
                val sidePad = 22f
                val maxWidthArt = (safeW - sidePad * 2f).coerceAtLeast(156f)
                val size = minOf(maxWidthArt, availableArtH, 348f)
                HeroArtSpec(
                    sizeDp = size,
                    cornerRadiusDp = 18f,
                    horizontalPaddingDp = sidePad
                )
            }
            NowPlayingStyle.MIST -> {
                val sidePad = 24f
                val maxWidthArt = (safeW - sidePad * 2f).coerceAtLeast(156f)
                val size = minOf(maxWidthArt, availableArtH, 336f)
                HeroArtSpec(
                    sizeDp = size,
                    cornerRadiusDp = 26f,
                    horizontalPaddingDp = sidePad
                )
            }
            NowPlayingStyle.MATERIAL_YOU -> {
                val sidePad = 20f
                val maxWidthArt = (safeW - sidePad * 2f).coerceAtLeast(156f)
                val size = minOf(maxWidthArt, availableArtH, 328f)
                HeroArtSpec(
                    sizeDp = size,
                    cornerRadiusDp = 28f,
                    horizontalPaddingDp = sidePad
                )
            }
        }
    }

    fun controlMetricsFor(style: NowPlayingStyle): NowPlayingControlMetrics {
        return when (style) {
            NowPlayingStyle.EDITORIAL_BLUR -> NowPlayingControlMetrics(
                topBarButtonDp = 40f,
                topBarIconDp = 22f,
                playWidthDp = 68f,
                playHeightDp = 68f,
                playIconDp = 31f,
                playCornerPlayingDp = 22f,
                playCornerPausedDp = 34f,
                skipWidthDp = 48f,
                skipHeightDp = 48f,
                skipCornerDp = 24f,
                skipIconDp = 28f,
                modeButtonDp = 38f,
                modeIconDp = 19f,
                volumeCapsuleHeightDp = 38f,
                volumeStepButtonDp = 30f,
                volumeIconDp = 16f,
                dockButtonHeightDp = 36f,
                dockIconDp = 15f,
                useLabeledEditorialChips = true,
                titleFontSizeSp = 22f,
                artistFontSizeSp = 14f,
                centeredMetadata = false,
                sectionSpacingDp = 11f,
                transportStyle = NowPlayingTransportStyle.EDITORIAL_FRAMELESS,
                dockStyle = NowPlayingDockStyle.EDITORIAL_GHOST_CHIPS,
                badgePlacement = NowPlayingBadgePlacement.INLINE_METADATA_RIGHT,
                utilityPlacement = NowPlayingUtilityPlacement.BOTTOM_LABELED_PILLS,
                surfaceArchitecture = NowPlayingSurfaceArchitecture.FULL_BLEED_EDITORIAL_BLUR
            )
            NowPlayingStyle.MIST -> NowPlayingControlMetrics(
                topBarButtonDp = 40f,
                topBarIconDp = 22f,
                playWidthDp = 72f,
                playHeightDp = 72f,
                playIconDp = 30f,
                playCornerPlayingDp = 36f,
                playCornerPausedDp = 36f,
                skipWidthDp = 54f,
                skipHeightDp = 46f,
                skipCornerDp = 23f,
                skipIconDp = 25f,
                modeButtonDp = 40f,
                modeIconDp = 19f,
                volumeCapsuleHeightDp = 40f,
                volumeStepButtonDp = 32f,
                volumeIconDp = 16f,
                dockButtonHeightDp = 48f,
                dockIconDp = 18f,
                useLabeledEditorialChips = true,
                titleFontSizeSp = 21f,
                artistFontSizeSp = 13.5f,
                centeredMetadata = true,
                sectionSpacingDp = 10f,
                transportStyle = NowPlayingTransportStyle.MIST_POWERAMP_RING,
                dockStyle = NowPlayingDockStyle.MIST_GLASS_CONSOLE_PADS,
                badgePlacement = NowPlayingBadgePlacement.ARTWORK_BOTTOM_OVERLAY,
                utilityPlacement = NowPlayingUtilityPlacement.BOTTOM_CONSOLE_PADS,
                surfaceArchitecture = NowPlayingSurfaceArchitecture.LIVING_AURORA_PRO_DECK
            )
            NowPlayingStyle.MATERIAL_YOU -> NowPlayingControlMetrics(
                topBarButtonDp = 40f,
                topBarIconDp = 22f,
                playWidthDp = 114f,
                playHeightDp = 56f,
                playIconDp = 28f,
                playCornerPlayingDp = 18f,
                playCornerPausedDp = 28f,
                skipWidthDp = 54f,
                skipHeightDp = 50f,
                skipCornerDp = 16f,
                skipIconDp = 24f,
                modeButtonDp = 42f,
                modeIconDp = 20f,
                volumeCapsuleHeightDp = 38f,
                volumeStepButtonDp = 30f,
                volumeIconDp = 16f,
                dockButtonHeightDp = 42f,
                dockIconDp = 17f,
                useLabeledEditorialChips = true,
                titleFontSizeSp = 20f,
                artistFontSizeSp = 13.5f,
                centeredMetadata = false,
                sectionSpacingDp = 9f,
                transportStyle = NowPlayingTransportStyle.MATERIAL_EXPRESSIVE_TILES,
                dockStyle = NowPlayingDockStyle.MATERIAL_MID_RIBBON,
                badgePlacement = NowPlayingBadgePlacement.ARTWORK_TOP_RIGHT_OVERLAY,
                utilityPlacement = NowPlayingUtilityPlacement.MID_SCREEN_UNDER_ART_RIBBON,
                surfaceArchitecture = NowPlayingSurfaceArchitecture.SOLID_M3_SPLIT_CARD_DECK
            )
        }
    }

    /**
     * Exact analytical vertical height budget (dp) of the full controls stack so hero artwork
     * dynamically fills remaining screen space without leaving dead void or ever clipping.
     */
    fun estimateControlsBlockHeightDp(style: NowPlayingStyle): Float {
        val m = controlMetricsFor(style)
        return when (style) {
            NowPlayingStyle.EDITORIAL_BLUR -> {
                val metadataRow = 54f
                val scrubber = 50f
                val transport = m.playHeightDp
                val volume = m.volumeCapsuleHeightDp
                val dock = m.dockButtonHeightDp
                val gaps = m.sectionSpacingDp * 4f
                metadataRow + scrubber + transport + volume + dock + gaps
            }
            NowPlayingStyle.MIST -> {
                val edgeBadgeOverhang = 14f
                val metadata = 50f
                val inlineScrubber = 36f
                val transport = m.playHeightDp
                val volume = m.volumeCapsuleHeightDp
                val consolePads = m.dockButtonHeightDp
                val gaps = m.sectionSpacingDp * 4f
                edgeBadgeOverhang + metadata + inlineScrubber + transport + volume + consolePads + gaps
            }
            NowPlayingStyle.MATERIAL_YOU -> {
                // Single Elevated Expressive Bottom Deck Card (padding + meta + scrubber + stadium transport + integrated volume)
                val deckPad = 28f
                val metadata = 48f
                val scrubber = 48f
                val transport = m.playHeightDp
                val volume = m.volumeCapsuleHeightDp
                val gaps = m.sectionSpacingDp * 3f
                deckPad + metadata + scrubber + transport + volume + gaps
            }
        }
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
