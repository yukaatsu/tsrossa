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
import com.yuka.musicplayer.audio.PeqConfiguration
import com.yuka.musicplayer.audio.PeqPreferencesHelper
import com.yuka.musicplayer.audio.UserPeqPreset
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.CompressorPreferencesHelper
import com.yuka.musicplayer.audio.compressor.SavedCustomCompressorProfile
import com.yuka.musicplayer.ui.theme.NowPlayingStyle

@Stable
class AppSettingsStateHolder(
    private val sharedPref: SharedPreferences,
    initialFontScale: Float,
    initialHapticEnabled: Boolean,
    initialKeepAwake: Boolean,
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
    initialNowPlayingStyleStr: String,
    initialMiniPlayerSkipButtons: Boolean,
    initialLastDynamicAccentColor: Color?,
    initialLastBackdropTrackPath: String
) {
    var fontScale by mutableFloatStateOf(initialFontScale)
    var hapticEnabled by mutableStateOf(initialHapticEnabled)
    var keepAwake by mutableStateOf(initialKeepAwake)
    var defaultScreenStr by mutableStateOf(initialDefaultScreen)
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
    var nowPlayingStyleStr by mutableStateOf(initialNowPlayingStyleStr)
    var miniPlayerSkipButtons by mutableStateOf(initialMiniPlayerSkipButtons)
    var lastDynamicAccentColor by mutableStateOf(initialLastDynamicAccentColor)
    var lastBackdropTrackPath by mutableStateOf(initialLastBackdropTrackPath)

    val isDarkThemeActive: Boolean
        get() = themeMode != "LIGHT"

    fun updateBgMode(value: String) {
        bgMode = value
        sharedPref.edit().putString("bg_mode", value).apply()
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

    fun updateDefaultScreen(value: String) {
        defaultScreenStr = value
        sharedPref.edit().putString("default_screen", value).apply()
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

    fun updateNowPlayingStyle(styleKey: String) {
        nowPlayingStyleStr = styleKey
        sharedPref.edit().putString("now_playing_style", styleKey).apply()
    }

    fun updateMiniPlayerSkipButtons(enabled: Boolean) {
        miniPlayerSkipButtons = enabled
        sharedPref.edit().putBoolean("mini_player_skip_buttons", enabled).apply()
    }

    fun persistLastDynamicVisuals(trackPath: String?, accentArgb: Int) {
        val editor = sharedPref.edit()
        var dirty = false
        if (accentArgb != 0) {
            val nextColor = Color(accentArgb)
            if (lastDynamicAccentColor != nextColor) {
                lastDynamicAccentColor = nextColor
                editor.putInt("last_dynamic_accent_argb", accentArgb)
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

@Composable
fun rememberAppSettingsState(
    sharedPref: SharedPreferences,
    audioEngine: AudioEngine
): AppSettingsStateHolder {
    val state = remember(sharedPref) {
        val savedDefault = sharedPref.getString("default_screen", "LIBRARY") ?: "LIBRARY"
        val normalizedDefault = if (savedDefault == "TRACK") "LIBRARY" else savedDefault
        if (savedDefault == "TRACK") {
            sharedPref.edit().putString("default_screen", "LIBRARY").apply()
        }
        val savedBg = sharedPref.getString("bg_mode", "BLACK") ?: "BLACK"
        val savedAccentArgb = sharedPref.getInt("last_dynamic_accent_argb", 0)
        AppSettingsStateHolder(
            sharedPref = sharedPref,
            initialFontScale = sharedPref.getFloat("font_scale", 1.0f),
            initialHapticEnabled = sharedPref.getBoolean("haptic_enabled", true),
            initialKeepAwake = sharedPref.getBoolean("keep_awake", false),
            initialDefaultScreen = normalizedDefault,
            initialBgMode = if (savedBg == "BLUR") "ARTWORK" else savedBg,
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
            initialNowPlayingStyleStr = sharedPref.getString("now_playing_style", NowPlayingStyle.EDITORIAL_BLUR.key)
                ?: NowPlayingStyle.EDITORIAL_BLUR.key,
            initialMiniPlayerSkipButtons = sharedPref.getBoolean("mini_player_skip_buttons", true),
            initialLastDynamicAccentColor = if (savedAccentArgb != 0) Color(savedAccentArgb) else null,
            initialLastBackdropTrackPath = sharedPref.getString("last_backdrop_track_path", "") ?: ""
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
