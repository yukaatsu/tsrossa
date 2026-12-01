package com.yuka.musicplayer.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMotion

/**
 * Zero-jank single-node track title composable:
 * Replaces 36-node per-character layout allocation with single-node vertical slide + fade
 * and centered/start-aligned basicMarquee on a single Skia text pass.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OtoFallingLetterTitle(
    text: String,
    color: Color,
    fontSize: TextUnit = 28.sp,
    textAlign: TextAlign = TextAlign.Start,
    isSurfaceActive: Boolean = true,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(
                animationSpec = tween(durationMillis = 220, easing = OtoMotion.EmphasizedDecelerate)
            ) { fullHeight -> -(fullHeight * 0.25f).toInt() } +
                fadeIn(animationSpec = tween(durationMillis = 200, easing = OtoMotion.EmphasizedDecelerate)))
                .togetherWith(
                    slideOutVertically(
                        animationSpec = tween(durationMillis = 140, easing = OtoMotion.EmphasizedAccelerate)
                    ) { fullHeight -> (fullHeight * 0.18f).toInt() } +
                        fadeOut(animationSpec = tween(durationMillis = 120))
                )
                .using(null)
        },
        label = "nowPlayingTitleTransition",
        modifier = modifier.fillMaxWidth()
    ) { titleText ->
        Text(
            text = titleText,
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            fontFamily = OtoDisplayFont,
            textAlign = textAlign,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isSurfaceActive) {
                        Modifier.basicMarquee(
                            iterations = Int.MAX_VALUE,
                            delayMillis = 1500,
                            velocity = 28.dp,
                            spacing = MarqueeSpacing(36.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        )
    }
}
