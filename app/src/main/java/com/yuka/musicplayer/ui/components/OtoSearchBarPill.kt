package com.yuka.musicplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.otoInputTextStyle
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.components.glyphs.GlyphSearch
import com.yuka.musicplayer.ui.components.glyphs.TactileBox

/**
 * Shared rounded search pill bar used across Settings, Playlists, and Global Search.
 */
@Composable
fun OtoSearchBarPill(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputModifier: Modifier = Modifier,
    height: Dp = 48.dp,
    shape: Shape = RoundedCornerShape(50),
    containerColor: Color = m3SurfaceContainerLow(),
    borderColor: Color = m3SubtleFill(alpha = 0.14f),
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    textSize: TextUnit = 14.sp,
    placeholderSize: TextUnit = textSize,
    placeholderAlpha: Float = 0.65f,
    fontFamily: FontFamily = ModernSansFont,
    clearButtonSize: Dp = 32.dp,
    clearIconSize: Dp = 15.dp,
    accent: Color = LocalAccentColor.current,
    onClearClick: (() -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = {
        GlyphSearch(color = accent, modifier = Modifier.size(18.dp))
    },
    leadingSpacing: Dp = 12.dp,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingContent != null) {
            leadingContent()
            Spacer(modifier = Modifier.width(leadingSpacing))
        }

        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = m3OnSurfaceVariant().copy(alpha = placeholderAlpha),
                    fontSize = placeholderSize,
                    fontFamily = fontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(inputModifier),
                textStyle = otoInputTextStyle(
                    color = m3OnSurface(),
                    fontSize = textSize,
                    fontFamily = fontFamily
                ),
                singleLine = true,
                cursorBrush = SolidColor(accent)
            )
        }

        if (query.isNotEmpty()) {
            TactileBox(
                onClick = { onClearClick?.invoke() ?: onQueryChange("") },
                pressedScale = 0.85f,
                modifier = Modifier
                    .size(clearButtonSize)
                    .clip(CircleShape)
            ) {
                GlyphClose(color = m3OnSurfaceVariant(), modifier = Modifier.size(clearIconSize))
            }
        }

        if (trailingContent != null) {
            trailingContent()
        }
    }
}
