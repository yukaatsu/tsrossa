package com.yuka.musicplayer.ui.app

import android.app.Activity
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.components.nav.ClearFocusWhenImeClosesEffect
import com.yuka.musicplayer.ui.components.LocalModalOverlayHost
import com.yuka.musicplayer.ui.components.ModalOverlayHostContainer
import com.yuka.musicplayer.ui.components.ModalOverlayHostState
import com.yuka.musicplayer.ui.theme.AccentPalette
import com.yuka.musicplayer.ui.theme.AccentThemeResolver
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.LocalAccentPalette
import com.yuka.musicplayer.ui.theme.LocalBgMode
import com.yuka.musicplayer.ui.theme.LocalIsDarkTheme
import com.yuka.musicplayer.ui.theme.LocalModalBlurCount
import com.yuka.musicplayer.ui.theme.LocalModalBlurEnabled
import com.yuka.musicplayer.ui.theme.ModalBlurContainer
import com.yuka.musicplayer.ui.theme.TsrossaTheme
import com.yuka.musicplayer.ui.views.AppBackgroundContainer

/**
 * Provides theme composition locals, dynamic accent resolution, FLAG_KEEP_SCREEN_ON management,
 * root background rendering, modal blur container, and overlay host.
 */
@Composable
internal fun AppThemeHost(
    context: Context,
    activity: Activity?,
    settingsState: AppSettingsStateHolder,
    backdropState: AppBackdropState,
    effectiveMainCoverBitmap: ImageBitmap?,
    currentTrack: TrackInfo?,
    isPlaying: Boolean,
    isNowPlayingExpanded: Boolean,
    isNowPlayingVisible: Boolean,
    isLyricsVisible: Boolean = false,
    viewState: ViewState,
    focusManager: FocusManager,
    backgroundLayerContent: @Composable BoxScope.() -> Unit,
    overlayLayerContent: @Composable BoxScope.() -> Unit
) {
    val accentFixedColor = remember(settingsState.accentFixedColorStr) {
        try { Color(AndroidColor.parseColor(settingsState.accentFixedColorStr)) } catch (_: Exception) { Color(0xFF00FF00) }
    }
    val isDarkThemeActive = settingsState.isDarkThemeActive
    val wallpaperScheme = remember(context, isDarkThemeActive) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (isDarkThemeActive) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } catch (_: Exception) {
                null
            }
        } else null
    }
    val sentinel = Color(0xFF00FF00)
    val effectiveTrackDominantColor = resolveColdStartDominantColor(
        trackDominantColor = currentTrack?.dominantColor,
        previewDominantColor = backdropState.previewBackdrop?.dominantColor,
        persistedDynamicAccent = settingsState.lastDynamicAccentColor
    )
    val effectiveTrackSecondaryColor = when {
        currentTrack?.dominantColor != null && currentTrack.dominantColor != sentinel ->
            currentTrack.secondaryColor.takeUnless { it == sentinel }
        backdropState.previewBackdrop?.dominantColor != null && backdropState.previewBackdrop?.dominantColor != sentinel ->
            backdropState.previewBackdrop?.secondaryColor?.takeUnless { it == sentinel }
        else -> settingsState.lastDynamicSecondaryColor?.takeUnless { it == sentinel }
    }
    val effectiveTrackTertiaryColor = when {
        currentTrack?.dominantColor != null && currentTrack.dominantColor != sentinel ->
            currentTrack.tertiaryColor.takeUnless { it == sentinel }
        backdropState.previewBackdrop?.dominantColor != null && backdropState.previewBackdrop?.dominantColor != sentinel ->
            backdropState.previewBackdrop?.tertiaryColor?.takeUnless { it == sentinel }
        else -> settingsState.lastDynamicTertiaryColor?.takeUnless { it == sentinel }
    }
    val effectiveTrackDistinctCount = when {
        currentTrack?.dominantColor != null && currentTrack.dominantColor != sentinel -> currentTrack.accentColorCount
        backdropState.previewBackdrop?.dominantColor != null && backdropState.previewBackdrop?.dominantColor != sentinel ->
            backdropState.previewBackdrop?.accentColorCount ?: 1
        else -> settingsState.lastDynamicColorCount
    }

    val targetTriad = remember(
        settingsState.accentMode,
        accentFixedColor,
        effectiveTrackDominantColor,
        effectiveTrackSecondaryColor,
        effectiveTrackTertiaryColor,
        effectiveTrackDistinctCount,
        wallpaperScheme,
        isDarkThemeActive
    ) {
        AccentThemeResolver.resolveAccentTriad(
            accentMode = settingsState.accentMode,
            trackPrimary = effectiveTrackDominantColor,
            trackSecondary = effectiveTrackSecondaryColor,
            trackTertiary = effectiveTrackTertiaryColor,
            trackDistinctCount = effectiveTrackDistinctCount,
            userFixedColor = accentFixedColor,
            wallpaperPrimary = wallpaperScheme?.primary,
            wallpaperSecondary = wallpaperScheme?.secondary,
            wallpaperTertiary = wallpaperScheme?.tertiary,
            isDarkTheme = isDarkThemeActive
        )
    }
    val targetAccentPalette = remember(targetTriad) {
        AccentPalette(
            primary = targetTriad.primary,
            secondary = targetTriad.secondary,
            tertiary = targetTriad.tertiary,
            distinctCount = targetTriad.distinctCount
        )
    }

    val keepAwakeForPlayback = settingsState.keepAwake && (isNowPlayingExpanded || viewState == ViewState.TRACK) && isPlaying
    val keepAwakeForLyrics = settingsState.keepAwakeOnLyrics && isNowPlayingVisible && isLyricsVisible
    LaunchedEffect(keepAwakeForPlayback, keepAwakeForLyrics, activity) {
        if (keepAwakeForPlayback || keepAwakeForLyrics) {
            activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val currentDensity = LocalDensity.current
    val modalBlurCount = remember { mutableIntStateOf(0) }
    val modalOverlayHostState = remember { ModalOverlayHostState() }

    CompositionLocalProvider(
        LocalDensity provides Density(
            density = currentDensity.density,
            fontScale = currentDensity.fontScale * settingsState.fontScale
        ),
        LocalAccentColor provides targetAccentPalette.primary,
        LocalAccentPalette provides targetAccentPalette,
        LocalBgMode provides settingsState.bgMode,
        LocalIsDarkTheme provides isDarkThemeActive,
        LocalModalBlurEnabled provides settingsState.modalBlurEnabled,
        LocalModalBlurCount provides modalBlurCount,
        LocalModalOverlayHost provides modalOverlayHostState
    ) {
        TsrossaTheme(isDarkTheme = isDarkThemeActive) {
            Box(modifier = Modifier.fillMaxSize()) {
                AppBackgroundContainer(
                    bgMode = settingsState.bgMode,
                    coverArtBitmap = effectiveMainCoverBitmap
                ) {
                    ModalBlurContainer(
                        modifier = Modifier.fillMaxSize(),
                        suppressBlur = false,
                        maxBlurRadius = 3.dp
                    ) {
                        val isImeVisible = rememberIsKeyboardOpen()
                        ClearFocusWhenImeClosesEffect(
                            isImeVisible = isImeVisible,
                            focusManager = focusManager
                        )
                        Box(modifier = Modifier.fillMaxSize()) {
                            backgroundLayerContent()
                        }
                    }

                    overlayLayerContent()
                }
                ModalOverlayHostContainer(
                    state = modalOverlayHostState,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
