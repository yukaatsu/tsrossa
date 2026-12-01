package com.yuka.musicplayer.ui.views.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolderOpen
import com.yuka.musicplayer.ui.components.OtoTonalButton
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.resolveOnAccentColor

/**
 * Shared empty-state shown across Library tabs when the user has not yet chosen a music root folder.
 */
@Composable
fun LibraryUnconfiguredDirectoryState(
    accent: Color,
    onChangeDirectory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 28.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                GlyphFolderOpen(color = accent, modifier = Modifier.size(38.dp))
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Set Your Music Directory",
                color = m3OnSurface(),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = ModernSansFont,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Choose the folder where your audio collection is stored to load your library.",
                color = m3OnSurfaceVariant(),
                fontSize = 13.sp,
                fontFamily = ModernSansFont,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
            Spacer(modifier = Modifier.height(20.dp))
            OtoTonalButton(
                text = "Select Music Directory",
                onClick = onChangeDirectory,
                filled = true,
                leadingIcon = {
                    GlyphFolder(
                        color = resolveOnAccentColor(accent),
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
    }
}
