package com.yuka.musicplayer.ui.app

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColdStartAccentResolverTest {

    @Test
    fun resolveColdStartDominantColor_preventsBlueFallbackWhenPreviewOrPersistedRedExists() {
        val sentinelGreen = Color(0xFF00FF00)
        val albumRed = Color(0xFFD32F2F)
        val activeRed = Color(0xFFE53935)

        // Playing track valid color wins over everything
        assertEquals(activeRed, resolveColdStartDominantColor(activeRed, albumRed, sentinelGreen))

        // Cold start: no track playing, red preview backdrop loaded -> preview red wins (prevents Material You blue fallback!)
        assertEquals(albumRed, resolveColdStartDominantColor(null, albumRed, sentinelGreen))

        // First frame before bitmap decode finishes -> persisted dynamic accent from last session wins
        assertEquals(albumRed, resolveColdStartDominantColor(sentinelGreen, null, albumRed))

        // Fresh install with zero persisted visuals -> null lets wallpaper/user fixed fallback cleanly
        assertNull(resolveColdStartDominantColor(null, null, null))
    }
}
