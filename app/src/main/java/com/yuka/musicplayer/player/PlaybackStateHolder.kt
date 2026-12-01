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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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

@Stable
class PlaybackStateHolder(
    initialTrack: TrackInfo?,
    initialIsPlaying: Boolean,
    initialIsShuffleEnabled: Boolean,
    initialRepeatMode: RepeatMode,
    initialPlaybackSourceStr: String,
    val playbackPositionHolder: PlaybackPositionHolder
) {
    var currentTrack by mutableStateOf<TrackInfo?>(initialTrack)
    var sequenceAnchorTrackFile by mutableStateOf<File?>(initialTrack?.file)
    var isPlaying by mutableStateOf(initialIsPlaying)
    var isNowPlayingExpanded by mutableStateOf(initialIsPlaying && initialTrack != null)
    @Volatile
    var lastExpandTimestampMs: Long = 0L
    var isShuffleEnabled by mutableStateOf(initialIsShuffleEnabled)
    var repeatMode by mutableStateOf(initialRepeatMode)
    var priorityQueue by mutableStateOf<List<File>>(AudioPlayerManager.priorityQueue)
    var playbackLibraryFiles by mutableStateOf<List<File>>(emptyList())
    var shuffledList by mutableStateOf<List<File>>(emptyList())
    var currentShuffleIndex by mutableIntStateOf(-1)
    val playbackHistory = mutableListOf<File>()
    var activePlayingPlaylistId by mutableStateOf<String?>(null)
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
    val coroutineScope = rememberCoroutineScope()
    val initialShuffle = remember { sharedPref.getBoolean("shuffle_enabled", false) }
    val initialRepeat = remember {
        runCatching {
            RepeatMode.valueOf(sharedPref.getString("repeat_mode", RepeatMode.OFF.name) ?: RepeatMode.OFF.name)
        }.getOrDefault(RepeatMode.OFF)
    }

    val playbackPositionHolder = remember { PlaybackPositionHolder(0.0) }
    val state = remember {
        PlaybackStateHolder(
            initialTrack = AudioPlayerManager.currentTrack,
            initialIsPlaying = AudioPlayerManager.isPlaying || audioEngine.isPlaying(),
            initialIsShuffleEnabled = initialShuffle,
            initialRepeatMode = initialRepeat,
            initialPlaybackSourceStr = PlaybackSource.LIBRARY.name,
            playbackPositionHolder = playbackPositionHolder
        )
    }

    val controller = remember(audioEngine, libraryState, dacVolumeState, context) {
        val preloadCoordinator = GaplessPreloadCoordinator(coroutineScope, audioEngine)
        val trackLoader = TrackPlaybackLoader(context, coroutineScope, audioEngine, state, dacVolumeState)
        PlaybackController(context, coroutineScope, audioEngine, state, libraryState, preloadCoordinator, trackLoader).also { ctrl ->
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

    LaunchedEffect(state.currentTrack, state.isPlaying) {
        while (state.isPlaying && state.currentTrack != null) {
            playbackPositionHolder.updateFromPolling(audioEngine.getPosition())
            delay(200)
        }
    }

    LaunchedEffect(state.currentTrack, state.isPlaying) {
        if (state.currentTrack == null) state.isNowPlayingExpanded = false
        AudioPlayerManager.currentTrack = state.currentTrack
        AudioPlayerManager.isPlaying = state.isPlaying

        val expandTs = state.lastExpandTimestampMs.coerceAtLeast(controller.lastNowPlayingExpandTimestampMs)
        val elapsedSinceExpand = SystemClock.uptimeMillis() - expandTs
        if (elapsedSinceExpand in 0L..420L) delay(430L - elapsedSinceExpand)

        PlaybackServiceBridge.syncForegroundServiceState(
            context = context,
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

    val currentPlayNext by rememberUpdatedState(controller::playNext)
    DisposableEffect(controller) {
        PlaybackServiceBridge.bindCallbacks(
            coroutineScope = coroutineScope,
            audioEngine = audioEngine,
            state = state,
            controller = controller,
            onAutoAdvanceNext = { currentPlayNext(true) }
        )
        onDispose { PlaybackServiceBridge.unbindIfIdle(audioEngine) }
    }

    return state
}
