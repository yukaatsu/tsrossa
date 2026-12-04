package com.yuka.musicplayer.player

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.yuka.musicplayer.audio.AudioEngine
import com.yuka.musicplayer.audio.AudioPlayerManager
import com.yuka.musicplayer.audio.DacVolumeState
import com.yuka.musicplayer.model.PlaybackSource
import com.yuka.musicplayer.model.RepeatMode
import com.yuka.musicplayer.model.TrackInfo
import kotlinx.coroutines.delay
import java.io.File

/**
 * Pure gatekeeper determining whether a track play/resume request is permitted.
 * tsrossa streams bit-perfect audio exclusively to an external USB DAC; when no USB DAC
 * is connected (isDacConnected == false), playback must be blocked and the user notified.
 */
internal fun canProceedWithDacPlayback(isDacConnected: Boolean): Boolean = isDacConnected

/**
 * Determines whether the UI `isPlaying` state needs reconciliation against actual native engine
 * status, skipping false-positives while an async play/resume command is in flight or when no track is loaded.
 */
internal fun shouldReconcilePlayingState(
    uiPlaying: Boolean,
    nativePlaying: Boolean,
    hasTrack: Boolean,
    isTransitionInFlight: Boolean
): Boolean {
    if (!hasTrack) return false
    if (uiPlaying == nativePlaying) return false
    if (!uiPlaying && nativePlaying) return true
    return !isTransitionInFlight
}

@Stable
class PlaybackStateHolder(
    initialTrack: TrackInfo?,
    initialIsPlaying: Boolean,
    initialIsShuffleEnabled: Boolean,
    initialRepeatMode: RepeatMode,
    initialPlaybackSourceStr: String,
    initialActivePlaylistId: String? = null,
    initialLibraryFiles: List<File> = emptyList(),
    initialShuffledList: List<File> = emptyList(),
    initialShuffleIndex: Int = -1,
    initialSequenceAnchorFile: File? = initialTrack?.file,
    val playbackPositionHolder: PlaybackPositionHolder
) {
    var currentTrack by mutableStateOf<TrackInfo?>(initialTrack)
    var sequenceAnchorTrackFile by mutableStateOf<File?>(initialSequenceAnchorFile)
    var isPlaying by mutableStateOf(initialIsPlaying)
    var isNowPlayingExpanded by mutableStateOf(initialIsPlaying && initialTrack != null)
    @Volatile
    var lastExpandTimestampMs: Long = 0L
    var isShuffleEnabled by mutableStateOf(initialIsShuffleEnabled)
    var repeatMode by mutableStateOf(initialRepeatMode)
    var priorityQueue by mutableStateOf<List<File>>(AudioPlayerManager.priorityQueue)
    var playbackLibraryFiles by mutableStateOf<List<File>>(initialLibraryFiles)
    var shuffledList by mutableStateOf<List<File>>(initialShuffledList)
    var currentShuffleIndex by mutableIntStateOf(initialShuffleIndex)
    val playbackHistory = mutableListOf<File>()
    var activePlayingPlaylistId by mutableStateOf<String?>(initialActivePlaylistId)
    var currentPlaybackSourceStr by mutableStateOf(initialPlaybackSourceStr)
    var pausedByTransientLoss by mutableStateOf(false)
    var formatIncompatibleError by mutableStateOf<String?>(null)
    var showDacRequiredNoticeDialog by mutableStateOf(false)

    var onPlayTrackInternal: ((
        file: File,
        isAutoAdvance: Boolean,
        recordHistory: Boolean,
        source: PlaybackSource?,
        playlistId: String?,
        targetSource: PlaybackSource?,
        initialSeekSeconds: Double,
        fromPriorityQueue: Boolean,
        expandNowPlaying: Boolean,
        queueContextFiles: List<File>?,
        shuffleOverride: Boolean?
    ) -> Unit)? = null

    fun playTrack(
        file: File,
        isAutoAdvance: Boolean = false,
        recordHistory: Boolean = true,
        source: PlaybackSource? = null,
        playlistId: String? = null,
        targetSource: PlaybackSource? = null,
        initialSeekSeconds: Double = -1.0,
        fromPriorityQueue: Boolean = false,
        expandNowPlaying: Boolean = false,
        queueContextFiles: List<File>? = null,
        shuffleOverride: Boolean? = null
    ) {
        onPlayTrackInternal?.invoke(
            file,
            isAutoAdvance,
            recordHistory,
            source,
            playlistId,
            targetSource,
            initialSeekSeconds,
            fromPriorityQueue,
            expandNowPlaying,
            queueContextFiles,
            shuffleOverride
        )
    }

    lateinit var playNext: (isAutoAdvance: Boolean) -> Unit
    lateinit var playPrev: () -> Unit
    lateinit var toggleShuffle: () -> Unit
    lateinit var cycleRepeat: () -> Unit
    lateinit var sharedOnTogglePlay: () -> Unit
    lateinit var handleTracksDeleted: (List<File>) -> Unit
    lateinit var syncPreparedNextTrack: () -> Unit
    lateinit var getActiveTrackList: (source: PlaybackSource) -> List<File>
    lateinit var stopEngineAsync: () -> Unit

    val isNowPlayingVisible: Boolean
        get() = isNowPlayingExpanded && currentTrack != null

    val currentPlaybackSource: PlaybackSource
        get() = runCatching { PlaybackSource.valueOf(currentPlaybackSourceStr) }.getOrDefault(PlaybackSource.LIBRARY)
}

@Composable
fun rememberPlaybackStateHolder(
    audioEngine: AudioEngine,
    libraryState: LibraryStateHolder,
    dacVolumeState: DacVolumeState,
    sharedPref: SharedPreferences,
    context: Context
): PlaybackStateHolder {
    val appContext = remember(context) { context.applicationContext }
    val playbackScope = AudioPlayerManager.playbackScope
    val initialShuffle = remember { sharedPref.getBoolean("shuffle_enabled", false) }
    val initialRepeat = remember {
        runCatching {
            RepeatMode.valueOf(sharedPref.getString("repeat_mode", RepeatMode.OFF.name) ?: RepeatMode.OFF.name)
        }.getOrDefault(RepeatMode.OFF)
    }

    val playbackPositionHolder = remember { PlaybackPositionHolder(0.0) }
    val state = remember {
        val initialTrack = AudioPlayerManager.currentTrack
        PlaybackStateHolder(
            initialTrack = initialTrack,
            initialIsPlaying = AudioPlayerManager.isPlaying || audioEngine.isPlaying(),
            initialIsShuffleEnabled = initialShuffle,
            initialRepeatMode = initialRepeat,
            initialPlaybackSourceStr = AudioPlayerManager.currentPlaybackSource.name,
            initialActivePlaylistId = AudioPlayerManager.activePlayingPlaylistId,
            initialLibraryFiles = AudioPlayerManager.playbackLibraryFiles,
            initialShuffledList = AudioPlayerManager.shuffledList,
            initialShuffleIndex = AudioPlayerManager.currentShuffleIndex,
            initialSequenceAnchorFile = AudioPlayerManager.sequenceAnchorTrackFile ?: initialTrack?.file,
            playbackPositionHolder = playbackPositionHolder
        )
    }

    val controller = remember(audioEngine, libraryState, dacVolumeState, appContext) {
        val preloadCoordinator = GaplessPreloadCoordinator(playbackScope, audioEngine)
        val trackLoader = TrackPlaybackLoader(appContext, playbackScope, audioEngine, state, dacVolumeState)
        PlaybackController(appContext, playbackScope, audioEngine, state, libraryState, preloadCoordinator, trackLoader).also { ctrl ->
            state.getActiveTrackList = ctrl::getActiveTrackList
            state.syncPreparedNextTrack = ctrl::syncPreparedNextTrack
            state.onPlayTrackInternal = ctrl::playTrack
            state.playNext = ctrl::playNext
            state.playPrev = ctrl::playPrev
            state.toggleShuffle = ctrl::toggleShuffle
            state.cycleRepeat = ctrl::cycleRepeat
            state.sharedOnTogglePlay = ctrl::sharedOnTogglePlay
            state.handleTracksDeleted = ctrl::handleTracksDeleted
            state.stopEngineAsync = ctrl::stopEngineAsync
        }
    }

    LaunchedEffect(Unit) {
        AudioPlayerManager.sessionStore.state.collect { snapshot ->
            if (state.currentTrack !== snapshot.currentTrack) {
                state.currentTrack = snapshot.currentTrack
            }
            if (state.isPlaying != snapshot.isPlaying) {
                state.isPlaying = snapshot.isPlaying
            }
        }
    }

    LaunchedEffect(state.currentTrack, state.isPlaying) {
        while (state.isPlaying && state.currentTrack != null) {
            playbackPositionHolder.updateFromPolling(audioEngine.getPosition())
            delay(200)
        }
    }

    LaunchedEffect(state.currentTrack) {
        var discordantStoppedPolls = 0
        while (state.currentTrack != null) {
            delay(1000L)
            val nativePlaying = audioEngine.isPlaying()
            val inFlight = controller.isPlaybackTransitionInFlight()
            if (shouldReconcilePlayingState(state.isPlaying, nativePlaying, hasTrack = true, isTransitionInFlight = inFlight)) {
                if (nativePlaying) {
                    discordantStoppedPolls = 0
                    state.isPlaying = true
                    AudioPlayerManager.isPlaying = true
                } else {
                    discordantStoppedPolls++
                    if (discordantStoppedPolls >= 2) {
                        discordantStoppedPolls = 0
                        state.isPlaying = false
                        AudioPlayerManager.isPlaying = false
                    }
                }
            } else {
                discordantStoppedPolls = 0
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && state.currentTrack != null) {
                val nativePlaying = audioEngine.isPlaying()
                val inFlight = controller.isPlaybackTransitionInFlight()
                if (shouldReconcilePlayingState(state.isPlaying, nativePlaying, hasTrack = true, isTransitionInFlight = inFlight)) {
                    state.isPlaying = nativePlaying
                    AudioPlayerManager.isPlaying = nativePlaying
                }
                if (nativePlaying) {
                    playbackPositionHolder.forceSet(audioEngine.getPosition())
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.currentTrack) {
        if (state.currentTrack == null) state.isNowPlayingExpanded = false
        AudioPlayerManager.currentTrack = state.currentTrack
    }

    LaunchedEffect(state.isPlaying) {
        AudioPlayerManager.isPlaying = state.isPlaying
        val expandTs = state.lastExpandTimestampMs.coerceAtLeast(controller.lastNowPlayingExpandTimestampMs)
        val elapsedSinceExpand = SystemClock.uptimeMillis() - expandTs
        if (elapsedSinceExpand in 0L..420L) delay(430L - elapsedSinceExpand)

        PlaybackServiceBridge.syncForegroundServiceState(
            context = appContext,
            isPlaying = state.isPlaying,
            hasActiveTrack = state.currentTrack != null
        )
    }

    LaunchedEffect(state.isShuffleEnabled) {
        sharedPref.edit().putBoolean("shuffle_enabled", state.isShuffleEnabled).apply()
    }
    LaunchedEffect(state.repeatMode) {
        sharedPref.edit().putString("repeat_mode", state.repeatMode.name).apply()
    }
    LaunchedEffect(state.currentPlaybackSourceStr) {
        AudioPlayerManager.currentPlaybackSource = state.currentPlaybackSource
    }
    LaunchedEffect(state.activePlayingPlaylistId) {
        AudioPlayerManager.activePlayingPlaylistId = state.activePlayingPlaylistId
    }

    DisposableEffect(controller) {
        PlaybackServiceBridge.bindCallbacks(
            audioEngine = audioEngine,
            state = state,
            controller = controller,
            onAutoAdvanceNext = { controller.playNext(true) }
        )
        onDispose { PlaybackServiceBridge.unbindIfIdle(audioEngine) }
    }

    return state
}
