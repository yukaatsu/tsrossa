package com.yuka.musicplayer.ui.dialogs.compressor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Isolated live gain reduction / boost meter scope fed by an off-Main [StateFlow]
 * so 10 Hz JNI polling never recomposes preset cards, Transfer Curve Canvas, or parameter sliders.
 */
@Composable
internal fun CompressorLiveGainBadge(
    isEnabled: Boolean,
    gainDbFlow: StateFlow<Float>,
    accent: Color,
    disabledGrey: Color
) {
    val quantizedGainDb by gainDbFlow.collectAsState()

    val (meterColor, meterText) = when {
        !isEnabled -> disabledGrey to "BYPASS 0.0 dB"
        quantizedGainDb < -0.15f -> Color(0xFFFF7A59) to String.format(Locale.US, "GR %.1f dB", quantizedGainDb)
        quantizedGainDb > 0.15f -> Color(0xFF00E676) to String.format(Locale.US, "BOOST +%.1f dB", quantizedGainDb)
        else -> accent to "UNITY 0.0 dB"
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(meterColor.copy(alpha = 0.16f))
            .border(1.dp, meterColor.copy(alpha = 0.55f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = meterText,
            color = meterColor,
            fontSize = 10.5.sp,
            fontFamily = OtoMonoFont,
            fontWeight = FontWeight.Bold
        )
    }
}
