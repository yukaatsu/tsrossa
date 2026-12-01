package com.yuka.musicplayer.ui.dialogs.peq

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.UserPeqPreset
import com.yuka.musicplayer.ui.components.glyphs.GlyphClipboard
import com.yuka.musicplayer.ui.components.glyphs.GlyphClose
import com.yuka.musicplayer.ui.components.glyphs.GlyphDownloadSimple
import com.yuka.musicplayer.ui.components.glyphs.GlyphFloppyDisk
import com.yuka.musicplayer.ui.components.glyphs.GlyphFolderOpen
import com.yuka.musicplayer.ui.components.glyphs.GlyphShareNetwork
import com.yuka.musicplayer.ui.components.glyphs.GlyphUploadSimple
import com.yuka.musicplayer.ui.state.PeqPresetShareCoordinator
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.util.ColorContrastHelper
import java.util.Locale

/**
 * Inline card for exporting and importing custom PEQ presets (100% Phosphor Icons, Full English).
 */
@Composable
internal fun PeqExportImportCard(
    accentColor: Color,
    config: PeqConfiguration,
    activeUserPreset: UserPeqPreset?,
    allUserPresets: List<UserPeqPreset>,
    onImportText: (String) -> Unit,
    onExportJsonFile: (jsonContent: String, suggestedFileName: String) -> Unit,
    onImportJsonFile: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val onSurfaceColor = m3OnSurface()
    val onAccent = ColorContrastHelper.getOnAccentColor(accentColor)
    val subtleBorder = onSurfaceColor.copy(alpha = if (isDark) 0.12f else 0.16f)
    var manualInputText by remember { mutableStateOf("") }

    val presetToExport = remember(activeUserPreset, config) {
        PeqPresetShareCoordinator.resolvePresetToExport(activeUserPreset, config)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(m3SurfaceContainerLow())
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlyphShareNetwork(color = accentColor, modifier = Modifier.size(18.dp))
                Text(
                    text = "Export & Import Preset",
                    color = onSurfaceColor,
                    fontSize = 13.5.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GlyphClose(color = accentColor, modifier = Modifier.size(13.dp))
                Text(
                    text = "Close",
                    color = accentColor,
                    fontSize = 12.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(m3SurfaceContainerHigh().copy(alpha = 0.5f))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlyphUploadSimple(color = accentColor, modifier = Modifier.size(15.dp))
                Text(
                    text = "Export / Share Preset",
                    color = accentColor,
                    fontSize = 12.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Active: \"${presetToExport.name}\" (${String.format(Locale.US, "%+.1f dB", presetToExport.preampDb)})",
                color = onSurfaceColor,
                fontSize = 10.5.sp,
                fontFamily = OtoMonoFont
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PeqCardActionButton(
                    label = "Copy",
                    bgColor = accentColor,
                    textColor = onAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { PeqPresetShareCoordinator.copyShareCode(context, presetToExport) },
                    icon = { GlyphClipboard(color = onAccent, modifier = Modifier.size(15.dp)) }
                )

                PeqCardActionButton(
                    label = "Share",
                    bgColor = m3SurfaceContainerHigh(),
                    textColor = accentColor,
                    borderColor = accentColor.copy(alpha = 0.4f),
                    modifier = Modifier.weight(1f),
                    onClick = { PeqPresetShareCoordinator.sharePresetCode(context, presetToExport) },
                    icon = { GlyphShareNetwork(color = accentColor, modifier = Modifier.size(15.dp)) }
                )

                PeqCardActionButton(
                    label = ".json",
                    bgColor = m3SurfaceContainerHigh(),
                    textColor = onSurfaceColor,
                    borderColor = subtleBorder,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val (jsonStr, fileName) = PeqPresetShareCoordinator.buildSinglePresetJsonExport(presetToExport)
                        onExportJsonFile(jsonStr, fileName)
                    },
                    icon = { GlyphFloppyDisk(color = onSurfaceColor, modifier = Modifier.size(15.dp)) }
                )
            }

            if (allUserPresets.size > 1) {
                PeqCardActionButton(
                    label = "Backup All Presets (${allUserPresets.size}) to .json",
                    bgColor = m3SurfaceContainerLow(),
                    textColor = m3OnSurfaceVariant(),
                    borderColor = subtleBorder,
                    borderWidthDp = 0.8f,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val (jsonStr, fileName) = PeqPresetShareCoordinator.buildAllPresetsJsonExport(allUserPresets)
                        onExportJsonFile(jsonStr, fileName)
                    },
                    icon = { GlyphUploadSimple(color = m3OnSurfaceVariant(), modifier = Modifier.size(15.dp)) }
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(m3SurfaceContainerHigh().copy(alpha = 0.5f))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlyphDownloadSimple(color = accentColor, modifier = Modifier.size(15.dp))
                Text(
                    text = "Import Preset from Friend / Community",
                    color = accentColor,
                    fontSize = 12.sp,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Copy a preset code from Discord/chat, then tap below to apply it immediately:",
                color = m3OnSurfaceVariant(),
                fontSize = 10.5.sp,
                fontFamily = ModernSansFont
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PeqCardActionButton(
                    label = "Paste Clipboard",
                    bgColor = accentColor,
                    textColor = onAccent,
                    modifier = Modifier.weight(1.3f),
                    onClick = {
                        PeqPresetShareCoordinator.readClipboardOrWarn(context)?.let(onImportText)
                    },
                    icon = { GlyphClipboard(color = onAccent, modifier = Modifier.size(15.dp)) }
                )

                PeqCardActionButton(
                    label = "JSON File",
                    bgColor = m3SurfaceContainerHigh(),
                    textColor = accentColor,
                    borderColor = accentColor.copy(alpha = 0.4f),
                    modifier = Modifier.weight(1f),
                    onClick = onImportJsonFile,
                    icon = { GlyphFolderOpen(color = accentColor, modifier = Modifier.size(15.dp)) }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(m3SurfaceContainerHigh())
                    .border(0.8.dp, subtleBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (manualInputText.isEmpty()) {
                    Text(
                        text = "Or type/paste TSROSSA-PEQ1:... code here",
                        color = m3OnSurfaceVariant().copy(alpha = 0.5f),
                        fontSize = 11.sp,
                        fontFamily = ModernSansFont
                    )
                }
                BasicTextField(
                    value = manualInputText,
                    onValueChange = { manualInputText = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = onSurfaceColor,
                        fontSize = 11.5.sp,
                        fontFamily = OtoMonoFont
                    ),
                    cursorBrush = SolidColor(accentColor),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (manualInputText.isNotBlank()) {
                PeqCardActionButton(
                    label = "Import Typed Code",
                    bgColor = accentColor,
                    textColor = onAccent,
                    fontSizeSp = 12f,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onImportText(manualInputText.trim()) },
                    icon = { GlyphDownloadSimple(color = onAccent, modifier = Modifier.size(15.dp)) }
                )
            }
        }
    }
}

@Composable
private fun PeqCardActionButton(
    label: String,
    bgColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    borderWidthDp: Float = 1f,
    fontWeight: FontWeight = FontWeight.Bold,
    fontSizeSp: Float = 11.5f,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .then(
                if (borderColor != null) {
                    Modifier.border(borderWidthDp.dp, borderColor, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        icon()
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            color = textColor,
            fontSize = fontSizeSp.sp,
            fontFamily = ModernSansFont,
            fontWeight = fontWeight
        )
    }
}
