package com.yuka.musicplayer.ui.components.glyphs

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun GlyphGitHub(color: Color, modifier: Modifier = Modifier.size(18.dp)) {
    MaterialRoundedIconCanvas(
        svgPathData = "M208.31,75.68A59.78,59.78,0,0,0,202.93,28,8,8,0,0,0,196,24a59.75,59.75,0,0,0-48,24H124A59.75,59.75,0,0,0,76,24a8,8,0,0,0-6.93,4,59.78,59.78,0,0,0-5.38,47.68A58.14,58.14,0,0,0,56,104v8a56.06,56.06,0,0,0,48.44,55.47A39.8,39.8,0,0,0,96,192v8H72a24,24,0,0,1-24-24A40,40,0,0,0,8,136a8,8,0,0,0,0,16,24,24,0,0,1,24,24,40,40,0,0,0,40,40H96v16a8,8,0,0,0,16,0V192a24,24,0,0,1,48,0v40a8,8,0,0,0,16,0V192a39.8,39.8,0,0,0-8.44-24.53A56.06,56.06,0,0,0,216,112v-8A58.14,58.14,0,0,0,208.31,75.68ZM200,112a40,40,0,0,1-40,40H112a40,40,0,0,1-40-40v-8a41.74,41.74,0,0,1,6.9-22.48A8,8,0,0,0,80,73.83a43.81,43.81,0,0,1,.79-33.58,43.88,43.88,0,0,1,32.32,20.06A8,8,0,0,0,119.82,64h32.35a8,8,0,0,0,6.74-3.69,43.87,43.87,0,0,1,32.32-20.06A43.81,43.81,0,0,1,192,73.83a8.09,8.09,0,0,0,1,7.65A41.72,41.72,0,0,1,200,104Z",
        color = color,
        contentDescription = "GitHub",
        modifier = modifier,
        viewportSize = 256f
    )
}

@Composable
fun GlyphDiscord(color: Color, modifier: Modifier = Modifier.size(18.dp)) {
    MaterialRoundedIconCanvas(
        svgPathData = "M247.51,174.93,216.83,55.59A16.08,16.08,0,0,0,201.7,43.82l-36.5-5.22a8.1,8.1,0,0,0-9,6.22l-4.29,17.18a118.69,118.69,0,0,0-47.82,0L99.8,44.82a8.1,8.1,0,0,0-9-6.22L54.3,43.82A16.08,16.08,0,0,0,39.17,55.59L8.49,174.93a15.94,15.94,0,0,0,9.56,18.71l67.3,26.92a8,8,0,0,0,10.17-4.51l8.63-21.58a116.51,116.51,0,0,0,47.7,0l8.63,21.58a8,8,0,0,0,10.17,4.51l67.3-26.92A15.94,15.94,0,0,0,247.51,174.93ZM92,160a16,16,0,1,1,16-16A16,16,0,0,1,92,160Zm72,0a16,16,0,1,1,16-16A16,16,0,0,1,164,160Z",
        color = color,
        contentDescription = "Discord Server",
        modifier = modifier,
        viewportSize = 256f
    )
}

@Composable
fun GlyphBagiBagi(color: Color, modifier: Modifier = Modifier.size(18.dp)) {
    MaterialRoundedIconCanvas(
        svgPathData = "M240,104a32.06,32.06,0,0,0-31,24H176a32,32,0,0,0-29.88-20.47L117,97.81A32,32,0,0,0,96,90.15H48a16,16,0,0,0-16,16v64a16,16,0,0,0,16,16H188.69a31.82,31.82,0,0,0,22.62-9.37l32-32A16,16,0,0,0,240,104ZM199.31,165.31a15.89,15.89,0,0,1-11.31,4.69H48v-64H96a16,16,0,0,1,10.49,3.91l29.11,9.7a16,16,0,0,1,10.94,15.18H112a8,8,0,0,0,0,16h56a8,8,0,0,0,8-8,16,16,0,0,1,32,0,8,8,0,0,0,8,8h1.37ZM125.13,86.17a8,8,0,0,0,5.74,0C136.4,84,184,64.42,184,36a28,28,0,0,0-52-14.34A28,28,0,0,0,80,36C80,64.42,127.6,84,125.13,86.17ZM108,24a12,12,0,0,1,12,12,8,8,0,0,0,16,0,12,12,0,0,1,24,0c0,14.12-21.57,28.72-32,34.43C117.57,64.72,96,50.12,96,36A12,12,0,0,1,108,24Z",
        color = color,
        contentDescription = "Bagi-Bagi Donation",
        modifier = modifier,
        viewportSize = 256f
    )
}
