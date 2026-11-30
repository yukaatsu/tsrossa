package com.yuka.musicplayer.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMonoFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerHigh
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal fun shouldDismissDrawerOnRelease(
    offsetX: Float,
    velocityX: Float,
    drawerWidthPx: Float
): Boolean {
    if (drawerWidthPx <= 0f) return false
    return offsetX <= -drawerWidthPx * 0.35f || velocityX < -600f
}

/**
 * Oto Music-inspired Navigation Drawer (res/layout/ij.xml + eo.xml + d6.xml):
 * - 312.dp left drawer with Now Playing Hero Header, 52.dp destinations, and 1:1 swipe-left close.
 */
@Composable
fun OtoNavigationDrawer(
    visible: Boolean,
    onDismiss: () -> Unit,
    currentTrack: TrackInfo?,
    backdropBitmap: ImageBitmap?,
    isDacConnected: Boolean,
    isBitPerfectDirectPass: Boolean,
    isPeqActive: Boolean,
    isCompressorActive: Boolean,
    currentVolume: Float,
    musicFolderName: String,
    hasUpdateAvailable: Boolean,
    onOpenSignalPath: () -> Unit,
    onTriggerDacWarmup: () -> Unit = {},
    onOpenPeq: () -> Unit,
    onOpenVolume: () -> Unit,
    onOpenSystemLogs: () -> Unit,
    onOpenFolderPicker: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val density = LocalDensity.current
    val drawerWidthDp = 312.dp
    val drawerWidthPx = with(density) { drawerWidthDp.toPx() }
    val offsetXAnim = remember { Animatable(-drawerWidthPx) }
    var isComposed by remember { mutableStateOf(visible) }
    val coroutineScope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val dispatchDrawerAction: (() -> Unit) -> Unit = { action ->
        currentOnDismiss()
        coroutineScope.launch {
            kotlinx.coroutines.delay(110)
            action()
        }
    }

    LaunchedEffect(visible, drawerWidthPx) {
        if (visible) {
            val wasClosed = !isComposed || offsetXAnim.value <= -drawerWidthPx + 1f
            isComposed = true
            if (wasClosed) {
                offsetXAnim.snapTo(-drawerWidthPx)
            }
            offsetXAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(OtoMotion.DrawerEnterMs, easing = OtoMotion.EmphasizedDecelerate)
            )
        } else if (isComposed) {
            offsetXAnim.animateTo(
                targetValue = -drawerWidthPx,
                animationSpec = tween(OtoMotion.DrawerExitMs, easing = OtoMotion.EmphasizedAccelerate)
            )
            isComposed = false
        }
    }

    if (!isComposed && !visible) return

    BackHandler(enabled = visible) {
        currentOnDismiss()
    }

    val drawerSwipeModifier = Modifier.pointerInput(drawerWidthPx) {
        val velocityTracker = VelocityTracker()
        detectHorizontalDragGestures(
            onDragStart = {
                velocityTracker.resetTracking()
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                coroutineScope.launch {
                    val next = (offsetXAnim.value + dragAmount).coerceIn(-drawerWidthPx, 0f)
                    offsetXAnim.snapTo(next)
                }
            },
            onDragEnd = {
                val velocityX = velocityTracker.calculateVelocity().x
                coroutineScope.launch {
                    if (shouldDismissDrawerOnRelease(offsetXAnim.value, velocityX, drawerWidthPx)) {
                        offsetXAnim.animateTo(
                            targetValue = -drawerWidthPx,
                            animationSpec = tween(OtoMotion.DrawerExitMs, easing = OtoMotion.EmphasizedAccelerate)
                        )
                        isComposed = false
                        currentOnDismiss()
                    } else {
                        offsetXAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = OtoMotion.SheetSettleSpring
                        )
                    }
                }
            },
            onDragCancel = {
                coroutineScope.launch {
                    offsetXAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = OtoMotion.SheetSettleSpring
                    )
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(drawerSwipeModifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val openFraction = (1f + (offsetXAnim.value / drawerWidthPx)).coerceIn(0f, 1f)
                    if (openFraction > 0.001f) {
                        drawRect(Color.Black.copy(alpha = 0.48f * openFraction))
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { currentOnDismiss() }
                )
        )

        val accent = LocalAccentColor.current
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(drawerWidthDp)
                .fillMaxHeight()
                .graphicsLayer {
                    translationX = offsetXAnim.value.roundToInt().toFloat()
                }
                .clip(RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
                .background(m3SurfaceBase().copy(alpha = 1f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .navigationBarsPadding()
        ) {
                // Hero Banner (res/layout/eo.xml)
                DrawerHeroHeader(
                    currentTrack = currentTrack,
                    backdropBitmap = backdropBitmap,
                    accent = accent
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    OtoSectionEyebrow(
                        text = "Audio Engine",
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )

                    val signalBadge = when {
                        !isDacConnected -> "OFF"
                        isBitPerfectDirectPass -> "BIT-PERFECT"
                        else -> "UAC2"
                    }
                    DrawerMenuRow(
                        title = "USB DAC & Signal Path",
                        trailingBadge = signalBadge,
                        highlighted = isDacConnected,
                        icon = { GlyphUsbDac(color = if (isDacConnected) accent else m3OnSurface(), modifier = Modifier.size(21.dp)) },
                        onClick = { dispatchDrawerAction(onOpenSignalPath) },
                        onLongClick = { dispatchDrawerAction(onTriggerDacWarmup) }
                    )

                    val dspBadge = when {
                        isPeqActive && isCompressorActive -> "PEQ + DYN"
                        isPeqActive -> "PEQ ON"
                        isCompressorActive -> "DYN ON"
                        else -> "FLAT"
                    }
                    DrawerMenuRow(
                        title = "Audio DSP Studio",
                        trailingBadge = dspBadge,
                        highlighted = isPeqActive || isCompressorActive,
                        icon = { GlyphEqualizer(color = if (isPeqActive || isCompressorActive) accent else m3OnSurface(), modifier = Modifier.size(21.dp)) },
                        onClick = { dispatchDrawerAction(onOpenPeq) }
                    )

                    DrawerMenuRow(
                        title = "Precision Volume",
                        trailingBadge = "${(currentVolume * 100f).toInt()}%",
                        icon = { GlyphVolume(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                        onClick = { dispatchDrawerAction(onOpenVolume) }
                    )

                    DrawerMenuRow(
                        title = "System Logs & Diagnostics",
                        icon = { GlyphSignalPulse(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                        onClick = { dispatchDrawerAction(onOpenSystemLogs) }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OtoSectionEyebrow(
                        text = "Library & App",
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )

                    DrawerMenuRow(
                        title = "Music Folder",
                        trailingBadge = musicFolderName,
                        icon = { GlyphFolder(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                        onClick = { dispatchDrawerAction(onOpenFolderPicker) }
                    )

                    DrawerMenuRow(
                        title = "Rescan Library",
                        icon = { GlyphRefresh(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                        onClick = { dispatchDrawerAction(onRefreshLibrary) }
                    )

                    DrawerMenuRow(
                        title = "Settings",
                        icon = { GlyphSettings(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                        onClick = { dispatchDrawerAction(onOpenSettings) }
                    )

                    DrawerMenuRow(
                        title = "Updates",
                        trailingBadge = if (hasUpdateAvailable) "NEW" else null,
                        highlighted = hasUpdateAvailable,
                        icon = { GlyphUpdate(color = if (hasUpdateAvailable) Color(0xFF4ADE80) else m3OnSurface(), modifier = Modifier.size(21.dp)) },
                        onClick = { dispatchDrawerAction(onOpenUpdates) }
                    )

                    DrawerMenuRow(
                        title = "Permissions Setup",
                        icon = { GlyphNotification(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                        onClick = { dispatchDrawerAction(onOpenPermissions) }
                    )

                    DrawerMenuRow(
                        title = "About & Support",
                        icon = { GlyphInfo(color = m3OnSurface(), modifier = Modifier.size(21.dp)) },
                        onClick = { dispatchDrawerAction(onOpenAbout) }
                    )
                }
            }
    }
}

@Composable
private fun DrawerHeroHeader(
    currentTrack: TrackInfo?,
    backdropBitmap: ImageBitmap?,
    accent: Color
) {
    val sharpArt = remember(currentTrack?.file?.absolutePath, currentTrack?.coverArt) {
        val path = currentTrack?.file?.absolutePath
        if (path != null) {
            AlbumArtThumbnailCache.getHeroCoverImageBitmap(path) ?: currentTrack.coverArt?.asImageBitmap()
        } else {
            null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .background(m3SurfaceContainerHigh())
    ) {
        if (backdropBitmap != null) {
            Image(
                bitmap = backdropBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.30f),
                            0.55f to Color.Black.copy(alpha = 0.56f),
                            1f to Color.Black.copy(alpha = 0.84f)
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accent.copy(alpha = 0.24f),
                                m3SurfaceContainerLow()
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = if (currentTrack != null) Arrangement.SpaceBetween else Arrangement.Bottom
        ) {
            if (currentTrack != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlyphTsrossaLogoSilhouette(
                        color = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "tsrossa",
                        color = Color.White.copy(alpha = 0.92f),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = (-0.2).sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(m3SurfaceContainerHigh()),
                        contentAlignment = Alignment.Center
                    ) {
                        if (sharpArt != null) {
                            Image(
                                bitmap = sharpArt,
                                contentDescription = currentTrack.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            GlyphMusicNote(color = accent, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack.title,
                            color = Color.White,
                            fontFamily = OtoDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = currentTrack.artist,
                            color = Color.White.copy(alpha = 0.78f),
                            fontFamily = OtoBodyFont,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(m3SurfaceContainerHigh()),
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphTsrossaLogoSilhouette(modifier = Modifier.size(28.dp))
                    }
                    Column {
                        Text(
                            text = "tsrossa",
                            color = m3OnSurface(),
                            fontFamily = OtoDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Text(
                            text = "Bit-Perfect USB Audio",
                            color = m3OnSurfaceVariant(),
                            fontFamily = OtoBodyFont,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerMenuRow(
    title: String,
    trailingBadge: String? = null,
    highlighted: Boolean = false,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    TactileBox(
        onClick = onClick,
        onLongClick = onLongClick,
        pressedScale = 0.97f,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (highlighted) accent.copy(alpha = 0.10f) else Color.Transparent)
            .padding(horizontal = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = title,
                color = m3OnSurface(),
                fontFamily = OtoBodyFont,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!trailingBadge.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (highlighted) accent.copy(alpha = 0.18f) else m3SurfaceContainerHigh())
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = trailingBadge,
                        color = if (highlighted) accent else m3OnSurfaceVariant(),
                        fontFamily = OtoMonoFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
