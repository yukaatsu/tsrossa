package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.glyphs.GlyphEqualizer
import com.yuka.musicplayer.ui.components.glyphs.GlyphUsbDac
import com.yuka.musicplayer.ui.components.OtoDialogScaffold
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurface

@Composable
fun PeqDspSwitchNoticeDialog(
    visible: Boolean,
    title: String = "Switched to Universal 64-Bit DSP",
    subtitle: String = "DSP & Volume Architecture Sync",
    message: String = "Because Parametric EQ (PEQ) is enabled, volume control has automatically switched from Hybrid Hardware UAC to Universal 64-Bit DSP. This ensures 10-band biquad filtering runs at full 64-bit floating-point precision.",
    confirmText: String = "Yes",
    cancelText: String = "No",
    onConfirm: (() -> Unit)? = null,
    onDismissRequest: () -> Unit
) {
    val accent = LocalAccentColor.current

    CyberBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        wrapHeight = true,
        maxWidth = 420.dp
    ) {
        OtoDialogScaffold(
            title = title,
            description = subtitle,
            icon = { DspNoticeIcon(title = title, subtitle = subtitle, color = accent) },
            negativeText = if (onConfirm != null) cancelText else null,
            onNegative = if (onConfirm != null) onDismissRequest else null,
            positiveText = if (onConfirm != null) confirmText else if (confirmText != "Yes") confirmText else "OK",
            onPositive = {
                if (onConfirm != null) {
                    onConfirm()
                } else {
                    onDismissRequest()
                }
            }
        ) {
            Text(
                text = message,
                color = m3OnSurface(),
                fontSize = 13.sp,
                fontFamily = ModernSansFont,
                lineHeight = 19.sp
            )
        }
    }
}

@Composable
private fun DspNoticeIcon(
    title: String,
    subtitle: String,
    color: Color
) {
    val isUsbDacNotice = title.contains("USB", ignoreCase = true) ||
        title.contains("DAC", ignoreCase = true) ||
        subtitle.contains("USB", ignoreCase = true)
    if (isUsbDacNotice) {
        GlyphUsbDac(color = color, modifier = Modifier.size(22.dp))
    } else {
        GlyphEqualizer(color = color, modifier = Modifier.size(22.dp))
    }
}
