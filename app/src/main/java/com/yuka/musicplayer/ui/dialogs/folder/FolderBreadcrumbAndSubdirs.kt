package com.yuka.musicplayer.ui.dialogs.folder

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.data.library.BreadcrumbSegment
import com.yuka.musicplayer.ui.components.glyphs.GlyphChevronRight
import com.yuka.musicplayer.ui.components.glyphs.GlyphEdit
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolderOpen
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import java.io.File

/**
 * Current directory header (tree breadcrumbs vs manual path field) and grouped subdirectory browser.
 */
@Composable
internal fun ColumnScope.FolderBreadcrumbAndSubdirs(
    browsingDir: File,
    isManualInputVisible: Boolean,
    manualPathInput: String,
    breadcrumbSegments: List<BreadcrumbSegment>,
    canNavigateParent: Boolean,
    subdirectories: List<File>,
    onToggleManualInput: () -> Unit,
    onManualPathChange: (String) -> Unit,
    onNavigateToDir: (File) -> Unit,
    onSelectSubdirectory: (File) -> Unit
) {
    val accent = LocalAccentColor.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OtoSectionEyebrow(text = "CURRENT DIRECTORY")
        Text(
            text = if (isManualInputVisible) "Tree View" else "Manual Edit",
            color = accent,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = ModernSansFont,
            modifier = Modifier
                .clickable(onClick = onToggleManualInput)
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
    Spacer(modifier = Modifier.height(6.dp))

    if (isManualInputVisible) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(m3SurfaceContainerLow())
                .border(1.dp, m3SubtleFill(0.14f), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlyphEdit(color = accent, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(10.dp))
            BasicTextField(
                value = manualPathInput,
                onValueChange = onManualPathChange,
                textStyle = TextStyle(
                    color = m3OnSurface(),
                    fontSize = 12.5.sp,
                    fontFamily = ModernSansFont
                ),
                singleLine = true,
                cursorBrush = SolidColor(accent),
                modifier = Modifier.weight(1f)
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            breadcrumbSegments.forEachIndexed { index, segment ->
                val isLast = index == breadcrumbSegments.lastIndex
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isLast) accent.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onNavigateToDir(segment.directory) }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = segment.title,
                        color = if (isLast) accent else m3OnSurfaceVariant(),
                        fontSize = 12.sp,
                        fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = ModernSansFont
                    )
                }
                if (!isLast) {
                    GlyphChevronRight(color = m3OnSurfaceVariant().copy(alpha = 0.45f), modifier = Modifier.size(12.dp))
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(max = 260.dp),
        verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)
    ) {
        if (canNavigateParent) {
            item {
                OtoGroupedCard(
                    position = GroupedCardPosition.SINGLE,
                    containerColor = accent.copy(alpha = 0.10f),
                    onClick = { browsingDir.parentFile?.let(onNavigateToDir) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlyphFolderOpen(color = accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = ".. (Parent Folder)",
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = ModernSansFont
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        if (subdirectories.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No accessible subfolders",
                        color = m3OnSurfaceVariant(),
                        fontSize = 12.5.sp,
                        fontFamily = ModernSansFont
                    )
                }
            }
        } else {
            itemsIndexed(subdirectories, key = { _, d -> d.absolutePath }) { index, dir ->
                OtoGroupedCard(
                    position = resolveGroupedPosition(index, subdirectories.size),
                    containerColor = m3SurfaceContainerLow(),
                    onClick = { onNavigateToDir(dir) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlyphFolder(color = accent.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = dir.name,
                            color = m3OnSurface(),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = ModernSansFont,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent.copy(alpha = 0.16f))
                                .clickable { onSelectSubdirectory(dir) }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Select",
                                color = accent,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = ModernSansFont
                            )
                        }
                    }
                }
            }
        }
    }
}
