package com.yuka.musicplayer.ui.views.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.FolderSortField
import com.yuka.musicplayer.model.SortOrder
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronDown
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronRight
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphPlay
import com.yuka.musicplayer.ui.components.glyphs.GlyphShuffle
import com.yuka.musicplayer.ui.components.glyphs.GlyphSort
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import java.io.File

private val FolderControlPillShape = RoundedCornerShape(20.dp)
private val BreadcrumbChipShape = RoundedCornerShape(16.dp)

/**
 * Folder tab top action strip (Sort / Play / Shuffle / Recursive song count) and horizontal breadcrumbs.
 */
@Composable
internal fun FolderControlAndBreadcrumbBar(
    totalRecursiveMusicCount: Int,
    isScanning: Boolean,
    folderSortField: FolderSortField,
    folderSortOrder: SortOrder,
    currentFolderPlayableTracks: List<File>,
    breadcrumbs: List<File>,
    musicRootDirectory: File,
    accent: Color,
    onOpenFolderSortModal: () -> Unit,
    onPlayFolderTracks: ((List<File>, Boolean) -> Unit)?,
    onNavigateToFolder: (File) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val solidSurfacePill = m3SurfaceContainerHigh().copy(alpha = 0.96f)
    val solidAccentPill = lerp(m3SurfaceBase().copy(alpha = 1f), accent, 0.20f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TactileBox(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenFolderSortModal()
                },
                pressedScale = 0.94f,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .height(40.dp)
                    .clip(FolderControlPillShape)
                    .background(solidSurfacePill)
                    .border(1.dp, m3SubtleFill(alpha = 0.14f), FolderControlPillShape)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphSort(color = accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    val orderSymbol = if (folderSortOrder == SortOrder.ASCENDING) "↑" else "↓"
                    Text(
                        text = "${folderSortField.displayName} $orderSymbol",
                        color = m3OnSurface(),
                        fontSize = 12.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    GlyphChevronDown(color = m3OnSurfaceVariant(), modifier = Modifier.size(14.dp))
                }
            }

            TactileBox(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPlayFolderTracks?.invoke(currentFolderPlayableTracks, false)
                },
                pressedScale = 0.94f,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .height(40.dp)
                    .clip(FolderControlPillShape)
                    .background(solidAccentPill)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphPlay(color = accent, modifier = Modifier.size(13.dp), filled = true)
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Play",
                        color = accent,
                        fontSize = 12.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            TactileBox(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPlayFolderTracks?.invoke(currentFolderPlayableTracks, true)
                },
                pressedScale = 0.94f,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .height(40.dp)
                    .clip(FolderControlPillShape)
                    .background(solidAccentPill)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphShuffle(color = accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Shuffle",
                        color = accent,
                        fontSize = 12.sp,
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(12.dp),
                    strokeWidth = 1.5.dp,
                    color = accent
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = "$totalRecursiveMusicCount ${if (totalRecursiveMusicCount == 1) "song" else "songs"}",
                color = m3OnSurfaceVariant(),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = ModernSansFont,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        breadcrumbs.forEachIndexed { index, dir ->
            val isLast = index == breadcrumbs.lastIndex
            val isRootCrumb = index == 0
            val label = if (isRootCrumb) "Root (${musicRootDirectory.name})" else dir.name

            Row(verticalAlignment = Alignment.CenterVertically) {
                TactileBox(
                    onClick = {
                        if (!isLast) {
                            onNavigateToFolder(dir)
                        }
                    },
                    pressedScale = 0.95f,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
                    modifier = Modifier
                        .heightIn(min = 32.dp)
                        .clip(BreadcrumbChipShape)
                        .background(if (isLast) solidAccentPill else solidSurfacePill)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isRootCrumb) {
                            GlyphFolder(
                                color = if (isLast) accent else m3OnSurfaceVariant(),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text(
                            text = label,
                            color = if (isLast) accent else m3OnSurfaceVariant(),
                            fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            fontFamily = ModernSansFont
                        )
                    }
                }
                if (!isLast) {
                    Spacer(modifier = Modifier.width(2.dp))
                    GlyphChevronRight(
                        color = m3OnSurfaceVariant().copy(alpha = 0.55f),
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
