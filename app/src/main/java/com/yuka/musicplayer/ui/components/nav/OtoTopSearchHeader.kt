package com.yuka.musicplayer.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

/**
 * Floating Oto Music-inspired 48.dp Launcher Search Bar (res/layout/c0.xml):
 * - Floats transparently above primary screen content without blocking status bar backdrop.
 * - Left: Menu drawer icon (with green update indicator dot if an update is ready).
 * - Center/Right: Clean search trigger pill opening [GlobalSearchScreen]; morphs into Contextual Multi-Selection Toolbar when tracks are selected.
 */
@Composable
fun OtoTopSearchHeader(
    onActivateSearch: () -> Unit,
    onOpenDrawer: () -> Unit,
    hasUpdateAvailable: Boolean,
    isSelectionMode: Boolean = false,
    selectedCount: Int = 0,
    allSelected: Boolean = false,
    onCloseSelection: () -> Unit = {},
    onToggleSelectAll: () -> Unit = {},
    onBulkAddToPlaylist: () -> Unit = {},
    onBulkDelete: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val focusManager = LocalFocusManager.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        AnimatedContent(
            targetState = isSelectionMode,
            transitionSpec = {
                OtoMotion.microFadeScaleTransition(0.98f)
            },
            label = "otoTopBarSelectionSwitch"
        ) { selecting ->
            if (selecting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(m3SurfaceContainerHigh().copy(alpha = 0.97f))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TactileBox(
                        onClick = onCloseSelection,
                        pressedScale = 0.88f,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                    ) {
                        GlyphClose(color = m3OnSurface(), modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$selectedCount selected",
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TactileBox(
                        onClick = onToggleSelectAll,
                        pressedScale = 0.90f,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(m3SurfaceContainerLow().copy(alpha = 0.72f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (allSelected) "None" else "All",
                            color = accent,
                            fontFamily = OtoBodyFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    TactileBox(
                        onClick = onBulkAddToPlaylist,
                        pressedScale = 0.88f,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                    ) {
                        GlyphPlaylists(color = accent, modifier = Modifier.size(18.dp))
                    }
                    TactileBox(
                        onClick = onBulkDelete,
                        pressedScale = 0.88f,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                    ) {
                        GlyphDelete(color = Color(0xFFEF5350), modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(50))
                        .background(m3SurfaceContainerHigh().copy(alpha = 0.96f))
                        .border(1.dp, m3GlassBorder(), RoundedCornerShape(50))
                        .padding(start = 6.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(38.dp)) {
                        TactileBox(
                            onClick = {
                                focusManager.clearFocus()
                                onOpenDrawer()
                            },
                            pressedScale = 0.88f,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        ) {
                            GlyphMenu(color = m3OnSurface(), modifier = Modifier.size(19.dp))
                        }
                        if (hasUpdateAvailable) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 7.dp, end = 7.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4ADE80))
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    TactileBox(
                        onClick = {
                            focusManager.clearFocus()
                            onActivateSearch()
                        },
                        pressedScale = 0.985f,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(50))
                            .padding(horizontal = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Search for songs, artist, folder, or playlist",
                                color = m3OnSurfaceVariant().copy(alpha = 0.68f),
                                fontFamily = OtoBodyFont,
                                fontSize = 13.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            GlyphSearch(
                                color = m3OnSurfaceVariant().copy(alpha = 0.78f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
