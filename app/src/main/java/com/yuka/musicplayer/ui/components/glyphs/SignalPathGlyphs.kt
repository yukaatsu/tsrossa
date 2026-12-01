package com.yuka.musicplayer.ui.components.glyphs

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Material Symbols Rounded and acoustic Signal Path glyphs built on the 24x24 GPU canvas engine.
 */

@Composable
fun GlyphAudioFile(color: Color, modifier: Modifier = Modifier.size(20.dp), filled: Boolean = false) {
    val path = if (filled) {
        "M6 22q-.825 0-1.412-.587T4 20V4q0-.825.588-1.412T6 2h7.175q.4 0 .763.15t.637.425l4.85 4.85q.275.275.425.638t.15.762V20q0 .825-.587 1.413T18 22zm7-14q0 .425.288.713T14 9h4l-5-5zm-2.25 11q.95 0 1.6-.65t.65-1.6V13h2q.425 0 .713-.288T16 12t-.288-.712T15 11h-2q-.425 0-.712.288T12 12v2.875q-.275-.2-.587-.288t-.663-.087q-.95 0-1.6.65t-.65 1.6t.65 1.6t1.6.65"
    } else {
        "M10.75 19q.95 0 1.6-.65t.65-1.6V13h2q.425 0 .713-.288T16 12t-.288-.712T15 11h-2q-.425 0-.712.288T12 12v2.875q-.275-.2-.587-.288t-.663-.087q-.95 0-1.6.65t-.65 1.6t.65 1.6t1.6.65M6 22q-.825 0-1.412-.587T4 20V4q0-.825.588-1.412T6 2h7.175q.4 0 .763.15t.637.425l4.85 4.85q.275.275.425.638t.15.762V20q0 .825-.587 1.413T18 22zm7-14V4H6v16h12V9h-4q-.425 0-.712-.288T13 8M6 4v5zv16z"
    }
    MaterialRoundedIconCanvas(
        svgPathData = path,
        color = color,
        contentDescription = "Source Audio File",
        modifier = modifier
    )
}

@Composable
fun GlyphDecoderCpu(color: Color, modifier: Modifier = Modifier.size(20.dp), filled: Boolean = false) {
    val path = if (filled) {
        "M9 14v-4q0-.425.288-.712T10 9h4q.425 0 .713.288T15 10v4q0 .425-.288.713T14 15h-4q-.425 0-.712-.288T9 14m0 6v-1H7q-.825 0-1.412-.587T5 17v-2H4q-.425 0-.712-.288T3 14t.288-.712T4 13h1v-2H4q-.425 0-.712-.288T3 10t.288-.712T4 9h1V7q0-.825.588-1.412T7 5h2V4q0-.425.288-.712T10 3t.713.288T11 4v1h2V4q0-.425.288-.712T14 3t.713.288T15 4v1h2q.825 0 1.413.588T19 7v2h1q.425 0 .713.288T21 10t-.288.713T20 11h-1v2h1q.425 0 .713.288T21 14t-.288.713T20 15h-1v2q0 .825-.587 1.413T17 19h-2v1q0 .425-.288.713T14 21t-.712-.288T13 20v-1h-2v1q0 .425-.288.713T10 21t-.712-.288T9 20m8-3V7H7v10z"
    } else {
        "M9 14v-4q0-.425.288-.712T10 9h4q.425 0 .713.288T15 10v4q0 .425-.288.713T14 15h-4q-.425 0-.712-.288T9 14m2-1h2v-2h-2zm-2 7v-1H7q-.825 0-1.412-.587T5 17v-2H4q-.425 0-.712-.288T3 14t.288-.712T4 13h1v-2H4q-.425 0-.712-.288T3 10t.288-.712T4 9h1V7q0-.825.588-1.412T7 5h2V4q0-.425.288-.712T10 3t.713.288T11 4v1h2V4q0-.425.288-.712T14 3t.713.288T15 4v1h2q.825 0 1.413.588T19 7v2h1q.425 0 .713.288T21 10t-.288.713T20 11h-1v2h1q.425 0 .713.288T21 14t-.288.713T20 15h-1v2q0 .825-.587 1.413T17 19h-2v1q0 .425-.288.713T14 21t-.712-.288T13 20v-1h-2v1q0 .425-.288.713T10 21t-.712-.288T9 20m8-3V7H7v10zm-5-5"
    }
    MaterialRoundedIconCanvas(
        svgPathData = path,
        color = color,
        contentDescription = "Decoder and Buffer",
        modifier = modifier
    )
}

@Composable
fun GlyphSealCheck(color: Color, modifier: Modifier = Modifier.size(20.dp), filled: Boolean = false) {
    val path = if (filled) {
        "M10.95 12.7L9.5 11.275Q9.225 11 8.813 11t-.713.3q-.275.275-.275.7t.275.7l2.15 2.15q.3.3.7.3t.7-.3l4.25-4.25q.3-.3.287-.7t-.287-.7q-.3-.3-.712-.312t-.713.287zm-2.8 9.05L6.7 19.3l-2.75-.6q-.375-.075-.6-.387t-.175-.688L3.45 14.8l-1.875-2.15q-.25-.275-.25-.65t.25-.65L3.45 9.2l-.275-2.825q-.05-.375.175-.688t.6-.387l2.75-.6l1.45-2.45q.2-.325.55-.438t.7.038l2.6 1.1l2.6-1.1q.35-.15.7-.038t.55.438L17.3 4.7l2.75.6q.375.075.6.388t.175.687L20.55 9.2l1.875 2.15q.25.275.25.65t-.25.65L20.55 14.8l.275 2.825q.05.375-.175.688t-.6.387l-2.75.6l-1.45 2.45q-.2.325-.55.438t-.7-.038l-2.6-1.1l-2.6 1.1q-.35.15-.7.038t-.55-.438"
    } else {
        "M10.95 12.7L9.5 11.275Q9.225 11 8.813 11t-.713.3q-.275.275-.275.7t.275.7l2.15 2.15q.3.3.7.3t.7-.3l4.25-4.25q.3-.3.287-.7t-.287-.7q-.3-.3-.712-.312t-.713.287zm-2.8 9.05L6.7 19.3l-2.75-.6q-.375-.075-.6-.387t-.175-.688L3.45 14.8l-1.875-2.15q-.25-.275-.25-.65t.25-.65L3.45 9.2l-.275-2.825q-.05-.375.175-.688t.6-.387l2.75-.6l1.45-2.45q.2-.325.55-.438t.7.038l2.6 1.1l2.6-1.1q.35-.15.7-.038t.55.438L17.3 4.7l2.75.6q.375.075.6.388t.175.687L20.55 9.2l1.875 2.15q.25.275.25.65t-.25.65L20.55 14.8l.275 2.825q.05.375-.175.688t-.6.387l-2.75.6l-1.45 2.45q-.2.325-.55.438t-.7-.038l-2.6-1.1l-2.6 1.1q-.35.15-.7.038t-.55-.438m1.3-1.8l2.55-1.1l2.6 1.1l1.4-2.4l2.75-.65l-.25-2.8l1.85-2.1l-1.85-2.15l.25-2.8l-2.75-.6l-1.45-2.4L12 5.15l-2.6-1.1L8 6.45l-2.75.6l.25 2.8L3.65 12l1.85 2.1l-.25 2.85l2.75.6zM12 12"
    }
    MaterialRoundedIconCanvas(
        svgPathData = path,
        color = color,
        contentDescription = "Bit-Perfect Verified",
        modifier = modifier
    )
}

@Composable
fun GlyphDynamicsWave(color: Color, modifier: Modifier = Modifier.size(20.dp)) {
    MaterialRoundedIconCanvas(
        svgPathData = "M2.5,12 C6,4.5 9,4.5 12,12 C15,19.5 18,19.5 21.5,12",
        color = color,
        contentDescription = "Dynamics Compressor",
        modifier = modifier,
        filled = false,
        strokeWidthFraction = 2.0f / 24f
    )
}

@Composable
fun GlyphDitherSparkle(color: Color, modifier: Modifier = Modifier.size(20.dp), filled: Boolean = false) {
    GlyphSparkle(color = color, modifier = modifier, filled = filled)
}

@Composable
fun GlyphDirectUsbLink(color: Color, modifier: Modifier = Modifier.size(20.dp)) {
    MaterialRoundedIconCanvas(
        svgPathData = "M5 21q-.425 0-.712-.288T4 20v-1q-.275-.275-.638-.437T3 18v-3q0-.425.288-.712T4 14h1V7q0-1.65 1.175-2.825T9 3t2.825 1.175T13 7v10q0 .825.588 1.413T15 19t1.413-.587T17 17v-7h-1q-.425 0-.712-.288T15 9V6q0-.4.363-.562T16 5V4q0-.425.288-.712T17 3h2q.425 0 .713.288T20 4v1q.275.275.638.438T21 6v3q0 .425-.288.713T20 10h-1v7q0 1.65-1.175 2.825T15 21t-2.825-1.175T11 17V7q0-.825-.587-1.412T9 5t-1.412.588T7 7v7h1q.425 0 .713.288T9 15v3q0 .4-.363.563T8 19v1q0 .425-.288.713T7 21z",
        color = color,
        contentDescription = "Direct USB Transport",
        modifier = modifier
    )
}

@Composable
fun GlyphUsbDac(color: Color, modifier: Modifier = Modifier.size(20.dp)) {
    MaterialRoundedIconCanvas(
        svgPathData = "M10.588 21.413Q10 20.825 10 20q0-.525.275-.975T11 18.3V16H8q-.825 0-1.412-.587T6 14v-2.3q-.45-.225-.725-.675T5 10q0-.825.588-1.413T7 8t1.413.588T9 10q0 .575-.275 1T8 11.7V14h3V6h-1q-.3 0-.45-.275T9.6 5.2l2-2.675q.15-.2.4-.2t.4.2l2 2.675q.2.25.05.525T14 6h-1v8h3v-2h-.5q-.2 0-.35-.15T15 11.5v-3q0-.2.15-.35T15.5 8h3q.2 0 .35.15t.15.35v3q0 .2-.15.35t-.35.15H18v2q0 .825-.587 1.413T16 16h-3v2.3q.475.25.738.7T14 20q0 .825-.587 1.413T12 22t-1.412-.587",
        color = color,
        contentDescription = "USB DAC Output Device",
        modifier = modifier
    )
}

@Composable
fun GlyphSignalPulse(color: Color, modifier: Modifier = Modifier.size(18.dp)) {
    MaterialRoundedIconCanvas(
        svgPathData = "M2 6q0-.825.588-1.412T4 4h16q.825 0 1.413.588T22 6v2q0 .425-.288.713T21 9t-.712-.288T20 8V6H4v2q0 .425-.288.713T3 9t-.712-.288T2 8zm2 14q-.825 0-1.412-.587T2 18v-2q0-.425.288-.712T3 15t.713.288T4 16v2h16v-2q0-.425.288-.712T21 15t.713.288T22 16v2q0 .825-.587 1.413T20 20zm6.525-3.137q.25-.138.375-.413l3.1-6.2l1.1 2.2q.125.275.375.413T16 13h5q.425 0 .713-.288T22 12t-.288-.712T21 11h-4.375L14.9 7.55q-.125-.275-.375-.387T14 7.05t-.525.113t-.375.387l-3.1 6.2l-1.1-2.2q-.125-.275-.375-.413T8 11H3q-.425 0-.712.288T2 12t.288.713T3 13h4.375L9.1 16.45q.125.275.375.413T10 17t.525-.137M12 12",
        color = color,
        contentDescription = "Signal Path",
        modifier = modifier
    )
}

@Composable
fun GlyphDspStack(color: Color, modifier: Modifier = Modifier.size(18.dp), filled: Boolean = false) {
    val path = if (filled) {
        "M4.025 14.85q-.4-.3-.387-.787t.412-.788q.275-.2.6-.2t.6.2L12 18.5l6.75-5.225q.275-.2.6-.2t.6.2q.4.3.413.787t-.388.788l-6.75 5.25q-.55.425-1.225.425t-1.225-.425zm6.75.2l-5.75-4.475Q4.25 9.975 4.25 9t.775-1.575l5.75-4.475q.55-.425 1.225-.425t1.225.425l5.75 4.475q.775.6.775 1.575t-.775 1.575l-5.75 4.475q-.55.425-1.225.425t-1.225-.425"
    } else {
        "M4.025 14.85q-.4-.3-.387-.787t.412-.788q.275-.2.6-.2t.6.2L12 18.5l6.75-5.225q.275-.2.6-.2t.6.2q.4.3.413.787t-.388.788l-6.75 5.25q-.55.425-1.225.425t-1.225-.425zm6.75.2l-5.75-4.475Q4.25 9.975 4.25 9t.775-1.575l5.75-4.475q.55-.425 1.225-.425t1.225.425l5.75 4.475q.775.6.775 1.575t-.775 1.575l-5.75 4.475q-.55.425-1.225.425t-1.225-.425M12 13.45L17.75 9L12 4.55L6.25 9zM12 9"
    }
    MaterialRoundedIconCanvas(
        svgPathData = path,
        color = color,
        contentDescription = "Active DSP Stack",
        modifier = modifier
    )
}

/**
 * Symmetrical concentric lossless acoustic wave emblem for CD-quality Lossless audio.
 */
@Composable
fun GlyphLosslessBadge(color: Color, modifier: Modifier = Modifier.size(15.dp)) {
    MaterialRoundedIconCanvas(
        svgPathData = "M12,6 V18 M8.6,8.2 C6.9,10.2 6.9,13.8 8.6,15.8 M15.4,8.2 C17.1,10.2 17.1,13.8 15.4,15.8 M5.2,6.2 C2.6,9.4 2.6,14.6 5.2,17.8 M18.8,6.2 C21.4,9.4 21.4,14.6 18.8,17.8",
        color = color,
        contentDescription = "Lossless Audio",
        modifier = modifier,
        filled = false,
        strokeWidthFraction = 1.9f / 24f
    )
}

/**
 * Distinct Hi-Res Lossless emblem combining mirrored lossless acoustic waves with a tall
 * central harmonic master diamond representing extended resolution (>=24-bit / >48 kHz).
 */
@Composable
fun GlyphHiResLosslessBadge(color: Color, modifier: Modifier = Modifier.size(15.dp)) {
    MaterialRoundedIconCanvas(
        svgPathData = "M12,4.5 L14,12 L12,19.5 L10,12 Z M8.2,8.8 C6.7,10.6 6.7,13.4 8.2,15.2 M15.8,8.8 C17.3,10.6 17.3,13.4 15.8,15.2 M4.8,6.8 C2.4,9.6 2.4,14.4 4.8,17.2 M19.2,6.8 C21.6,9.6 21.6,14.4 19.2,17.2",
        color = color,
        contentDescription = "Hi-Res Lossless Audio",
        modifier = modifier,
        filled = false,
        strokeWidthFraction = 1.85f / 24f
    )
}

/**
 * Minimal acoustic graphic-eq glyph for fallback codec labels.
 */
@Composable
fun GlyphAudioCodecBadge(color: Color, modifier: Modifier = Modifier.size(14.dp)) {
    GlyphNowPlaying(color = color, modifier = modifier)
}
