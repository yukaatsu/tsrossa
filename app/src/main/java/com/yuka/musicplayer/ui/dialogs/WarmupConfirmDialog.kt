package com.yuka.musicplayer.ui.dialogs

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.components.CyberBottomSheet
import com.yuka.musicplayer.ui.components.glyphs.GlyphUsbDac
import com.yuka.musicplayer.ui.components.OtoDialogScaffold
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant

@Composable
fun WarmupConfirmDialog(
    visible: Boolean,
    dacName: String,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit
) {
    val accent = LocalAccentColor.current

    CyberBottomSheet(
        visible = visible,
        onDismissRequest = onDismissRequest,
        maxWidth = 420.dp,
        wrapHeight = true
    ) {
        OtoDialogScaffold(
            title = "USB DAC Warm-up",
            description = "Start a hardware warm-up cycle on '$dacName'?",
            icon = { GlyphUsbDac(color = accent, modifier = Modifier.size(22.dp)) },
            negativeText = "Cancel",
            onNegative = onDismissRequest,
            positiveText = "Start",
            onPositive = {
                onDismissRequest()
                onConfirm()
            }
        ) {
            Text(
                text = "This plays a stepped frequency sweep to stabilize the DAC clock oscillators and analog output stage.",
                color = m3OnSurfaceVariant(),
                fontSize = 12.5.sp,
                fontFamily = ModernSansFont,
                lineHeight = 18.sp
            )
        }
    }
}
