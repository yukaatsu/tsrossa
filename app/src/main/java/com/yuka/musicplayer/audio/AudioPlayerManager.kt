package com.yuka.musicplayer.audio

import android.content.Context
import android.util.Log
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.CompressorPreferencesHelper
import com.yuka.musicplayer.audio.compressor.SavedCustomCompressorProfile
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.TrackInfo
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

object AudioPlayerManager {
    lateinit var audioEngine: AudioEngine
    lateinit var usbAudioController: UsbAudioController
    private var appContext: Context? = null

    private val bootExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tsrossa-audio-boot").apply {
            priority = Thread.MAX_PRIORITY - 1
        }
    }
    private val initStarted = AtomicBoolean(false)
    private val initLatch = CountDownLatch(1)
    private val lastAsyncUsbScanMs = AtomicLong(0L)

    @Volatile
    var isInitialized = false
        private set

    @Volatile
    var hasAppliedInitialAudioPrefs = false
        private set

    @Volatile
    var cachedPeqConfig: PeqConfiguration? = null
        private set

    @Volatile
    var cachedUserPeqPresets: List<UserPeqPreset>? = null
        private set

    @Volatile
    var cachedCompressorConfig: CompressorConfig? = null
        private set

    @Volatile
    var cachedCustomCompressorProfile: SavedCustomCompressorProfile? = null
        private set

    var currentTrack: TrackInfo? = null
    var isPlaying: Boolean = false
    var isDacConnected: Boolean = false
    var currentPlaybackSource: PlaybackSource = PlaybackSource.LIBRARY
    var activePlayingPlaylistId: String? = null
    var playlistPaths: List<String> = emptyList()
    var priorityQueue: List<File> = emptyList()
    var hasEvaluatedStartupModalSession: Boolean = false

    // Callbacks registered by UI / Playback coordinator (MainActivity)
    var onPlayNext: (() -> Unit)? = null
    var onPlayPrev: (() -> Unit)? = null
    var onTogglePlay: (() -> Unit)? = null
    var onSeekTo: ((Double) -> Unit)? = null
    var onDacDetached: (() -> Unit)? = null
    var onDacAttached: (() -> Unit)? = null
    var onDacReady: ((String) -> Unit)? = null
    var onNotificationUpdateRequired: (() -> Unit)? = null

    /**
     * Non-blocking startup entry point: prepares lightweight engine/controller references so UI can
     * compose Frame 1 immediately, then dispatches native + JSON + JNI DSP restoration onto [bootExecutor].
     */
    fun initializeAsync(context: Context) {
        val ctx = context.applicationContext
        if (!initStarted.compareAndSet(false, true)) return

        appContext = ctx
        if (!::audioEngine.isInitialized) {
            audioEngine = AudioEngine()
        }
        if (!::usbAudioController.isInitialized) {
            usbAudioController = UsbAudioController(ctx)
        }
        wireUsbCallbacks(ctx)

        bootExecutor.execute {
            try {
                restoreAndApplyAudioSettings(ctx)
                isInitialized = true
                requestUsbScanInternal(force = true)
            } catch (t: Throwable) {
                Log.e("AudioPlayerManager", "Async audio boot error", t)
            } finally {
                initLatch.countDown()
            }
        }
    }

    /**
     * Legacy synchronous entry point (kept for background Service / test callers).
     */
    fun initialize(context: Context) {
        if (isInitialized) return
        initializeAsync(context)
        ensureInitialized()
    }

    fun ensureInitialized(timeoutMs: Long = 2500L) {
        if (isInitialized) return
        runCatching { initLatch.await(timeoutMs, TimeUnit.MILLISECONDS) }
    }

    fun requestUsbScanAsync(force: Boolean = false) {
        if (!::usbAudioController.isInitialized) return
        val now = android.os.SystemClock.uptimeMillis()
        val prev = lastAsyncUsbScanMs.get()
        if (!force && (now - prev) in 0L until 500L) return
        lastAsyncUsbScanMs.set(now)
        bootExecutor.execute {
            ensureInitialized(1500L)
            requestUsbScanInternal(force = force)
        }
    }

    private fun requestUsbScanInternal(force: Boolean) {
        if (!::usbAudioController.isInitialized) return
        if (!force && isDacConnected) return
        usbAudioController.scanAndRequestPermission()
    }

    private fun restoreAndApplyAudioSettings(context: Context) {
        val prefs = com.yuka.musicplayer.core.prefs.AppPreferences.get(context)
        val usbProfile = prefs.getInt("usb_buffer_profile", 1)
        AudioEngine.applyBufferProfile(usbProfile)

        val peqConfig = PeqPreferencesHelper.load(prefs)
        val userPresets = PeqPreferencesHelper.loadUserPresets(prefs)
        val compConfig = CompressorPreferencesHelper.load(prefs)
        val savedCustomComp = CompressorPreferencesHelper.loadSavedCustomProfile(prefs)

        cachedPeqConfig = peqConfig
        cachedUserPeqPresets = userPresets
        cachedCompressorConfig = compConfig
        cachedCustomCompressorProfile = savedCustomComp

        PeqPreferencesHelper.applyToEngine(audioEngine, peqConfig)
        CompressorPreferencesHelper.applyToEngine(audioEngine, compConfig)
        val initialHwVol = prefs.getBoolean("dac_hw_volume_enabled", false) &&
            !peqConfig.enabled && !compConfig.enabled
        audioEngine.setHardwareVolumeEnabled(initialHwVol)
        hasAppliedInitialAudioPrefs = true
    }

    private fun wireUsbCallbacks(context: Context) {
        usbAudioController.onDeviceReady = { fd ->
            UsbAudioController.log("AudioPlayerManager onDeviceReady: calling audioEngine.initUsbDac(FD=$fd)")
            isDacConnected = audioEngine.initUsbDac(fd)
            UsbAudioController.log("AudioPlayerManager onDeviceReady: initUsbDac returned $isDacConnected")
            if (!isDacConnected) {
                Log.e("AudioPlayerManager", "initUsbDac failed for FD $fd! Closing USB connection to avoid wedged state.")
                usbAudioController.closeDevice()
            } else {
                val currentPrefs = com.yuka.musicplayer.core.prefs.AppPreferences.get(context)
                val currentPeq = PeqPreferencesHelper.load(currentPrefs)
                val currentComp = CompressorPreferencesHelper.load(currentPrefs)
                AudioEngine.applyBufferProfile(currentPrefs.getInt("usb_buffer_profile", 1))
                PeqPreferencesHelper.applyToEngine(audioEngine, currentPeq)
                CompressorPreferencesHelper.applyToEngine(audioEngine, currentComp)
                val dacName = try {
                    val infoJson = org.json.JSONObject(audioEngine.getDacInfo())
                    infoJson.optString("productName", "USB DAC")
                } catch (e: Exception) {
                    "USB DAC"
                }
                val savedVol = loadSavedVolumeForDac(currentPrefs, dacName, true)
                val hwVolEnabled = currentPrefs.getBoolean("dac_hw_volume_enabled", false) &&
                    !currentPeq.enabled && !currentComp.enabled
                audioEngine.setSoftwareVolume(savedVol)
                audioEngine.setHardwareVolumeEnabled(hwVolEnabled)
                // Activate phone speaker redirection immediately for both Standby/PAUSE and PLAY (#NOTE 1)
                PhoneSpeakerRoutingCoordinator.onDacConnected(context.applicationContext)
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    onDacReady?.invoke(dacName)
                }
            }
            Log.i("AudioPlayerManager", "USB DAC initialized. Connected: $isDacConnected")
            notifyStateChanged()
        }

        usbAudioController.onDeviceDetached = {
            Log.w("AudioPlayerManager", "USB DAC physically detached. Handling safe teardown.")
            handleDacDetached()
        }
    }

    fun requestPlayNext() {
        onPlayNext?.invoke()
    }

    fun requestPlayPrev() {
        onPlayPrev?.invoke()
    }

    fun requestTogglePlay() {
        if (onTogglePlay != null) {
            onTogglePlay?.invoke()
        } else if (isInitialized) {
            if (isPlaying) {
                audioEngine.pauseAudio()
                isPlaying = false
            } else if (isDacConnected) {
                val resumed = audioEngine.resumeAudio()
                isPlaying = resumed
            } else {
                isPlaying = false
            }
            notifyStateChanged()
        }
    }

    fun requestSeekTo(seconds: Double) {
        if (isInitialized) {
            audioEngine.seekTo(seconds)
        }
        onSeekTo?.invoke(seconds)
    }

    fun handleDacDetached() {
        PhoneSpeakerRoutingCoordinator.onDacDisconnected(appContext)
        audioEngine.closeUsbDac()
        audioEngine.pauseAudio()
        isPlaying = false
        isDacConnected = false
        notifyStateChanged()
        onDacDetached?.invoke()
    }

    fun handleDacAttached() {
        onDacAttached?.invoke()
    }

    fun notifyStateChanged() {
        onNotificationUpdateRequired?.invoke()
    }

    fun release() {
        if (!isInitialized) return
        PhoneSpeakerRoutingCoordinator.onDacDisconnected(appContext)
        try {
            audioEngine.pauseAudio()
            audioEngine.closeUsbDac()
        } catch (e: Exception) {
            Log.w("AudioPlayerManager", "Error closing audio engine during release: ${e.message}")
        }
        usbAudioController.release()
        currentTrack = null
        isPlaying = false
        isDacConnected = false
        priorityQueue = emptyList()
        isInitialized = false
        hasAppliedInitialAudioPrefs = false
        initStarted.set(false)
    }
}
