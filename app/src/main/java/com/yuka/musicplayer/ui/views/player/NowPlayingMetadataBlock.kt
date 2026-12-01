package com.yuka.musicplayer.ui.views.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.components.OtoFallingLetterTitle
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant

@Composable
internal fun NowPlayingMetadataBlock(
    track: TrackInfo,
    centered: Boolean,
    titleFontSize: TextUnit,
    artistFontSize: TextUnit = 15.sp,
    isSurfaceActive: Boolean = true,
    sheetProgressProvider: () -> Float = { 1f },
    onHeroMetaCoordinatesChanged: ((LayoutCoordinates, Float, Float, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start

    Column(
        horizontalAlignment = alignment,
        modifier = modifier
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    onHeroMetaCoordinatesChanged?.invoke(
                        coords,
                        titleFontSize.value,
                        artistFontSize.value,
                        centered
                    )
                }
            }
            .graphicsLayer {
                val p = sheetProgressProvider()
                alpha = if (p < 0.9995f) 0f else 1f
            }
    ) {
        OtoFallingLetterTitle(
            text = track.title,
            color = m3OnSurface(),
            fontSize = titleFontSize,
            textAlign = textAlign,
            isSurfaceActive = isSurfaceActive,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(4.dp))

        val artistText = if (track.album.isNotEmpty() && !track.album.equals("Unknown Album", ignoreCase = true)) {
            "${track.artist}  •  ${track.album}"
        } else {
            track.artist
        }

        AnimatedContent(
            targetState = artistText,
            transitionSpec = {
                (fadeIn(tween(OtoMotion.TextCrossfadeMs)) togetherWith fadeOut(tween(120))).using(null)
            },
            label = "trackArtistCrossfade"
        ) { animatedArtist ->
            @OptIn(ExperimentalFoundationApi::class)
            Text(
                text = animatedArtist,
                color = m3OnSurfaceVariant(),
                fontSize = artistFontSize,
                fontFamily = OtoBodyFont,
                fontWeight = FontWeight.Medium,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isSurfaceActive) {
                            Modifier.basicMarquee(
                                iterations = Int.MAX_VALUE,
                                delayMillis = 1500,
                                velocity = 24.dp,
                                spacing = MarqueeSpacing(36.dp)
                            )
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}
