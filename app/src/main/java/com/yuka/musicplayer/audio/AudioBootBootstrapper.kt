package com.yuka.musicplayer.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.CompressorPreferencesHelper
import com.yuka.musicplayer.audio.compressor.SavedCustomCompressorProfile
import com.yuka.musicplayer.core.prefs.AppPreferences
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.PeqPreferencesHelper
import com.yuka.musicplayer.audio.peq.UserPeqPreset

internal data class InitialDspPrefsSnapshot(
    val peqConfig: PeqConfiguration,
    val userPeqPresets: List<UserPeqPreset>,
    val compressorConfig: CompressorConfig,
    val customCompressorProfile: SavedCustomCompressorProfile?
)

/**
 * Owns single-threaded async engine boot, initial DSP restoration, USB callback wiring,
 * and debounced USB DAC enumeration without blocking the Compose main thread.
 */
internal object AudioBootBootstrapper {

    private val bootExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tsrossa-audio-boot").apply {
            priority = Thread.MAX_PRIORITY - 1
        }
    }
    private val initStarted = AtomicBoolean(false)
    private var initLatch = CountDownLatch(1)
    private val lastAsyncUsbScanMs = AtomicLong(0L)

    fun startAsyncBoot(
        context: Context,
        audioEngine: AudioEngine,
        usbAudioController: UsbAudioController,
        sessionStore: PlaybackSessionStore,
        onPrefsLoaded: (InitialDspPrefsSnapshot) -> Unit,
        onBootReady: () -> Unit,
        onDacReady: (String) -> Unit,
        onDacDetached: (deviceName: String?, fd: Int?) -> Unit,
        onStateChanged: () -> Unit
    ) {
        if (!initStarted.compareAndSet(false, true)) return
        initLatch = CountDownLatch(1)
        wireUsbCallbacks(
            context = context,
            audioEngine = audioEngine,
            usbAudioController = usbAudioController,
            sessionStore = sessionStore,
            onDacReady = onDacReady,
            onDacDetached = onDacDetached,
            onStateChanged = onStateChanged
        )
        bootExecutor.execute {
            try {
                val snapshot = restoreAndApplyAudioSettings(context, audioEngine)
                onPrefsLoaded(snapshot)
                onBootReady()
                requestUsbScanInternal(
                    usbAudioController = usbAudioController,
                    isDacConnected = sessionStore.current.isDacConnected,
                    force = true
                )
            } catch (t: Throwable) {
                Log.e("AudioPlayerManager", "Async audio boot error", t)
            } finally {
                initLatch.countDown()
            }
        }
    }

    fun awaitBoot(timeoutMs: Long) {
        runCatching { initLatch.await(timeoutMs, TimeUnit.MILLISECONDS) }
    }

    fun resetBootGate() {
        initStarted.set(false)
    }

    fun requestUsbScanAsync(
        usbAudioController: UsbAudioController,
        isInitializedProvider: () -> Boolean,
        isDacConnectedProvider: () -> Boolean,
        force: Boolean
    ) {
        val now = SystemClock.uptimeMillis()
        val prev = lastAsyncUsbScanMs.get()
        if (!force && (now - prev) in 0L until 500L) return
        lastAsyncUsbScanMs.set(now)
        bootExecutor.execute {
            if (!isInitializedProvider()) awaitBoot(1500L)
            requestUsbScanInternal(
                usbAudioController = usbAudioController,
                isDacConnected = isDacConnectedProvider(),
                force = force
            )
        }
    }

    private fun requestUsbScanInternal(
        usbAudioController: UsbAudioController,
        isDacConnected: Boolean,
        force: Boolean
    ) {
        if (!force && isDacConnected) return
        usbAudioController.scanAndRequestPermission()
    }

    private fun restoreAndApplyAudioSettings(
        context: Context,
        audioEngine: AudioEngine
    ): InitialDspPrefsSnapshot {
        val prefs = AppPreferences.get(context)
        AudioEngine.applyBufferProfile(prefs.getInt("usb_buffer_profile", 1))

        val peqConfig = PeqPreferencesHelper.load(prefs)
        val userPresets = PeqPreferencesHelper.loadUserPresets(prefs)
        val compConfig = CompressorPreferencesHelper.load(prefs)
        val savedCustomComp = CompressorPreferencesHelper.loadSavedCustomProfile(prefs)

        PeqPreferencesHelper.applyToEngine(audioEngine, peqConfig)
        CompressorPreferencesHelper.applyToEngine(audioEngine, compConfig)
        val initialHwVol = prefs.getBoolean("dac_hw_volume_enabled", false) &&
            !peqConfig.enabled && !compConfig.enabled
        audioEngine.setHardwareVolumeEnabled(initialHwVol)

        return InitialDspPrefsSnapshot(
            peqConfig = peqConfig,
            userPeqPresets = userPresets,
            compressorConfig = compConfig,
            customCompressorProfile = savedCustomComp
        )
    }

    private fun wireUsbCallbacks(
        context: Context,
        audioEngine: AudioEngine,
        usbAudioController: UsbAudioController,
        sessionStore: PlaybackSessionStore,
        onDacReady: (String) -> Unit,
        onDacDetached: (deviceName: String?, fd: Int?) -> Unit,
        onStateChanged: () -> Unit
    ) {
        usbAudioController.onDeviceReady = { fd ->
            AudioPlayerManager.nextUsbSessionGen()
            UsbAudioController.log("AudioPlayerManager onDeviceReady: calling audioEngine.initUsbDac(FD=$fd)")
            val connected = audioEngine.initUsbDac(fd)
            sessionStore.update { it.copy(isDacConnected = connected) }
            UsbAudioController.log("AudioPlayerManager onDeviceReady: initUsbDac returned $connected")
            if (!connected) {
                Log.e("AudioPlayerManager", "initUsbDac failed for FD $fd! Closing USB connection to avoid wedged state.")
                usbAudioController.closeDevice()
            } else {
                val currentPrefs = AppPreferences.get(context)
                val currentPeq = PeqPreferencesHelper.load(currentPrefs)
                val currentComp = CompressorPreferencesHelper.load(currentPrefs)
                AudioEngine.applyBufferProfile(currentPrefs.getInt("usb_buffer_profile", 1))
                PeqPreferencesHelper.applyToEngine(audioEngine, currentPeq)
                CompressorPreferencesHelper.applyToEngine(audioEngine, currentComp)
                val dacName = try {
                    JSONObject(audioEngine.getDacInfo()).optString("productName", "USB DAC")
                } catch (_: Exception) {
                    "USB DAC"
                }
                val savedVol = loadSavedVolumeForDac(currentPrefs, dacName, true)
                val hwVolEnabled = currentPrefs.getBoolean("dac_hw_volume_enabled", false) &&
                    !currentPeq.enabled && !currentComp.enabled
                audioEngine.setSoftwareVolume(savedVol)
                audioEngine.setHardwareVolumeEnabled(hwVolEnabled)
                // Activate phone speaker redirection immediately for both Standby/PAUSE and PLAY (#NOTE 1)
                PhoneSpeakerRoutingCoordinator.onDacConnected(context.applicationContext)
                Handler(Looper.getMainLooper()).post {
                    onDacReady(dacName)
                }
            }
            Log.i("AudioPlayerManager", "USB DAC initialized. Connected: $connected")
            onStateChanged()
        }

        usbAudioController.onDeviceDetached = { deviceName, fd ->
            Log.w("AudioPlayerManager", "USB DAC physically detached. Handling safe teardown.")
            onDacDetached(deviceName, fd)
        }
    }
}
