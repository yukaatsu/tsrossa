package com.yuka.musicplayer

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.audio.PhoneSpeakerRoutingCoordinator
import com.yuka.musicplayer.ui.app.TsrossaApp
import com.yuka.musicplayer.util.AlbumArtThumbnailCache

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        // Prevent launcher bug where opening app creates a duplicate MainActivity instance
        if (!isTaskRoot && intent.hasCategory(Intent.CATEGORY_LAUNCHER) && intent.action != null && intent.action == Intent.ACTION_MAIN) {
            finish()
            return
        }

        AudioPlayerManager.initializeAsync(applicationContext)
        AlbumArtThumbnailCache.init(applicationContext)

        setContent {
            TsrossaApp(AudioPlayerManager.audioEngine)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            android.util.Log.i("MainActivity", "onNewIntent: USB device attached event. Scanning DAC...")
            AudioPlayerManager.requestUsbScanAsync(force = true)
        }
    }

    override fun onResume() {
        super.onResume()
        if (AudioPlayerManager.isDacConnected) {
            PhoneSpeakerRoutingCoordinator.refreshOsRoutingState(applicationContext)
        } else {
            AudioPlayerManager.requestUsbScanAsync()
        }
    }

    override fun onTrimMemory(level: Int) {
        // Prevent aggressive UI cache eviction / GC pause from starving native USB audio thread
        if (level == android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            val isAudioActive = AudioPlayerManager.isPlaying ||
                (AudioPlayerManager.isInitialized && AudioPlayerManager.audioEngine.isPlaying())
            if (isAudioActive) {
                return
            }
        }
        super.onTrimMemory(level)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            val hasActiveTrack = AudioPlayerManager.currentTrack != null
            val isStillPlaying = AudioPlayerManager.isPlaying ||
                (AudioPlayerManager.isInitialized && AudioPlayerManager.audioEngine.isPlaying())
            if (!isStillPlaying && !hasActiveTrack) {
                android.util.Log.i("MainActivity", "onDestroy: Activity is finishing and no track active. Stopping AudioForegroundService.")
                stopService(Intent(this, com.yuka.musicplayer.audio.AudioForegroundService::class.java))
            }
        }
    }
}
