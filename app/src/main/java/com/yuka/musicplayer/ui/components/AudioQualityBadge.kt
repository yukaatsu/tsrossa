package com.yuka.musicplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.diagnostics.AudioQualityBadgeModel
import com.yuka.musicplayer.ui.diagnostics.AudioQualityTier
import com.yuka.musicplayer.ui.diagnostics.SignalPathStatus
import com.yuka.musicplayer.ui.diagnostics.buildAudioQualityAccessibilityLabel
import com.yuka.musicplayer.ui.theme.AudiophileCyan
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.TerminalGreen
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.components.glyphs.GlyphAudioCodecBadge
import com.yuka.musicplayer.ui.components.glyphs.GlyphHiResLosslessBadge
import com.yuka.musicplayer.ui.components.glyphs.GlyphLosslessBadge
import com.yuka.musicplayer.ui.components.glyphs.TactileBox

/**
 * Shared semantic accent color resolver for Signal Path states.
 * Used extensively by SignalPathModalSheet — DO NOT remove or move packages.
 */
@Composable
internal fun resolveSignalPathAccentColor(status: SignalPathStatus): Color {
    val isDark = LocalIsDarkTheme.current
    val muted = m3OnSurfaceVariant()
    return when (status) {
        SignalPathStatus.BIT_PERFECT -> if (isDark) TerminalGreen else Color(0xFF008F39)
        SignalPathStatus.HYBRID_UAC_TRIM -> if (isDark) Color(0xFFFFD700) else Color(0xFFB27B00)
        SignalPathStatus.UNIVERSAL_DSP -> if (isDark) AudiophileCyan else Color(0xFF007A8C)
        SignalPathStatus.WARNING -> if (isDark) Color(0xFFFF9100) else Color(0xFFC65100)
        SignalPathStatus.NO_DAC -> muted
    }
}

private val AudioQualityPillShape = RoundedCornerShape(6.dp)

/**
 * Pure visual token spec for the Apple Music-style rounded-rectangle pill cover on Now Playing.
 * Kept pure (non-Composable) for deterministic JVM unit testing across themes & Signal Path states.
 */
@Immutable
internal data class AudioQualityPillSpec(
    val cornerRadius: Dp,
    val borderWidth: Dp,
    val fillAlpha: Float,
    val borderAlpha: Float,
    val logoAlpha: Float,
    val labelAlpha: Float,
    val usesWarningTint: Boolean
)

/**
 * Resolves the Apple Music-style rounded-rectangle pill cover styling parameters for [signalPathStatus] and theme.
 */
internal fun resolveAudioQualityPillSpec(
    signalPathStatus: SignalPathStatus,
    isDarkTheme: Boolean
): AudioQualityPillSpec {
    return when (signalPathStatus) {
        SignalPathStatus.WARNING -> AudioQualityPillSpec(
            cornerRadius = 6.dp,
            borderWidth = 0.75.dp,
            fillAlpha = if (isDarkTheme) 0.16f else 0.12f,
            borderAlpha = if (isDarkTheme) 0.36f else 0.30f,
            logoAlpha = 1.0f,
            labelAlpha = 1.0f,
            usesWarningTint = true
        )
        SignalPathStatus.NO_DAC -> AudioQualityPillSpec(
            cornerRadius = 6.dp,
            borderWidth = 0.75.dp,
            fillAlpha = if (isDarkTheme) 0.11f else 0.08f,
            borderAlpha = if (isDarkTheme) 0.16f else 0.13f,
            logoAlpha = 0.82f,
            labelAlpha = 0.82f,
            usesWarningTint = false
        )
        SignalPathStatus.BIT_PERFECT,
        SignalPathStatus.HYBRID_UAC_TRIM,
        SignalPathStatus.UNIVERSAL_DSP -> AudioQualityPillSpec(
            cornerRadius = 6.dp,
            borderWidth = 0.75.dp,
            fillAlpha = if (isDarkTheme) 0.14f else 0.10f,
            borderAlpha = if (isDarkTheme) 0.14f else 0.12f,
            logoAlpha = 0.90f,
            labelAlpha = 0.88f,
            usesWarningTint = false
        )
    }
}

/**
 * Apple Music-style rounded-rectangle pill cover audio quality badge for the Now Playing screen.
 * Displays a dedicated vector logo per quality tier (Hi-Res Lossless / Lossless / Codec)
 * inside a subtle adaptive translucent rounded rectangle so users immediately recognize it as clickable
 * to open the Signal Path Inspector.
 */
@Composable
fun AudioQualityBadge(
    badgeModel: AudioQualityBadgeModel,
    signalPathStatus: SignalPathStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val onSurface = m3OnSurface()
    val onSurfaceVariant = m3OnSurfaceVariant()
    val warningColor = resolveSignalPathAccentColor(SignalPathStatus.WARNING)
    val spec = resolveAudioQualityPillSpec(signalPathStatus, isDark)
    val pillShape = AudioQualityPillShape

    val containerColor: Color
    val borderColor: Color
    val logoColor: Color
    val labelColor: Color
    when (signalPathStatus) {
        SignalPathStatus.WARNING -> {
            containerColor = warningColor.copy(alpha = spec.fillAlpha)
            borderColor = warningColor.copy(alpha = spec.borderAlpha)
            logoColor = warningColor
            labelColor = warningColor
        }
        SignalPathStatus.NO_DAC -> {
            containerColor = m3SubtleFill(alpha = spec.fillAlpha)
            borderColor = onSurfaceVariant.copy(alpha = spec.borderAlpha)
            logoColor = onSurfaceVariant.copy(alpha = spec.logoAlpha)
            labelColor = onSurfaceVariant.copy(alpha = spec.labelAlpha)
        }
        SignalPathStatus.BIT_PERFECT,
        SignalPathStatus.HYBRID_UAC_TRIM,
        SignalPathStatus.UNIVERSAL_DSP -> {
            containerColor = m3SubtleFill(alpha = spec.fillAlpha)
            borderColor = onSurface.copy(alpha = spec.borderAlpha)
            logoColor = onSurface.copy(alpha = spec.logoAlpha)
            labelColor = onSurface.copy(alpha = spec.labelAlpha)
        }
    }

    val accessibilityText = buildAudioQualityAccessibilityLabel(badgeModel)

    TactileBox(
        onClick = onClick,
        pressedScale = 0.94f,
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
        modifier = modifier
            .clip(pillShape)
            .background(containerColor, pillShape)
            .border(spec.borderWidth, borderColor, pillShape)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityText
            }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            when (badgeModel.tier) {
                AudioQualityTier.HI_RES -> GlyphHiResLosslessBadge(
                    color = logoColor,
                    modifier = Modifier.size(14.5.dp)
                )
                AudioQualityTier.LOSSLESS -> GlyphLosslessBadge(
                    color = logoColor,
                    modifier = Modifier.size(14.5.dp)
                )
                AudioQualityTier.CODEC_FALLBACK -> GlyphAudioCodecBadge(
                    color = logoColor,
                    modifier = Modifier.size(13.5.dp)
                )
            }

            Text(
                text = badgeModel.primaryLabel,
                color = labelColor,
                fontFamily = ModernSansFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (badgeModel.showMqaMicroTag) {
                Text(
                    text = "• MQA",
                    color = labelColor.copy(alpha = 0.80f),
                    fontFamily = OtoMonoFont,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
