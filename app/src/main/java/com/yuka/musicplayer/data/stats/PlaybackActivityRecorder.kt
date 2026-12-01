package com.yuka.musicplayer.data.stats

import android.content.Context
import android.os.SystemClock
import com.yuka.musicplayer.model.TrackInfo
import com.yuka.musicplayer.ui.diagnostics.ConnectedDacIdentity
import com.yuka.musicplayer.util.ArtistNameNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Non-blocking playback activity & DAC usage telemetry recorder.
 * Uses a single sequential IO dispatcher (`limitedParallelism(1)`) so playback calls
 * (`audioEngine.playAudio`, UI main thread) never wait on SQLite transactions.
 */
object PlaybackActivityRecorder {

    private data class ActiveSession(
        val filePath: String,
        var title: String,
        var artist: String,
        var album: String,
        var primaryArtistKey: String,
        var albumKey: String,
        var formatLabel: String,
        var sampleRateHz: Int,
        var bitDepth: Int,
        var durationMs: Long,
        var dacIdentity: ConnectedDacIdentity?,
        val startedAtWallMs: Long,
        var accumulatedListenMs: Long = 0L,
        var segmentStartElapsedMs: Long = -1L
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dbDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val scope = CoroutineScope(SupervisorJob() + dbDispatcher)

    private val _snapshotFlow = MutableStateFlow(PlaybackStatsSnapshot.EMPTY)
    val snapshotFlow: StateFlow<PlaybackStatsSnapshot> = _snapshotFlow.asStateFlow()

    @Volatile
    private var dbHelper: PlaybackStatsDatabaseHelper? = null

    private var activeSession: ActiveSession? = null

    fun init(context: Context) {
        if (dbHelper != null) return
        val appContext = context.applicationContext
        val helper = PlaybackStatsDatabaseHelper.getInstance(appContext)
        dbHelper = helper
        scope.launch {
            _snapshotFlow.value = runCatching {
                helper.querySnapshot(StatsTimeRange.ALL_TIME)
            }.getOrDefault(PlaybackStatsSnapshot.EMPTY)
        }
    }

    internal fun onTrackPlaybackStarted(
        filePath: String,
        title: String,
        artist: String,
        album: String,
        albumArtist: String = "",
        formatLabel: String = "",
        sampleRateHz: Int = 0,
        bitDepth: Int = 0,
        durationMs: Long = 0L,
        dacIdentity: ConnectedDacIdentity? = null
    ) {
        if (filePath.isBlank() || dbHelper == null) return
        val elapsedNow = SystemClock.elapsedRealtime()
        val wallNow = System.currentTimeMillis()
        scope.launch {
            flushActiveSessionInternal(completed = false, elapsedNow = elapsedNow, wallNow = wallNow)
            val (artistDisplay, artistKey, albumKey) = resolveCatalogKeys(
                artist = artist,
                albumArtist = albumArtist,
                album = album
            )
            activeSession = ActiveSession(
                filePath = filePath,
                title = title.ifBlank { filePath.substringAfterLast('/') },
                artist = artistDisplay,
                album = album.trim(),
                primaryArtistKey = artistKey,
                albumKey = albumKey,
                formatLabel = formatLabel,
                sampleRateHz = sampleRateHz,
                bitDepth = bitDepth,
                durationMs = durationMs.coerceAtLeast(0L),
                dacIdentity = dacIdentity,
                startedAtWallMs = wallNow,
                accumulatedListenMs = 0L,
                segmentStartElapsedMs = elapsedNow
            )
        }
    }

    internal fun onTrackMetadataEnriched(
        track: TrackInfo,
        albumArtist: String = ""
    ) {
        if (dbHelper == null) return
        val path = track.file.absolutePath
        scope.launch {
            val session = activeSession ?: return@launch
            if (session.filePath != path) return@launch
            val (artistDisplay, artistKey, albumKey) = resolveCatalogKeys(
                artist = track.artist,
                albumArtist = track.albumArtist.ifBlank { albumArtist },
                album = track.album
            )
            session.title = track.title.ifBlank { session.title }
            session.artist = if (artistDisplay != "Unknown Artist" || session.artist.isBlank()) artistDisplay else session.artist
            session.album = track.album.trim().ifBlank { session.album }
            session.primaryArtistKey = artistKey
            if (albumKey.isNotEmpty()) session.albumKey = albumKey
            if (track.codec.isNotBlank()) session.formatLabel = track.codec
            if (track.sampleRateHz > 0) session.sampleRateHz = track.sampleRateHz
            if (track.bitDepth > 0) session.bitDepth = track.bitDepth
            if (track.durationSeconds > 0.0) {
                session.durationMs = (track.durationSeconds * 1000.0).toLong().coerceAtLeast(0L)
            }
        }
    }

    fun onPlaybackPaused() {
        if (dbHelper == null) return
        val elapsedNow = SystemClock.elapsedRealtime()
        scope.launch {
            val session = activeSession ?: return@launch
            if (session.segmentStartElapsedMs >= 0L) {
                session.accumulatedListenMs += (elapsedNow - session.segmentStartElapsedMs).coerceAtLeast(0L)
                session.segmentStartElapsedMs = -1L
            }
        }
    }

    fun onPlaybackResumed(dacIdentity: ConnectedDacIdentity? = null) {
        if (dbHelper == null) return
        val elapsedNow = SystemClock.elapsedRealtime()
        scope.launch {
            val session = activeSession ?: return@launch
            if (dacIdentity != null && session.dacIdentity == null) {
                session.dacIdentity = dacIdentity
            }
            if (session.segmentStartElapsedMs < 0L) {
                session.segmentStartElapsedMs = elapsedNow
            }
        }
    }

    fun onPlaybackStopped(completed: Boolean) {
        if (dbHelper == null) return
        val elapsedNow = SystemClock.elapsedRealtime()
        val wallNow = System.currentTimeMillis()
        scope.launch {
            flushActiveSessionInternal(completed = completed, elapsedNow = elapsedNow, wallNow = wallNow)
        }
    }

    fun syncLibraryFirstSeen(filesWithLastMod: List<Pair<String, Long>>) {
        val helper = dbHelper ?: return
        if (filesWithLastMod.isEmpty()) return
        val nowMs = System.currentTimeMillis()
        scope.launch {
            runCatching {
                val firstSeen = helper.syncLibraryFirstSeen(filesWithLastMod, nowMs)
                _snapshotFlow.value = _snapshotFlow.value.copy(firstSeenMap = firstSeen)
            }
        }
    }

    suspend fun querySnapshotForRange(range: StatsTimeRange): PlaybackStatsSnapshot {
        val helper = dbHelper ?: return PlaybackStatsSnapshot.EMPTY.copy(timeRange = range)
        return withContext(dbDispatcher) {
            runCatching { helper.querySnapshot(range) }
                .getOrDefault(PlaybackStatsSnapshot.EMPTY.copy(timeRange = range))
        }
    }

    suspend fun resetAllStats() {
        val helper = dbHelper ?: return
        withContext(dbDispatcher) {
            activeSession = null
            runCatching {
                val firstSeen = helper.resetAllStats()
                _snapshotFlow.value = PlaybackStatsSnapshot(firstSeenMap = firstSeen)
            }
        }
    }

    private fun flushActiveSessionInternal(
        completed: Boolean,
        elapsedNow: Long,
        wallNow: Long
    ) {
        val session = activeSession ?: return
        activeSession = null
        val helper = dbHelper ?: return

        val runningTail = if (session.segmentStartElapsedMs >= 0L) {
            (elapsedNow - session.segmentStartElapsedMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val totalListenedMs = session.accumulatedListenMs + runningTail
        if (totalListenedMs < 1_000L && !completed) return

        val effectiveListenedMs = totalListenedMs.coerceAtLeast(if (completed) 1_000L else 0L)
        val countedPlay = shouldCountAsPlay(
            listenedMs = effectiveListenedMs,
            durationMs = session.durationMs,
            completed = completed
        )
        val dacKey = buildDacKey(session.dacIdentity)

        runCatching {
            helper.recordSession(
                filePath = session.filePath,
                title = session.title,
                artist = session.artist,
                primaryArtistKey = session.primaryArtistKey,
                album = session.album,
                albumKey = session.albumKey,
                formatLabel = session.formatLabel,
                sampleRateHz = session.sampleRateHz,
                bitDepth = session.bitDepth,
                dacKey = dacKey,
                dacIdentity = session.dacIdentity,
                startedAtMs = session.startedAtWallMs,
                endedAtMs = wallNow.coerceAtLeast(session.startedAtWallMs),
                listenedMs = effectiveListenedMs,
                countedPlay = countedPlay,
                completed = completed
            )
            _snapshotFlow.value = helper.querySnapshot(StatsTimeRange.ALL_TIME)
        }
    }

    private fun resolveCatalogKeys(
        artist: String,
        albumArtist: String,
        album: String
    ): Triple<String, String, String> {
        val resolved = ArtistNameNormalizer.resolveTrackArtists(
            rawAlbumArtist = albumArtist,
            rawArtist = artist
        )
        val cleanAlbum = album.trim()
        val albumKey = if (cleanAlbum.isNotEmpty() && !cleanAlbum.equals("Unknown Album", ignoreCase = true)) {
            val ownerKey = if (ArtistNameNormalizer.isCompilationMarker(albumArtist)) {
                "various_artists"
            } else {
                resolved.primaryKey
            }
            "${cleanAlbum.lowercase()}::$ownerKey"
        } else {
            ""
        }
        return Triple(resolved.primaryArtist, resolved.primaryKey, albumKey)
    }

    private fun buildDacKey(identity: ConnectedDacIdentity?): String {
        if (identity == null) return ""
        val nameKey = identity.displayName.trim().lowercase().replace(Regex("\\s+"), "_")
        return "${identity.vid}:${identity.pid}:$nameKey"
    }
}
