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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.app.AppSettingsStateHolder
import com.yuka.musicplayer.ui.components.*
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.ModernSansFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.OtoMotion
import com.yuka.musicplayer.ui.theme.OtoRadii
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant
import com.yuka.musicplayer.ui.theme.m3SubtleFill
import com.yuka.musicplayer.ui.theme.m3SurfaceBase
import com.yuka.musicplayer.ui.theme.m3SurfaceContainerLow
import com.yuka.musicplayer.ui.theme.resolveGroupedPosition
import com.yuka.musicplayer.ui.views.settings.*
import com.yuka.musicplayer.update.UpdateCheckState

private data class SettingsCategorySpec(
    val subPage: SettingsSubPage,
    val title: String,
    val subtitle: String,
    val icon: @Composable () -> Unit
)

/**
 * Full-Screen M3E Settings Screen:
 * Consumes [AppSettingsStateHolder] cleanly without 48 raw preference callbacks.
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
                    transitionSpec = {
                        val forward = targetState != SettingsSubPage.ROOT
                        (fadeIn(tween(190, easing = OtoMotion.EmphasizedDecelerate)) +
                            slideInHorizontally(tween(190, easing = OtoMotion.EmphasizedDecelerate)) { w ->
                                if (forward) w / 6 else -w / 6
                            })
                            .togetherWith(fadeOut(tween(130, easing = OtoMotion.EmphasizedAccelerate)))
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
                transitionSpec = {
                    OtoMotion.drilldownTransition(forward = targetState != SettingsSubPage.ROOT)
                },
                label = "settingsSubPageTransition",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { subPage ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (subPage == SettingsSubPage.ROOT) {
                        SettingsSearchInputBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            accent = accent,
                            modifier = Modifier.trackFocusBounds { bounds -> searchBarBounds = bounds }
                        )

                        AnimatedContent(
                            targetState = searchQuery.isNotBlank(),
                            transitionSpec = {
                                OtoMotion.microFadeScaleTransition(0.98f)
                            },
                            label = "settingsSearchTransition"
                        ) { isSearching ->
                            if (isSearching) {
                                SettingsSearchResultsBlock(
                                    entries = filteredSearchEntries,
                                    onNavigate = { currentSubPage = it }
                                )
                            } else {
                                SettingsCategoriesBlock(
                                    accent = accent,
                                    onSelectCategory = { currentSubPage = it }
                                )
                            }
                        }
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
                                    onModalBlurEnabledChange = settingsState::updateModalBlurEnabled,
                                    nowPlayingStyle = settingsState.nowPlayingStyleStr,
                                    onNowPlayingStyleChange = settingsState::updateNowPlayingStyle,
                                    miniPlayerSkipButtons = settingsState.miniPlayerSkipButtons,
                                    onMiniPlayerSkipButtonsChange = settingsState::updateMiniPlayerSkipButtons
                                )

                                TypographyHapticsSection(
                                    fontScale = settingsState.fontScale,
                                    onFontScaleChange = settingsState::updateFontScale,
                                    hapticEnabled = settingsState.hapticEnabled,
                                    onHapticChange = settingsState::updateHapticEnabled
                                )
                            }

                            SettingsSubPage.PLAYBACK_AUDIO -> {
                                PlaybackLaunchSection(
                                    keepAwake = settingsState.keepAwake,
                                    onKeepAwakeChange = settingsState::updateKeepAwake,
                                    defaultScreen = settingsState.defaultScreenStr,
                                    onDefaultScreenChange = settingsState::updateDefaultScreen,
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

@Composable
private fun SettingsSearchInputBar(
    query: String,
    onQueryChange: (String) -> Unit,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(m3SurfaceContainerLow())
            .border(1.dp, m3SubtleFill(alpha = 0.14f), RoundedCornerShape(26.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlyphSearch(color = accent, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search settings...",
                    color = m3OnSurfaceVariant().copy(alpha = 0.65f),
                    fontSize = 14.5.sp,
                    fontFamily = ModernSansFont
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = com.yuka.musicplayer.ui.theme.otoInputTextStyle(
                    color = m3OnSurface(),
                    fontSize = 14.5.sp,
                    fontFamily = ModernSansFont
                ),
                singleLine = true,
                cursorBrush = SolidColor(accent)
            )
        }
        if (query.isNotEmpty()) {
            TactileBox(
                onClick = { onQueryChange("") },
                pressedScale = 0.85f,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
            ) {
                GlyphClose(color = m3OnSurfaceVariant(), modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun SettingsSearchResultsBlock(
    entries: List<SettingsSearchEntry>,
    onNavigate: (SettingsSubPage) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OtoSectionEyebrow(text = "SEARCH RESULTS (${entries.size})")
        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 36.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching settings found",
                    color = m3OnSurfaceVariant(),
                    fontSize = 14.sp,
                    fontFamily = ModernSansFont
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)) {
                entries.forEachIndexed { index, entry ->
                    OtoGroupedCard(
                        position = resolveGroupedPosition(index, entries.size),
                        containerColor = m3SurfaceContainerLow(),
                        onClick = { onNavigate(entry.targetPage) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    color = m3OnSurface(),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = ModernSansFont
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${entry.targetPage.title} • ${entry.subtitle}",
                                    color = m3OnSurfaceVariant(),
                                    fontSize = 12.sp,
                                    fontFamily = ModernSansFont
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            GlyphChevronRight(
                                color = m3OnSurfaceVariant(),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoriesBlock(
    accent: androidx.compose.ui.graphics.Color,
    onSelectCategory: (SettingsSubPage) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val categories = listOf(
            SettingsCategorySpec(
                subPage = SettingsSubPage.APPEARANCE,
                title = "Appearance",
                subtitle = "Now Playing style, Dark/Light mode, Accent palette",
                icon = { GlyphAlbum(color = accent, modifier = Modifier.size(20.dp)) }
            ),
            SettingsCategorySpec(
                subPage = SettingsSubPage.PLAYBACK_AUDIO,
                title = "Playback & Audio",
                subtitle = "Screen timeout, Default launch tab, USB buffer, PEQ",
                icon = { GlyphPlay(color = accent, modifier = Modifier.size(20.dp), filled = true) }
            ),
            SettingsCategorySpec(
                subPage = SettingsSubPage.SETUP,
                title = "Setup & Permissions",
                subtitle = "Notifications, Storage access, Battery optimization",
                icon = { GlyphLock(color = accent, modifier = Modifier.size(20.dp)) }
            ),
            SettingsCategorySpec(
                subPage = SettingsSubPage.UPDATES,
                title = "Updates",
                subtitle = "Application updates and changelog timeline",
                icon = { GlyphRefresh(color = accent, modifier = Modifier.size(20.dp)) }
            ),
            SettingsCategorySpec(
                subPage = SettingsSubPage.ABOUT,
                title = "About",
                subtitle = "Developer profile, System logs, Discord & donation",
                icon = { GlyphInfo(color = accent, modifier = Modifier.size(20.dp)) }
            )
        )

        OtoSectionEyebrow(text = "PREFERENCES")

        Column(verticalArrangement = Arrangement.spacedBy(OtoRadii.GroupedGap)) {
            categories.forEachIndexed { index, spec ->
                OtoGroupedCard(
                    position = resolveGroupedPosition(index, categories.size),
                    containerColor = m3SurfaceContainerLow(),
                    onClick = { onSelectCategory(spec.subPage) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            spec.icon()
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = spec.title,
                                color = m3OnSurface(),
                                fontSize = 15.5.sp,
                                fontFamily = ModernSansFont,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = spec.subtitle,
                                color = m3OnSurfaceVariant(),
                                fontSize = 12.sp,
                                fontFamily = ModernSansFont,
                                lineHeight = 16.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        GlyphChevronRight(
                            color = m3OnSurfaceVariant(),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
