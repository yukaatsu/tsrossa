package com.yuka.musicplayer.ui.views.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronDown
import com.yuka.musicplayer.ui.components.glyphs.GlyphMoreVert
import com.yuka.musicplayer.ui.components.glyphs.GlyphUsbDac
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill

/**
 * Unified Now Playing top bar: subtle drag pill + Collapse button | USB DAC Signal Path header | Track options.
 */
@Composable
internal fun NowPlayingTopBar(
    controlsHorizontalPad: Dp,
    connectedDacName: String,
    isDacConnected: Boolean,
    isBitPerfectDirectPass: Boolean,
    isDeviceWedged: Boolean,
    dynamicColor: Color,
    hasTrack: Boolean,
    onCollapse: (() -> Unit)?,
    onOpenSignalPath: () -> Unit,
    onLongPressDacWarmup: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val metrics = remember { NowPlayingLayoutMetrics.controlMetrics() }
    val buttonSize = metrics.topBarButtonDp.dp
    val iconSize = metrics.topBarIconDp.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = controlsHorizontalPad),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp, bottom = 4.dp)
                .size(width = 36.dp, height = 4.dp)
                .clip(RoundedCornerShape(50))
                .background(m3OnSurface().copy(alpha = 0.18f))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TactileBox(
                onClick = { onCollapse?.invoke() },
                pressedScale = 0.90f,
                modifier = Modifier
                    .size(buttonSize)
                    .clip(CircleShape)
                    .background(m3SubtleFill(0.08f))
            ) {
                GlyphChevronDown(
                    color = m3OnSurface(),
                    modifier = Modifier.size(iconSize)
                )
            }

            NowPlayingDacHeaderTitle(
                connectedDacName = connectedDacName,
                isDacConnected = isDacConnected,
                isBitPerfectDirectPass = isBitPerfectDirectPass,
                isDeviceWedged = isDeviceWedged,
                dynamicColor = dynamicColor,
                onClick = onOpenSignalPath,
                onLongClick = onLongPressDacWarmup,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(horizontal = 8.dp)
            )

            TactileBox(
                onClick = { if (hasTrack) onOpenMenu() },
                pressedScale = 0.90f,
                modifier = Modifier
                    .size(buttonSize)
                    .clip(CircleShape)
                    .background(m3SubtleFill(0.08f))
            ) {
                GlyphMoreVert(
                    color = m3OnSurface(),
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

@Composable
private fun NowPlayingDacHeaderTitle(
    connectedDacName: String,
    isDacConnected: Boolean,
    isBitPerfectDirectPass: Boolean,
    isDeviceWedged: Boolean,
    dynamicColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = remember(connectedDacName, isDacConnected) {
        NowPlayingLayoutMetrics.sanitizeDacDisplayName(connectedDacName, isDacConnected)
    }
    @Suppress("UNUSED_VARIABLE")
    val unusedBitPerfectFlag = isBitPerfectDirectPass
    val iconColor = when {
        isDeviceWedged -> Color(0xFFFF6E40)
        isDacConnected -> dynamicColor
        else -> m3OnSurfaceVariant().copy(alpha = 0.72f)
    }
    val textColor = if (isDacConnected) m3OnSurface() else m3OnSurfaceVariant().copy(alpha = 0.80f)

    TactileBox(
        onClick = onClick,
        onLongClick = onLongClick,
        pressedScale = 0.94f,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        modifier = modifier
            .heightIn(min = 30.dp)
            .clip(RoundedCornerShape(10.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GlyphUsbDac(
                color = iconColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                color = textColor,
                fontFamily = OtoBodyFont,
                fontWeight = FontWeight.Medium,
                fontSize = 12.5.sp,
                letterSpacing = 0.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 180.dp)
            )
        }
    }
}
