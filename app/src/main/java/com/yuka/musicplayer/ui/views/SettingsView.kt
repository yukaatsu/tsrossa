package com.yuka.musicplayer.ui.views

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.app.AppSettingsStateHolder
import com.yuka.musicplayer.ui.components.glyphs.GlyphArrowBack
import com.yuka.musicplayer.ui.components.glyphs.TactileBox
import com.yuka.musicplayer.ui.components.nav.dismissFocusOnOutsideTap
import com.yuka.musicplayer.ui.components.nav.trackFocusBounds
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.views.settings.ApplicationUpdatesSection
import com.yuka.musicplayer.ui.views.settings.DeveloperInfoSection
import com.yuka.musicplayer.ui.views.settings.DonationSupportSection
import com.yuka.musicplayer.ui.views.settings.NavigationBarSettingsSection
import com.yuka.musicplayer.ui.views.settings.PermissionsSettingsSection
import com.yuka.musicplayer.ui.views.settings.PlaybackLaunchSection
import com.yuka.musicplayer.ui.views.settings.SettingsSubPage
import com.yuka.musicplayer.ui.views.settings.ThemeSettingsSection
import com.yuka.musicplayer.ui.views.settings.TypographyHapticsSection
import com.yuka.musicplayer.update.UpdateCheckState
import com.yuka.musicplayer.ui.views.settings.SettingsRootSection
import com.yuka.musicplayer.ui.views.settings.filterSettingsEntries

/**
 * Full-Screen M3E Settings Screen consuming [AppSettingsStateHolder].
 */
@Composable
fun SettingsView(
    settingsState: AppSettingsStateHolder,
    isNotificationGranted: Boolean = true,
    isStorageGranted: Boolean = true,
    isAllFilesAccessGranted: Boolean = true,
    isBatteryOptimizationIgnored: Boolean = true,
    onRequestNotification: () -> Unit = {},
    onRequestStorage: () -> Unit = {},
    onRequestAllFilesAccess: () -> Unit = {},
    onRequestBatteryOptimization: () -> Unit = {},
    onOpenPermissionDialog: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    updateCheckState: UpdateCheckState = UpdateCheckState.Idle,
    onOpenUpdateDialog: () -> Unit = {},
    onOpenLogs: () -> Unit = {},
    onOpenDonationModal: () -> Unit = {},
    onOpenPeq: () -> Unit = {},
    initialSubPage: SettingsSubPage = SettingsSubPage.ROOT,
    onBackFromRoot: () -> Unit = {},
    visible: Boolean = true,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val focusManager = LocalFocusManager.current
    var currentSubPage by remember(initialSubPage, visible) { mutableStateOf(initialSubPage) }
    var searchQuery by remember(visible) { mutableStateOf("") }
    var searchBarBounds by remember { mutableStateOf<Rect?>(null) }

    BackHandler(enabled = visible) {
        focusManager.clearFocus(force = true)
        when {
            currentSubPage != SettingsSubPage.ROOT -> currentSubPage = SettingsSubPage.ROOT
            searchQuery.isNotEmpty() -> searchQuery = ""
            else -> onBackFromRoot()
        }
    }

    val filteredSearchEntries = remember(searchQuery) {
        filterSettingsEntries(searchQuery)
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .background(m3SurfaceBase().copy(alpha = 1f)),
        color = m3SurfaceBase().copy(alpha = 1f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .dismissFocusOnOutsideTap(
                    focusManager = focusManager,
                    activeInputBoundsProvider = { searchBarBounds }
                )
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TactileBox(
                    onClick = {
                        focusManager.clearFocus(force = true)
                        if (currentSubPage != SettingsSubPage.ROOT) {
                            currentSubPage = SettingsSubPage.ROOT
                        } else {
                            onBackFromRoot()
                        }
                    },
                    pressedScale = 0.90f,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(m3SurfaceContainerLow())
                ) {
                    GlyphArrowBack(color = m3OnSurface(), modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(14.dp))
                AnimatedContent(
                    targetState = currentSubPage,
                    contentKey = { it },
                    transitionSpec = {
                        val forward = targetState != SettingsSubPage.ROOT
                        (fadeIn(tween(240, easing = OtoMotion.StandardEmphasized)) +
                            slideInHorizontally(tween(240, easing = OtoMotion.StandardEmphasized)) { w ->
                                if (forward) w / 5 else -w / 5
                            })
                            .togetherWith(
                                fadeOut(tween(180, easing = OtoMotion.EmphasizedAccelerate)) +
                                    slideOutHorizontally(tween(180, easing = OtoMotion.EmphasizedAccelerate)) { w ->
                                        if (forward) -w / 8 else w / 5
                                    }
                            )
                            .using(null)
                    },
                    label = "settingsTopBarTitle",
                    modifier = Modifier.weight(1f)
                ) { page ->
                    Text(
                        text = if (page == SettingsSubPage.ROOT) "Settings" else page.title,
                        color = m3OnSurface(),
                        fontSize = 22.sp,
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AnimatedContent(
                targetState = currentSubPage,
                contentKey = { it },
                transitionSpec = {
                    OtoMotion.drilldownTransition(forward = targetState != SettingsSubPage.ROOT)
                },
                label = "settingsSubPageTransition",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { subPage ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(m3SurfaceBase().copy(alpha = 1f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                    if (subPage == SettingsSubPage.ROOT) {
                        SettingsRootSection(
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            filteredSearchEntries = filteredSearchEntries,
                            accent = accent,
                            searchBarModifier = Modifier.trackFocusBounds { bounds -> searchBarBounds = bounds },
                            onSelectSubPage = { currentSubPage = it }
                        )
                    } else {
                        Spacer(modifier = Modifier.height(2.dp))
                        when (subPage) {
                            SettingsSubPage.APPEARANCE -> {
                                ThemeSettingsSection(
                                    bgMode = settingsState.bgMode,
                                    onBgModeChange = settingsState::updateBgMode,
                                    accentMode = settingsState.accentMode,
                                    onAccentModeChange = settingsState::updateAccentMode,
                                    accentFixedColorStr = settingsState.accentFixedColorStr,
                                    onAccentFixedColorChange = settingsState::updateAccentFixedColor,
                                    themeMode = settingsState.themeMode,
                                    onThemeModeChange = settingsState::updateThemeMode,
                                    modalBlurEnabled = settingsState.modalBlurEnabled,
                                    onModalBlurEnabledChange = settingsState::updateModalBlurEnabled
                                )
                                TypographyHapticsSection(
                                    fontScale = settingsState.fontScale,
                                    onFontScaleChange = settingsState::updateFontScale,
                                    hapticEnabled = settingsState.hapticEnabled,
                                    onHapticChange = settingsState::updateHapticEnabled
                                )
                            }
                            SettingsSubPage.NAVIGATION_BAR -> {
                                NavigationBarSettingsSection(
                                    navBarTabs = settingsState.navBarTabs,
                                    onNavBarTabsChange = settingsState::updateNavBarTabs
                                )
                            }
                            SettingsSubPage.PLAYBACK_AUDIO -> {
                                PlaybackLaunchSection(
                                    keepAwake = settingsState.keepAwake,
                                    onKeepAwakeChange = settingsState::updateKeepAwake,
                                    keepAwakeOnLyrics = settingsState.keepAwakeOnLyrics,
                                    onKeepAwakeOnLyricsChange = settingsState::updateKeepAwakeOnLyrics,
                                    defaultScreen = settingsState.defaultScreenStr,
                                    onDefaultScreenChange = settingsState::updateDefaultScreen,
                                    navBarTabs = settingsState.navBarTabs,
                                    usbBufferProfile = settingsState.usbBufferProfile,
                                    onUsbBufferProfileChange = settingsState::updateUsbBufferProfile,
                                    isPeqActive = settingsState.peqConfig.enabled,
                                    isCompressorActive = settingsState.compressorConfig.enabled,
                                    onOpenPeq = onOpenPeq
                                )
                            }
                            SettingsSubPage.SETUP -> {
                                PermissionsSettingsSection(
                                    isNotificationGranted = isNotificationGranted,
                                    isStorageGranted = isStorageGranted,
                                    isAllFilesAccessGranted = isAllFilesAccessGranted,
                                    isBatteryOptimizationIgnored = isBatteryOptimizationIgnored,
                                    onRequestNotification = onRequestNotification,
                                    onRequestStorage = onRequestStorage,
                                    onRequestAllFilesAccess = onRequestAllFilesAccess,
                                    onRequestBatteryOptimization = onRequestBatteryOptimization,
                                    onOpenPermissionDialog = onOpenPermissionDialog
                                )
                            }
                            SettingsSubPage.UPDATES -> {
                                ApplicationUpdatesSection(
                                    updateCheckState = updateCheckState,
                                    onOpenUpdateDialog = onOpenUpdateDialog
                                )
                            }
                            SettingsSubPage.ABOUT -> {
                                DeveloperInfoSection(
                                    onOpenLogs = onOpenLogs,
                                    onOpenHelp = onOpenHelp
                                )
                                DonationSupportSection(
                                    onOpenDonationModal = onOpenDonationModal
                                )
                            }
                            SettingsSubPage.ROOT -> Unit
                        }
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                    }
                }
            }
        }
    }
}
