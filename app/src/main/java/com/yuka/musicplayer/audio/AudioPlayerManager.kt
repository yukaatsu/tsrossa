package com.yuka.musicplayer.audio

import android.content.Context
import android.util.Log
import com.yuka.musicplayer.audio.compressor.CompressorConfig
import com.yuka.musicplayer.audio.compressor.SavedCustomCompressorProfile
import com.yuka.musicplayer.data.stats.PlaybackActivityRecorder
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.diagnostics.ConnectedDacIdentity
import java.io.File
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.UserPeqPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong

object AudioPlayerManager {
    lateinit var audioEngine: AudioEngine
    lateinit var usbAudioController: UsbAudioController
    private var appContext: Context? = null
    private val playbackScopeJob = SupervisorJob()
    internal val playbackScope = CoroutineScope(playbackScopeJob + Dispatchers.Main.immediate)
    private val usbTeardownExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tsrossa-usb-teardown")
    }
    private val usbSessionGen = AtomicLong(0L)

    internal val sessionStore = PlaybackSessionStore()

    internal fun nextUsbSessionGen(): Long = usbSessionGen.incrementAndGet()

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

    @Volatile
    var activeDacIdentity: ConnectedDacIdentity? = null

    var currentTrack: TrackInfo?
        get() = sessionStore.current.currentTrack
        set(value) = sessionStore.update { it.copy(currentTrack = value) }

    var isPlaying: Boolean
        get() = sessionStore.current.isPlaying
        set(value) = sessionStore.update { it.copy(isPlaying = value) }

    var isDacConnected: Boolean
        get() = sessionStore.current.isDacConnected
        set(value) = sessionStore.update { it.copy(isDacConnected = value) }

    var currentPlaybackSource: PlaybackSource
        get() = sessionStore.current.currentPlaybackSource
        set(value) = sessionStore.update { it.copy(currentPlaybackSource = value) }

    var activePlayingPlaylistId: String?
        get() = sessionStore.current.activePlayingPlaylistId
        set(value) = sessionStore.update { it.copy(activePlayingPlaylistId = value) }

    var playlistPaths: List<String>
        get() = sessionStore.current.playlistPaths
        set(value) = sessionStore.update { it.copy(playlistPaths = value) }

    var priorityQueue: List<File>
        get() = sessionStore.current.priorityQueue
        set(value) = sessionStore.update { it.copy(priorityQueue = value) }

    var playbackLibraryFiles: List<File>
        get() = sessionStore.current.playbackLibraryFiles
        set(value) = sessionStore.update { it.copy(playbackLibraryFiles = value) }

    var shuffledList: List<File>
        get() = sessionStore.current.shuffledList
        set(value) = sessionStore.update { it.copy(shuffledList = value) }

    var currentShuffleIndex: Int
        get() = sessionStore.current.currentShuffleIndex
        set(value) = sessionStore.update { it.copy(currentShuffleIndex = value) }

    var sequenceAnchorTrackFile: File?
        get() = sessionStore.current.sequenceAnchorTrackFile
        set(value) = sessionStore.update { it.copy(sequenceAnchorTrackFile = value) }

    var onPlayNext: (() -> Unit)? = null
    var onPlayPrev: (() -> Unit)? = null
    var onTogglePlay: (() -> Unit)? = null
    var onSeekTo: ((Double) -> Unit)? = null
    var onDacDetached: (() -> Unit)? = null
    var onDacAttached: (() -> Unit)? = null
    var onDacReady: ((String) -> Unit)? = null
    var onNotificationUpdateRequired: (() -> Unit)? = null

    /**
     * Non-blocking startup entry point preparing engine/USB handles immediately and restoring DSP on the boot thread.
     */
    fun initializeAsync(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (!::audioEngine.isInitialized) {
            audioEngine = AudioEngine()
        }
        if (!::usbAudioController.isInitialized) {
            usbAudioController = UsbAudioController(ctx)
        } else {
            usbAudioController.ensureRegistered()
        }
        AudioBootBootstrapper.startAsyncBoot(
            context = ctx,
            audioEngine = audioEngine,
            usbAudioController = usbAudioController,
            sessionStore = sessionStore,
            onPrefsLoaded = { snapshot ->
                cachedPeqConfig = snapshot.peqConfig
                cachedUserPeqPresets = snapshot.userPeqPresets
                cachedCompressorConfig = snapshot.compressorConfig
                cachedCustomCompressorProfile = snapshot.customCompressorProfile
                hasAppliedInitialAudioPrefs = true
            },
            onBootReady = { isInitialized = true },
            onDacReady = { dacName -> onDacReady?.invoke(dacName) },
            onDacDetached = { deviceName, fd -> handleDacDetached(deviceName, fd) },
            onStateChanged = { notifyStateChanged() }
        )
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
        AudioBootBootstrapper.awaitBoot(timeoutMs)
    }

    fun requestUsbScanAsync(force: Boolean = false) {
        if (!::usbAudioController.isInitialized) return
        AudioBootBootstrapper.requestUsbScanAsync(
            usbAudioController = usbAudioController,
            isInitializedProvider = { isInitialized },
            isDacConnectedProvider = { isDacConnected },
            force = force
        )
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

    fun handleDacDetached(detachedDeviceName: String? = null, detachedFd: Int? = null) {
        val detachGen = usbSessionGen.get()
        PlaybackActivityRecorder.onPlaybackStopped(completed = false)
        activeDacIdentity = null
        PhoneSpeakerRoutingCoordinator.onDacDisconnected(appContext)
        if (::audioEngine.isInitialized) {
            runCatching { audioEngine.pauseAudio() }
        }
        sessionStore.update { it.copy(isPlaying = false, isDacConnected = false) }
        notifyStateChanged()
        onDacDetached?.invoke()
        usbTeardownExecutor.execute {
            val sameSession = (usbSessionGen.get() == detachGen)
            if (::audioEngine.isInitialized && (sameSession || detachedFd != null)) {
                runCatching { audioEngine.closeUsbDacForFd(detachedFd ?: -1) }
            }
            if (::usbAudioController.isInitialized) {
                if (detachedDeviceName != null || detachedFd != null) {
                    usbAudioController.closeDeviceIfMatches(detachedDeviceName, detachedFd)
                } else if (usbSessionGen.get() == detachGen) {
                    usbAudioController.closeDevice()
                }
            }
        }
    }

    fun handleDacAttached() {
        onDacAttached?.invoke()
    }

    fun notifyStateChanged() {
        sessionStore.emitEvent(PlaybackUiEvent.NotificationSyncRequested)
        onNotificationUpdateRequired?.invoke()
    }

    /**
     * Lock-free, non-blocking immediate audio silencing safe to invoke from Main Thread shutdown hooks.
     */
    fun pauseImmediateForShutdown() {
        PlaybackActivityRecorder.onPlaybackStopped(completed = false)
        if (::audioEngine.isInitialized) {
            runCatching { audioEngine.pauseAudio() }
        }
        sessionStore.update { it.copy(isPlaying = false) }
        notifyStateChanged()
    }

    fun release() {
        pauseImmediateForShutdown()
        playbackScopeJob.cancelChildren()
        onPlayNext = null
        onPlayPrev = null
        onTogglePlay = null
        onSeekTo = null
        onNotificationUpdateRequired = null
        if (::audioEngine.isInitialized) {
            audioEngine.onTrackFinishedCallback = null
            audioEngine.onTrackTransitionCallback = null
            audioEngine.onUsbStallFaultCallback = null
            audioEngine.onDeviceForceDisconnectedCallback = null
            audioEngine.onFormatIncompatibleCallback = null
        }
        if (!isInitialized) {
            sessionStore.resetSession()
            return
        }
        PhoneSpeakerRoutingCoordinator.onDacDisconnected(appContext)
        try {
            audioEngine.closeUsbDac()
        } catch (e: Exception) {
            Log.w("AudioPlayerManager", "Error closing audio engine during release: ${e.message}")
        }
        if (::usbAudioController.isInitialized) {
            usbAudioController.release()
        }
        sessionStore.resetSession()
        isInitialized = false
        hasAppliedInitialAudioPrefs = false
        AudioBootBootstrapper.resetBootGate()
    }
}
