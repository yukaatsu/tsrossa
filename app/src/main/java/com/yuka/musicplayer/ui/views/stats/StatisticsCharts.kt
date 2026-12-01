package com.yuka.musicplayer.ui.views.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.data.stats.DailyListeningBar
import com.yuka.musicplayer.data.stats.FormatDistributionEntry
import com.yuka.musicplayer.data.stats.TimeOfDayBucket
import com.yuka.musicplayer.data.stats.formatListeningDuration
import com.yuka.musicplayer.model.ScannedMusicItem
import com.yuka.musicplayer.player.QuickMixGenerator
import com.yuka.musicplayer.ui.theme.LocalAccentPalette
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.m3GlassBorder
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow

@Composable
internal fun StatsDailyActivityChartCard(
    bars: List<DailyListeningBar>,
    modifier: Modifier = Modifier
) {
    if (bars.isEmpty()) return
    val palette = LocalAccentPalette.current
    val primary = palette.primary
    val secondary = palette.secondary
    val maxMs = bars.maxOf { it.listenMs }.coerceAtLeast(60_000L)
    var selectedIdx by remember(bars) {
        mutableIntStateOf(bars.indexOfLast { it.listenMs > 0 }.coerceAtLeast(bars.lastIndex))
    }
    val selectedBar = bars.getOrNull(selectedIdx)
    val gridColor = m3SubtleFill(0.18f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(m3SurfaceContainerLow())
            .border(1.dp, m3GlassBorder(), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Weekly Listening Activity",
                    color = m3OnSurface(),
                    fontFamily = OtoDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.5.sp
                )
                Text(
                    text = "Tap a day to inspect listening time",
                    color = m3OnSurfaceVariant(),
                    fontFamily = ModernSansFont,
                    fontSize = 11.sp
                )
            }
            if (selectedBar != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(primary.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${selectedBar.dayLabel}: ${formatListeningDuration(selectedBar.listenMs)} • ${selectedBar.plays}p",
                        color = primary,
                        fontFamily = OtoMonoFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            drawLine(
                color = gridColor,
                start = Offset(0f, size.height * 0.5f),
                end = Offset(size.width, size.height * 0.5f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )
            drawLine(
                color = gridColor,
                start = Offset(0f, size.height - 1.dp.toPx()),
                end = Offset(size.width, size.height - 1.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )

            val slotW = size.width / bars.size.coerceAtLeast(1)
            val barW = (slotW * 0.44f).coerceAtMost(24.dp.toPx())
            val radiusPx = barW * 0.45f
            val usableH = size.height - 6.dp.toPx()

            bars.forEachIndexed { idx, bar ->
                val frac = (bar.listenMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val barH = if (bar.listenMs > 0L) (usableH * frac).coerceAtLeast(8.dp.toPx()) else 4.dp.toPx()
                val left = idx * slotW + (slotW - barW) * 0.5f
                val top = size.height - barH - 2.dp.toPx()
                val barColor = when {
                    idx == selectedIdx -> primary
                    bar.listenMs > 0L -> secondary.copy(alpha = 0.72f)
                    else -> gridColor
                }
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEachIndexed { idx, bar ->
                val isSelected = idx == selectedIdx
                Text(
                    text = bar.dayLabel,
                    color = if (isSelected) primary else m3OnSurfaceVariant(),
                    fontFamily = ModernSansFont,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { selectedIdx = idx }
                        .padding(vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
internal fun StatsFormatDonutCard(
    entries: List<FormatDistributionEntry>,
    modifier: Modifier = Modifier
) {
    if (entries.isEmpty()) return
    val palette = LocalAccentPalette.current
    val segmentColors = listOf(
        palette.primary,
        palette.secondary,
        palette.tertiary,
        palette.primary.copy(alpha = 0.52f)
    )
    val topSlices = entries.take(3) + if (entries.size > 3) {
        val rest = entries.drop(3)
        listOf(
            FormatDistributionEntry(
                formatLabel = "Other",
                sessionCount = rest.sumOf { it.sessionCount },
                listenMs = rest.sumOf { it.listenMs },
                isHiRes = rest.any { it.isHiRes }
            )
        )
    } else emptyList()

    val totalWeight = topSlices.sumOf { if (it.listenMs > 0L) it.listenMs else it.sessionCount.toLong() }.coerceAtLeast(1L)
    val hiResWeight = entries.filter { it.isHiRes }
        .sumOf { if (it.listenMs > 0L) it.listenMs else it.sessionCount.toLong() }
    val hiResPct = ((hiResWeight * 100L) / totalWeight).toInt().coerceIn(0, 100)
    val trackBg = m3SurfaceContainerHigh()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(m3SurfaceContainerLow())
            .border(1.dp, m3GlassBorder(), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Audio Format & Hi-Res Mix",
            color = m3OnSurface(),
            fontFamily = OtoDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 15.5.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(88.dp)) {
                    val strokePx = 11.dp.toPx()
                    drawArc(
                        color = trackBg,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokePx)
                    )
                    var startAngle = -90f
                    topSlices.forEachIndexed { idx, slice ->
                        val weight = if (slice.listenMs > 0L) slice.listenMs else slice.sessionCount.toLong()
                        val sweep = (weight.toFloat() / totalWeight.toFloat()) * 360f
                        if (sweep > 1f) {
                            drawArc(
                                color = segmentColors.getOrElse(idx) { palette.primary },
                                startAngle = startAngle,
                                sweepAngle = (sweep - 4f).coerceAtLeast(2f),
                                useCenter = false,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                        startAngle += sweep
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$hiResPct%",
                        color = palette.primary,
                        fontFamily = OtoMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Text(
                        text = "HI-RES",
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.sp
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                topSlices.forEachIndexed { idx, slice ->
                    val dotColor = segmentColors.getOrElse(idx) { palette.primary }
                    val weight = if (slice.listenMs > 0L) slice.listenMs else slice.sessionCount.toLong()
                    val pct = ((weight * 100L) / totalWeight).toInt()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = slice.formatLabel,
                            color = m3OnSurface(),
                            fontFamily = ModernSansFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$pct%",
                            color = m3OnSurfaceVariant(),
                            fontFamily = OtoMonoFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatsListeningRhythmCard(
    buckets: List<TimeOfDayBucket>,
    modifier: Modifier = Modifier
) {
    val totalMs = buckets.sumOf { it.listenMs }
    if (buckets.isEmpty() || totalMs <= 0L) return
    val palette = LocalAccentPalette.current
    val peak = buckets.maxByOrNull { it.listenMs }
    val barColors = listOf(palette.tertiary, palette.secondary, palette.primary, palette.secondary.copy(alpha = 0.68f))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(m3SurfaceContainerLow())
            .border(1.dp, m3GlassBorder(), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Listening Rhythm",
                color = m3OnSurface(),
                fontFamily = OtoDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp
            )
            if (peak != null) {
                Text(
                    text = "Peak: ${peak.bucketLabel}",
                    color = palette.secondary,
                    fontFamily = ModernSansFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            buckets.forEachIndexed { idx, bucket ->
                val share = (bucket.listenMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                val barColor = barColors.getOrElse(idx) { palette.primary }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bucket.bucketLabel,
                        color = m3OnSurfaceVariant(),
                        fontFamily = ModernSansFont,
                        fontSize = 11.5.sp,
                        modifier = Modifier.width(68.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(m3SurfaceContainerHigh())
                    ) {
                        if (share > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(share.coerceAtLeast(0.04f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(barColor)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatListeningDuration(bucket.listenMs),
                        color = m3OnSurface(),
                        fontFamily = OtoMonoFont,
                        fontSize = 11.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(48.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun StatsLibraryGenresCard(
    scannedItems: List<ScannedMusicItem>,
    modifier: Modifier = Modifier
) {
    val genreCounts = remember(scannedItems) {
        scannedItems.asSequence()
            .filter { it.isSupported }
            .map { QuickMixGenerator.normalizeGenreFamily(it.genre) }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(4)
    }
    if (genreCounts.isEmpty()) return

    val palette = LocalAccentPalette.current
    val maxCount = genreCounts.first().value.coerceAtLeast(1)
    val chipColors = listOf(palette.primary, palette.secondary, palette.tertiary, palette.primary.copy(alpha = 0.72f))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(m3SurfaceContainerLow())
            .border(1.dp, m3GlassBorder(), RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Library Genre Profile",
            color = m3OnSurface(),
            fontFamily = OtoDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 15.5.sp
        )
        genreCounts.forEachIndexed { idx, (genre, count) ->
            val share = (count.toFloat() / maxCount.toFloat()).coerceIn(0.06f, 1f)
            val color = chipColors.getOrElse(idx) { palette.primary }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = genre,
                        color = m3OnSurface(),
                        fontFamily = ModernSansFont,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.5.sp
                    )
                    Text(
                        text = "$count tracks",
                        color = color,
                        fontFamily = OtoMonoFont,
                        fontSize = 11.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(m3SurfaceContainerHigh())
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(share)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(color)
                    )
                }
            }
        }
    }
}
