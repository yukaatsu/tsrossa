package com.yuka.musicplayer.ui.dialogs.compressor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

@Composable
internal fun CompressorTransferCurveCard(
    curvePoints: List<Pair<Float, Float>>,
    floorThresholdDb: Float,
    downThresholdDb: Float,
    upThresholdDb: Float,
    sectionAlpha: Float,
    subtleBorder: Color,
    effectiveAccent: Color,
    onSurfaceColor: Color,
    onSurfaceVar: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .graphicsLayer { alpha = sectionAlpha }
            .clip(RoundedCornerShape(14.dp))
            .background(m3SurfaceContainerLow())
            .border(1.dp, subtleBorder, RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        val refDash = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f) }
        val gateDash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }
        val gridDbs = remember { floatArrayOf(-60f, -48f, -36f, -24f, -12f) }
        val curveStroke = remember { Stroke(width = 3.2f, cap = StrokeCap.Round) }

        Spacer(
            modifier = Modifier
                .matchParentSize()
                .drawWithCache {
                    val minDb = -72f
                    val maxDb = 0f
                    val span = maxDb - minDb
                    fun xOf(db: Float): Float = ((db - minDb) / span).coerceIn(0f, 1f) * size.width
                    fun yOf(db: Float): Float = (1f - ((db - minDb) / span).coerceIn(0f, 1f)) * size.height

                    val gridColor = onSurfaceColor.copy(alpha = 0.08f)
                    val refColor = onSurfaceColor.copy(alpha = 0.25f)
                    val gateColor = Color(0xFFFFB74D).copy(alpha = 0.55f)
                    val floorX = xOf(floorThresholdDb)
                    val downThreshPt = Offset(xOf(downThresholdDb), yOf(downThresholdDb))
                    val upThreshPt = Offset(xOf(upThresholdDb), yOf(upThresholdDb))
                    val transferPath = if (curvePoints.isNotEmpty()) {
                        Path().apply {
                            curvePoints.forEachIndexed { idx, (inDb, outDb) ->
                                val px = xOf(inDb)
                                val py = yOf(outDb)
                                if (idx == 0) moveTo(px, py) else lineTo(px, py)
                            }
                        }
                    } else {
                        null
                    }

                    onDrawBehind {
                        for (db in gridDbs) {
                            val x = xOf(db)
                            val y = yOf(db)
                            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        }

                        drawLine(
                            color = refColor,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, 0f),
                            strokeWidth = 1.5f,
                            pathEffect = refDash
                        )

                        drawLine(
                            color = gateColor,
                            start = Offset(floorX, 0f),
                            end = Offset(floorX, size.height),
                            strokeWidth = 1.5f,
                            pathEffect = gateDash
                        )

                        if (transferPath != null) {
                            drawPath(
                                path = transferPath,
                                color = effectiveAccent,
                                style = curveStroke
                            )
                        }

                        drawCircle(color = Color(0xFFFF7A59), radius = 4.5f, center = downThreshPt)
                        drawCircle(color = Color(0xFF00E676), radius = 4.5f, center = upThreshPt)
                    }
                }
        )

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "TRANSFER CURVE (-72..0 dBFS)",
                color = onSurfaceVar,
                fontSize = 9.5.sp,
                fontFamily = OtoMonoFont,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "GATE ${floorThresholdDb.toInt()} dBFS",
                color = Color(0xFFFFB74D),
                fontSize = 9.5.sp,
                fontFamily = OtoMonoFont,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
