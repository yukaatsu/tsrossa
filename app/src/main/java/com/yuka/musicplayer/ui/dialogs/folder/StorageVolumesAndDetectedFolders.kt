package com.yuka.musicplayer.ui.dialogs.folder

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.data.library.DetectedAudioFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphMusicNote
import com.yuka.musicplayer.ui.components.OtoGroupedCard
import com.yuka.musicplayer.ui.components.OtoSectionEyebrow
import com.yuka.musicplayer.ui.theme.GroupedCardPosition
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.util.StorageVolumeRoot
import java.io.File

/**
 * Storage volume pills, All Files Access recommendation banner, and quick detected audio folders row.
 */
@Composable
internal fun StorageVolumesAndDetectedFolders(
    availableRoots: List<StorageVolumeRoot>,
    detectedAudioFolders: List<DetectedAudioFolder>,
    browsingDir: File,
    allFilesGranted: Boolean,
    onSelectDir: (File) -> Unit,
    onLaunchSystemPicker: () -> Unit,
    onOpenAllFilesAccess: () -> Unit
) {
    val accent = LocalAccentColor.current

    OtoSectionEyebrow(text = "STORAGE VOLUMES")
    Spacer(modifier = Modifier.height(6.dp))

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(availableRoots) { root ->
            val isSelected = browsingDir.absolutePath == root.directory.absolutePath
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isSelected) accent.copy(alpha = 0.16f) else m3SurfaceContainerLow())
                    .border(
                        1.dp,
                        if (isSelected) accent.copy(alpha = 0.42f) else m3SubtleFill(0.14f),
                        RoundedCornerShape(50)
                    )
                    .clickable { onSelectDir(root.directory) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphFolder(color = if (isSelected) accent else m3OnSurfaceVariant(), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = root.label,
                        color = if (isSelected) accent else m3OnSurface(),
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontFamily = ModernSansFont
                    )
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(m3SurfaceContainerLow())
                    .border(1.dp, m3SubtleFill(0.14f), RoundedCornerShape(50))
                    .clickable(onClick = onLaunchSystemPicker)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "+ System Picker",
                    color = accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = ModernSansFont
                )
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !allFilesGranted) {
        Spacer(modifier = Modifier.height(10.dp))
        OtoGroupedCard(
            position = GroupedCardPosition.SINGLE,
            containerColor = Color(0xFFFF9100).copy(alpha = 0.12f),
            onClick = onOpenAllFilesAccess
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = "Android 11+ Full Access Recommended",
                        color = Color(0xFFFF9100),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ModernSansFont
                    )
                    Text(
                        text = "Enable 'All Files Access' to ensure folders with deleted .nomedia and direct FLAC files are never hidden.",
                        color = m3OnSurfaceVariant(),
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        fontFamily = ModernSansFont
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFFF9100).copy(alpha = 0.22f))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Enable",
                        color = Color(0xFFFF9100),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = ModernSansFont
                    )
                }
            }
        }
    }

    if (detectedAudioFolders.isNotEmpty()) {
        Spacer(modifier = Modifier.height(10.dp))
        OtoSectionEyebrow(text = "DETECTED MUSIC FOLDERS")
        Spacer(modifier = Modifier.height(6.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(detectedAudioFolders) { item ->
                val isSelected = browsingDir.absolutePath == item.directory.absolutePath
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) accent.copy(alpha = 0.16f) else m3SurfaceContainerLow())
                        .border(
                            1.dp,
                            if (isSelected) accent.copy(alpha = 0.42f) else m3SubtleFill(0.12f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectDir(item.directory) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlyphMusicNote(color = if (isSelected) accent else m3OnSurfaceVariant(), modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = item.displayName,
                                color = if (isSelected) accent else m3OnSurface(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = ModernSansFont,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${item.audioCount} tracks",
                            color = m3OnSurfaceVariant(),
                            fontSize = 10.sp,
                            fontFamily = ModernSansFont
                        )
                    }
                }
            }
        }
    }
}
