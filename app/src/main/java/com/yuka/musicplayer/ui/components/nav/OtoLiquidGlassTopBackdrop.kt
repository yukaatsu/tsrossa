package com.yuka.musicplayer.ui.components.nav

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.views.resolveAdaptiveTintColor

/**
 * Continuous top-to-bottom translucent frosted Liquid Glass backdrop (0% at bottom edge)
 * that hosts solid floating header controls above a full-bleed scrolling list without dark banding.
 */
@Composable
internal fun OtoLiquidGlassTopHeaderOverlay(
    topContentPadding: Dp,
    onControlsHeightChangedPx: (Int) -> Unit = {},
    featherTailDp: Dp = 24.dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val adaptiveTint = resolveAdaptiveTintColor(LocalAccentColor.current, isDark)
    val baseGlass = lerp(m3SurfaceContainerHigh(), adaptiveTint, if (isDark) 0.14f else 0.16f)
    val frostHighlight = lerp(baseGlass, Color.White, if (isDark) 0.06f else 0.34f)

    val frostedBrush = Brush.verticalGradient(
        0.00f to frostHighlight.copy(alpha = if (isDark) 0.78f else 0.86f),
        0.44f to baseGlass.copy(alpha = if (isDark) 0.64f else 0.72f),
        0.74f to baseGlass.copy(alpha = if (isDark) 0.34f else 0.42f),
        0.92f to baseGlass.copy(alpha = if (isDark) 0.10f else 0.14f),
        1.00f to Color.Transparent
    )
    val backdropBlurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.graphicsLayer {
            renderEffect = BlurEffect(22f, 22f, TileMode.Clamp)
        }
    } else {
        Modifier
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(backdropBlurModifier)
                .background(frostedBrush)
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { size -> onControlsHeightChangedPx(size.height) }
            ) {
                Spacer(modifier = Modifier.height(topContentPadding))
                content()
            }
            Spacer(modifier = Modifier.height(featherTailDp))
        }
    }
}
