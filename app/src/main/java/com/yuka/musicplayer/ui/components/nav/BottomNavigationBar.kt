package com.yuka.musicplayer.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceContainer

private val NavDestinations = listOf(
    ViewState.HOME to "Home",
    ViewState.LIBRARY to "Songs",
    ViewState.FOLDERS to "Folders",
    ViewState.PLAYLIST to "Playlists"
)

private val ActivePillShape = RoundedCornerShape(15.dp)

private fun resolveDestinationIndex(view: ViewState): Int {
    val idx = NavDestinations.indexOfFirst { it.first == view }
    return if (idx >= 0) idx else 0
}

/**
 * Edge-to-Edge Material 3 NavigationBar with a single GPU-driven sliding indicator pill:
 * - Zero `animate*AsState` per-tab recomposition storm.
 * - Zero long-press disambiguation delay: taps fire immediately with Frame-0 optimistic indicator glide.
 */
@Composable
fun BottomNavigationBar(
    currentView: ViewState,
    onNavClick: (ViewState) -> Unit
) {
    val accent = LocalAccentColor.current
    val navBarBg = m3SurfaceContainer().copy(alpha = 1f)
    val inactiveColor = m3OnSurfaceVariant()

    var optimisticSelectedView by remember(currentView) { mutableStateOf(currentView) }
    val targetIndex = resolveDestinationIndex(optimisticSelectedView)
    val indicatorIndexAnim = remember { Animatable(targetIndex.toFloat()) }

    LaunchedEffect(targetIndex) {
        indicatorIndexAnim.animateTo(
            targetValue = targetIndex.toFloat(),
            animationSpec = spring(dampingRatio = 0.84f, stiffness = 680f)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(navBarBg)
            .navigationBarsPadding()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .padding(horizontal = 8.dp)
        ) {
            val slotWidthDp = maxWidth / NavDestinations.size
            val pillWidthDp = 56.dp

            // Single shared GPU-translated active indicator pill (0 recompositions per frame)
            Box(
                modifier = Modifier
                    .padding(top = 11.dp)
                    .width(pillWidthDp)
                    .height(30.dp)
                    .graphicsLayer {
                        val slotPx = slotWidthDp.toPx()
                        val pillPx = pillWidthDp.toPx()
                        translationX = (indicatorIndexAnim.value * slotPx) + ((slotPx - pillPx) * 0.5f)
                    }
                    .background(accent.copy(alpha = 0.20f), ActivePillShape)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavDestinations.forEach { (view, label) ->
                    val isSelected = optimisticSelectedView == view
                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                val s = if (isPressed) 0.92f else 1f
                                scaleX = s
                                scaleY = s
                            }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                if (optimisticSelectedView != view) {
                                    optimisticSelectedView = view
                                }
                                onNavClick(view)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(pillWidthDp)
                                    .height(30.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                val iconColor = if (isSelected) accent else inactiveColor
                                when (view) {
                                    ViewState.HOME -> GlyphHome(color = iconColor, modifier = Modifier.size(21.dp), filled = isSelected)
                                    ViewState.LIBRARY -> GlyphLibrary(color = iconColor, modifier = Modifier.size(21.dp), filled = isSelected)
                                    ViewState.FOLDERS -> GlyphFolder(color = iconColor, modifier = Modifier.size(21.dp), filled = isSelected)
                                    ViewState.PLAYLIST -> GlyphPlaylists(color = iconColor, modifier = Modifier.size(21.dp))
                                    else -> GlyphNowPlaying(color = iconColor, modifier = Modifier.size(21.dp))
                                }
                            }

                            Box(
                                modifier = Modifier.height(18.dp),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) accent else inactiveColor.copy(alpha = 0.72f),
                                    fontSize = 11.5.sp,
                                    fontFamily = OtoBodyFont,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
