package com.yuka.musicplayer.ui.components

import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.ui.diagnostics.SignalPathStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioQualityBadgeStyleTest {

    @Test
    fun allSignalPathStatesUseRoundedRectanglePillCoverInDarkAndLightThemes() {
        val themes = listOf(true, false)
        for (isDark in themes) {
            for (status in SignalPathStatus.entries) {
                val spec = resolveAudioQualityPillSpec(status, isDarkTheme = isDark)
                assertEquals(
                    "Status $status (dark=$isDark) should use 6.dp rounded rectangle corner",
                    6.dp,
                    spec.cornerRadius
                )
                assertTrue(
                    "Status $status (dark=$isDark) should have visible hairline border",
                    spec.borderWidth > 0.dp
                )
                assertTrue(
                    "Status $status (dark=$isDark) should have visible translucent pill fill",
                    spec.fillAlpha > 0f
                )
                assertTrue(
                    "Status $status (dark=$isDark) should have visible border alpha",
                    spec.borderAlpha > 0f
                )
            }
        }
    }

    @Test
    fun warningStatusUsesWarningTintWhileActiveAndNoDacRemainNeutral() {
        for (isDark in listOf(true, false)) {
            assertTrue(resolveAudioQualityPillSpec(SignalPathStatus.WARNING, isDark).usesWarningTint)
            assertFalse(resolveAudioQualityPillSpec(SignalPathStatus.BIT_PERFECT, isDark).usesWarningTint)
            assertFalse(resolveAudioQualityPillSpec(SignalPathStatus.HYBRID_UAC_TRIM, isDark).usesWarningTint)
            assertFalse(resolveAudioQualityPillSpec(SignalPathStatus.UNIVERSAL_DSP, isDark).usesWarningTint)
            assertFalse(resolveAudioQualityPillSpec(SignalPathStatus.NO_DAC, isDark).usesWarningTint)
        }
    }

    @Test
    fun noDacStateRemainsVisiblyTappableWithSufficientContrast() {
        for (isDark in listOf(true, false)) {
            val spec = resolveAudioQualityPillSpec(SignalPathStatus.NO_DAC, isDark)
            assertTrue(spec.logoAlpha >= 0.80f)
            assertTrue(spec.labelAlpha >= 0.80f)
            assertTrue(spec.fillAlpha >= 0.08f)
        }
    }
}
