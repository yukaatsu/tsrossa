package com.yuka.musicplayer.ui.app

import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.PeqPreferencesHelper
import com.yuka.musicplayer.audio.peq.UserPeqPreset
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.CompressorPreferencesHelper
import com.yuka.musicplayer.audio.compressor.SavedCustomCompressorProfile
import com.yuka.musicplayer.model.ViewState
import com.yuka.musicplayer.ui.navigation.DEFAULT_NAV_BAR_TABS
import com.yuka.musicplayer.ui.navigation.normalizeNavBarTabs
import com.yuka.musicplayer.ui.navigation.parseNavBarTabsCsv
import com.yuka.musicplayer.ui.navigation.serializeNavBarTabsCsv

@Stable
class AppSettingsStateHolder(
    private val sharedPref: SharedPreferences,
    initialFontScale: Float,
    initialHapticEnabled: Boolean,
    initialKeepAwake: Boolean,
    initialKeepAwakeOnLyrics: Boolean,
    initialDefaultScreen: String,
    initialBgMode: String,
    initialThemeMode: String,
    initialAccentMode: String,
    initialAccentFixedColorStr: String,
    initialUsbBufferProfile: Int,
    initialPeqConfig: PeqConfiguration,
    initialUserPeqPresets: List<UserPeqPreset>,
    initialCompressorConfig: CompressorConfig,
    initialSavedCustomCompressorProfile: SavedCustomCompressorProfile?,
    initialModalBlurEnabled: Boolean,
    initialLastDynamicAccentColor: Color?,
    initialLastDynamicSecondaryColor: Color? = initialLastDynamicAccentColor,
    initialLastDynamicTertiaryColor: Color? = initialLastDynamicSecondaryColor,
    initialLastDynamicColorCount: Int = 1,
    initialLastBackdropTrackPath: String,
    initialNavBarTabs: List<ViewState> = DEFAULT_NAV_BAR_TABS
) {
    var fontScale by mutableFloatStateOf(initialFontScale)
    var hapticEnabled by mutableStateOf(initialHapticEnabled)
    var keepAwake by mutableStateOf(initialKeepAwake)
    var keepAwakeOnLyrics by mutableStateOf(initialKeepAwakeOnLyrics)
    var defaultScreenStr by mutableStateOf(initialDefaultScreen)
    var navBarTabs by mutableStateOf(normalizeNavBarTabs(initialNavBarTabs))
    var bgMode by mutableStateOf(initialBgMode)
    var themeMode by mutableStateOf(initialThemeMode)
    var accentMode by mutableStateOf(initialAccentMode)
    var accentFixedColorStr by mutableStateOf(initialAccentFixedColorStr)
    var usbBufferProfile by mutableIntStateOf(initialUsbBufferProfile)
    var peqConfig by mutableStateOf(initialPeqConfig)
    var userPeqPresets by mutableStateOf(initialUserPeqPresets)
    var compressorConfig by mutableStateOf(initialCompressorConfig)
    var savedCustomCompressorProfile by mutableStateOf(initialSavedCustomCompressorProfile)
    var modalBlurEnabled by mutableStateOf(initialModalBlurEnabled)
    var lastDynamicAccentColor by mutableStateOf(initialLastDynamicAccentColor)
    var lastDynamicSecondaryColor by mutableStateOf(initialLastDynamicSecondaryColor)
    var lastDynamicTertiaryColor by mutableStateOf(initialLastDynamicTertiaryColor)
    var lastDynamicColorCount by mutableIntStateOf(initialLastDynamicColorCount)
    var lastBackdropTrackPath by mutableStateOf(initialLastBackdropTrackPath)

    val isDarkThemeActive: Boolean
        get() = themeMode != "LIGHT"

    fun updateBgMode(value: String) {
        val normalized = normalizeBgMode(value)
        bgMode = normalized
        sharedPref.edit().putString("bg_mode", normalized).apply()
    }

    fun updateFontScale(value: Float) {
        fontScale = value
        sharedPref.edit().putFloat("font_scale", value).apply()
    }

    fun updateHapticEnabled(value: Boolean) {
        hapticEnabled = value
        sharedPref.edit().putBoolean("haptic_enabled", value).apply()
    }

    fun updateKeepAwake(value: Boolean) {
        keepAwake = value
        sharedPref.edit().putBoolean("keep_awake", value).apply()
    }

    fun updateKeepAwakeOnLyrics(value: Boolean) {
        keepAwakeOnLyrics = value
        sharedPref.edit().putBoolean("keep_awake_on_lyrics", value).apply()
    }

    fun updateDefaultScreen(value: String) {
        val candidate = runCatching { ViewState.valueOf(value) }.getOrNull()
        val resolved = if (candidate != null && candidate in navBarTabs) candidate.name else ViewState.HOME.name
        defaultScreenStr = resolved
        sharedPref.edit().putString("default_screen", resolved).apply()
    }

    fun updateNavBarTabs(tabs: List<ViewState>) {
        val normalized = normalizeNavBarTabs(tabs)
        navBarTabs = normalized
        sharedPref.edit().putString("nav_bar_tabs", serializeNavBarTabsCsv(normalized)).apply()
        val currentDefault = runCatching { ViewState.valueOf(defaultScreenStr) }.getOrNull()
        if (currentDefault == null || currentDefault !in normalized) {
            updateDefaultScreen(ViewState.HOME.name)
        }
    }

    fun updateAccentMode(value: String) {
        accentMode = value
        sharedPref.edit().putString("accent_mode", value).apply()
    }

    fun updateAccentFixedColor(value: String) {
        accentFixedColorStr = value
        sharedPref.edit().putString("accent_fixed_color", value).apply()
    }

    fun updateThemeMode(value: String) {
        themeMode = value
        sharedPref.edit().putString("theme_mode", value).apply()
    }

    fun updateUsbBufferProfile(profile: Int) {
        usbBufferProfile = profile
        sharedPref.edit().putInt("usb_buffer_profile", profile).apply()
        AudioEngine.applyBufferProfile(profile)
    }

    fun updateModalBlurEnabled(enabled: Boolean) {
        modalBlurEnabled = enabled
        sharedPref.edit().putBoolean("modal_blur_enabled", enabled).apply()
    }

    fun persistLastDynamicVisuals(
        trackPath: String?,
        accentArgb: Int,
        secondaryArgb: Int = accentArgb,
        tertiaryArgb: Int = secondaryArgb,
        colorCount: Int = 1
    ) {
        val editor = sharedPref.edit()
        var dirty = false
        if (accentArgb != 0) {
            val nextColor = Color(accentArgb)
            val nextSecondary = Color(if (secondaryArgb != 0) secondaryArgb else accentArgb)
            val nextTertiary = Color(if (tertiaryArgb != 0) tertiaryArgb else secondaryArgb.takeIf { it != 0 } ?: accentArgb)
            val clampedCount = colorCount.coerceIn(1, 3)
            if (lastDynamicAccentColor != nextColor ||
                lastDynamicSecondaryColor != nextSecondary ||
                lastDynamicTertiaryColor != nextTertiary ||
                lastDynamicColorCount != clampedCount
            ) {
                lastDynamicAccentColor = nextColor
                lastDynamicSecondaryColor = nextSecondary
                lastDynamicTertiaryColor = nextTertiary
                lastDynamicColorCount = clampedCount
                editor.putInt("last_dynamic_accent_argb", accentArgb)
                editor.putInt("last_dynamic_secondary_argb", if (secondaryArgb != 0) secondaryArgb else accentArgb)
                editor.putInt("last_dynamic_tertiary_argb", if (tertiaryArgb != 0) tertiaryArgb else accentArgb)
                editor.putInt("last_dynamic_color_count", clampedCount)
                dirty = true
            }
        }
        if (!trackPath.isNullOrBlank() && lastBackdropTrackPath != trackPath) {
            lastBackdropTrackPath = trackPath
            editor.putString("last_backdrop_track_path", trackPath)
            dirty = true
        }
        if (dirty) editor.apply()
    }
}

internal fun normalizeBgMode(raw: String?): String = when (raw) {
    "ARTWORK", "BLUR" -> "ARTWORK"
    else -> "SIGNATURE"
}

@Composable
fun rememberAppSettingsState(
    sharedPref: SharedPreferences,
    audioEngine: AudioEngine
): AppSettingsStateHolder {
    val state = remember(sharedPref) {
        val savedNavBarCsv = sharedPref.getString("nav_bar_tabs", null)
        val normalizedNavBarTabs = parseNavBarTabsCsv(savedNavBarCsv)
        val savedDefault = sharedPref.getString("default_screen", "HOME") ?: "HOME"
        val parsedDefault = runCatching { ViewState.valueOf(savedDefault) }.getOrNull()
        val normalizedDefault = if (parsedDefault != null && parsedDefault in normalizedNavBarTabs) {
            parsedDefault.name
        } else {
            ViewState.HOME.name
        }
        if (savedDefault != normalizedDefault) {
            sharedPref.edit().putString("default_screen", normalizedDefault).apply()
        }
        val savedBg = sharedPref.getString("bg_mode", "SIGNATURE")
        val normalizedBg = normalizeBgMode(savedBg)
        if (savedBg != normalizedBg) {
            sharedPref.edit().putString("bg_mode", normalizedBg).apply()
        }
        val savedAccentArgb = sharedPref.getInt("last_dynamic_accent_argb", 0)
        val savedSecondaryArgb = sharedPref.getInt("last_dynamic_secondary_argb", 0)
        val savedTertiaryArgb = sharedPref.getInt("last_dynamic_tertiary_argb", 0)
        val savedColorCount = sharedPref.getInt("last_dynamic_color_count", 1).coerceIn(1, 3)
        AppSettingsStateHolder(
            sharedPref = sharedPref,
            initialFontScale = sharedPref.getFloat("font_scale", 1.0f),
            initialHapticEnabled = sharedPref.getBoolean("haptic_enabled", true),
            initialKeepAwake = sharedPref.getBoolean("keep_awake", false),
            initialKeepAwakeOnLyrics = sharedPref.getBoolean("keep_awake_on_lyrics", true),
            initialDefaultScreen = normalizedDefault,
            initialBgMode = normalizedBg,
            initialThemeMode = sharedPref.getString("theme_mode", "DARK") ?: "DARK",
            initialAccentMode = sharedPref.getString("accent_mode", "DYNAMIC") ?: "DYNAMIC",
            initialAccentFixedColorStr = sharedPref.getString("accent_fixed_color", "#00FF00") ?: "#00FF00",
            initialUsbBufferProfile = sharedPref.getInt("usb_buffer_profile", 1),
            initialPeqConfig = AudioPlayerManager.cachedPeqConfig ?: PeqPreferencesHelper.load(sharedPref),
            initialUserPeqPresets = AudioPlayerManager.cachedUserPeqPresets ?: PeqPreferencesHelper.loadUserPresets(sharedPref),
            initialCompressorConfig = AudioPlayerManager.cachedCompressorConfig ?: CompressorPreferencesHelper.load(sharedPref),
            initialSavedCustomCompressorProfile = AudioPlayerManager.cachedCustomCompressorProfile
                ?: CompressorPreferencesHelper.loadSavedCustomProfile(sharedPref),
            initialModalBlurEnabled = sharedPref.getBoolean("modal_blur_enabled", false),
            initialLastDynamicAccentColor = if (savedAccentArgb != 0) Color(savedAccentArgb) else null,
            initialLastDynamicSecondaryColor = if (savedSecondaryArgb != 0) Color(savedSecondaryArgb) else null,
            initialLastDynamicTertiaryColor = if (savedTertiaryArgb != 0) Color(savedTertiaryArgb) else null,
            initialLastDynamicColorCount = savedColorCount,
            initialLastBackdropTrackPath = sharedPref.getString("last_backdrop_track_path", "") ?: "",
            initialNavBarTabs = normalizedNavBarTabs
        )
    }

    LaunchedEffect(Unit) {
        if (!AudioPlayerManager.hasAppliedInitialAudioPrefs) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                AudioPlayerManager.ensureInitialized()
                if (!AudioPlayerManager.hasAppliedInitialAudioPrefs) {
                    AudioEngine.applyBufferProfile(state.usbBufferProfile)
                    PeqPreferencesHelper.applyToEngine(audioEngine, state.peqConfig)
                    CompressorPreferencesHelper.applyToEngine(audioEngine, state.compressorConfig)
                }
            }
        }
    }

    return state
}
