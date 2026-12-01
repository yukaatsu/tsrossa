package com.yuka.musicplayer.data.stats

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.yuka.musicplayer.ui.diagnostics.ConnectedDacIdentity

/**
 * Dedicated SQLite store (`playback_stats.db`, WAL mode) isolated 100% from `music_library_cache.db`.
 * Schema upgrades MUST remain additive/non-destructive.
 */
internal class PlaybackStatsDatabaseHelper private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "playback_stats.db"
        private const val DB_VERSION = 1

        private const val TABLE_SESSIONS = "playback_sessions"
        private const val TABLE_TRACK_STATS = "track_stats"
        private const val TABLE_DAC_STATS = "dac_stats"
        private const val TABLE_FIRST_SEEN = "library_first_seen"

        private const val MS_PER_DAY = 86_400_000L

        @Volatile
        private var instance: PlaybackStatsDatabaseHelper? = null

        fun getInstance(context: Context): PlaybackStatsDatabaseHelper {
            return instance ?: synchronized(this) {
                instance ?: PlaybackStatsDatabaseHelper(context).also { instance = it }
            }
        }
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SESSIONS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                file_path TEXT NOT NULL,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                primary_artist_key TEXT NOT NULL,
                album TEXT NOT NULL,
                album_key TEXT NOT NULL,
                format_label TEXT NOT NULL,
                sample_rate_hz INTEGER NOT NULL,
                bit_depth INTEGER NOT NULL,
                dac_key TEXT NOT NULL,
                dac_name TEXT NOT NULL,
                started_at_ms INTEGER NOT NULL,
                ended_at_ms INTEGER NOT NULL,
                listened_ms INTEGER NOT NULL,
                counted_play INTEGER NOT NULL,
                completed INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_started ON $TABLE_SESSIONS(started_at_ms)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_path ON $TABLE_SESSIONS(file_path)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_album ON $TABLE_SESSIONS(album_key)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sessions_dac ON $TABLE_SESSIONS(dac_key)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_TRACK_STATS (
                file_path TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                artist TEXT NOT NULL,
                album TEXT NOT NULL,
                album_key TEXT NOT NULL,
                primary_artist_key TEXT NOT NULL,
                play_count INTEGER NOT NULL,
                total_listen_ms INTEGER NOT NULL,
                last_played_at_ms INTEGER NOT NULL,
                first_played_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DAC_STATS (
                dac_key TEXT PRIMARY KEY,
                vid INTEGER NOT NULL,
                pid INTEGER NOT NULL,
                product_name TEXT NOT NULL,
                manufacturer_name TEXT NOT NULL,
                display_name TEXT NOT NULL,
                session_count INTEGER NOT NULL,
                track_plays INTEGER NOT NULL,
                total_listen_ms INTEGER NOT NULL,
                last_used_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_FIRST_SEEN (
                file_path TEXT PRIMARY KEY,
                first_seen_at_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Strictly additive migrations only; ensure base schema exists without dropping user stats.
        onCreate(db)
    }

    fun recordSession(
        filePath: String,
        title: String,
        artist: String,
        primaryArtistKey: String,
        album: String,
        albumKey: String,
        formatLabel: String,
        sampleRateHz: Int,
        bitDepth: Int,
        dacKey: String,
        dacIdentity: ConnectedDacIdentity?,
        startedAtMs: Long,
        endedAtMs: Long,
        listenedMs: Long,
        countedPlay: Boolean,
        completed: Boolean
    ) {
        if (filePath.isBlank() || listenedMs <= 0L) return
        val db = writableDatabase
        val safeDacName = dacIdentity?.displayName?.ifBlank { "USB Audio DAC" } ?: "USB Audio DAC"
        val playInc = if (countedPlay) 1 else 0

        db.beginTransaction()
        try {
            val sessionValues = ContentValues().apply {
                put("file_path", filePath)
                put("title", title)
                put("artist", artist)
                put("primary_artist_key", primaryArtistKey)
                put("album", album)
                put("album_key", albumKey)
                put("format_label", formatLabel)
                put("sample_rate_hz", sampleRateHz)
                put("bit_depth", bitDepth)
                put("dac_key", dacKey)
                put("dac_name", if (dacKey.isNotEmpty()) safeDacName else "")
                put("started_at_ms", startedAtMs)
                put("ended_at_ms", endedAtMs)
                put("listened_ms", listenedMs)
                put("counted_play", playInc)
                put("completed", if (completed) 1 else 0)
            }
            db.insert(TABLE_SESSIONS, null, sessionValues)

            db.execSQL(
                """
                INSERT INTO $TABLE_TRACK_STATS (
                    file_path, title, artist, album, album_key, primary_artist_key,
                    play_count, total_listen_ms, last_played_at_ms, first_played_at_ms
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(file_path) DO UPDATE SET
                    title = CASE WHEN excluded.title != '' THEN excluded.title ELSE $TABLE_TRACK_STATS.title END,
                    artist = CASE WHEN excluded.artist != '' THEN excluded.artist ELSE $TABLE_TRACK_STATS.artist END,
                    album = CASE WHEN excluded.album != '' THEN excluded.album ELSE $TABLE_TRACK_STATS.album END,
                    album_key = CASE WHEN excluded.album_key != '' THEN excluded.album_key ELSE $TABLE_TRACK_STATS.album_key END,
                    primary_artist_key = CASE WHEN excluded.primary_artist_key != '' THEN excluded.primary_artist_key ELSE $TABLE_TRACK_STATS.primary_artist_key END,
                    play_count = $TABLE_TRACK_STATS.play_count + excluded.play_count,
                    total_listen_ms = $TABLE_TRACK_STATS.total_listen_ms + excluded.total_listen_ms,
                    last_played_at_ms = MAX($TABLE_TRACK_STATS.last_played_at_ms, excluded.last_played_at_ms)
                """.trimIndent(),
                arrayOf<Any>(
                    filePath, title, artist, album, albumKey, primaryArtistKey,
                    playInc, listenedMs, endedAtMs, startedAtMs
                )
            )

            if (dacKey.isNotBlank() && dacIdentity != null) {
                db.execSQL(
                    """
                    INSERT INTO $TABLE_DAC_STATS (
                        dac_key, vid, pid, product_name, manufacturer_name, display_name,
                        session_count, track_plays, total_listen_ms, last_used_at_ms
                    ) VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?, ?)
                    ON CONFLICT(dac_key) DO UPDATE SET
                        product_name = CASE WHEN excluded.product_name != '' THEN excluded.product_name ELSE $TABLE_DAC_STATS.product_name END,
                        manufacturer_name = CASE WHEN excluded.manufacturer_name != '' THEN excluded.manufacturer_name ELSE $TABLE_DAC_STATS.manufacturer_name END,
                        display_name = CASE WHEN excluded.display_name != '' THEN excluded.display_name ELSE $TABLE_DAC_STATS.display_name END,
                        session_count = $TABLE_DAC_STATS.session_count + 1,
                        track_plays = $TABLE_DAC_STATS.track_plays + excluded.track_plays,
                        total_listen_ms = $TABLE_DAC_STATS.total_listen_ms + excluded.total_listen_ms,
                        last_used_at_ms = MAX($TABLE_DAC_STATS.last_used_at_ms, excluded.last_used_at_ms)
                    """.trimIndent(),
                    arrayOf<Any>(
                        dacKey,
                        dacIdentity.vid,
                        dacIdentity.pid,
                        dacIdentity.productName,
                        dacIdentity.manufacturerName,
                        safeDacName,
                        playInc,
                        listenedMs,
                        endedAtMs
                    )
                )
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun syncLibraryFirstSeen(
        filesWithLastMod: List<Pair<String, Long>>,
        nowMs: Long = System.currentTimeMillis()
    ): Map<String, Long> {
        val db = writableDatabase
        val existingMap = readFirstSeenMap(db)
        val upserts = computeFirstSeenUpserts(filesWithLastMod, existingMap.keys, nowMs)
        if (upserts.isEmpty()) return existingMap

        val merged = HashMap<String, Long>(existingMap.size + upserts.size).apply {
            putAll(existingMap)
        }
        db.beginTransaction()
        try {
            val stmt = db.compileStatement(
                "INSERT OR IGNORE INTO $TABLE_FIRST_SEEN (file_path, first_seen_at_ms) VALUES (?, ?)"
            )
            for ((path, ts) in upserts) {
                stmt.clearBindings()
                stmt.bindString(1, path)
                stmt.bindLong(2, ts)
                stmt.executeInsert()
                merged[path] = ts
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return merged
    }

    fun querySnapshot(
        range: StatsTimeRange = StatsTimeRange.ALL_TIME,
        limit: Int = 25,
        nowMs: Long = System.currentTimeMillis()
    ): PlaybackStatsSnapshot {
        val db = readableDatabase
        val cutoffMs = range.cutoffDays?.let { days -> nowMs - days * MS_PER_DAY } ?: 0L
        val firstSeenMap = readFirstSeenMap(db)
        val recentPaths = readRecentlyPlayedPaths(db, limit = 20)

        val tracks = queryTopTracks(db, cutoffMs, limit)
        val (totalPlays, totalListenMs) = queryTotals(db, cutoffMs)
        val topAlbums = queryTopAlbums(db, cutoffMs, limit)
        val topArtists = queryTopArtists(db, cutoffMs, limit)
        val topDacs = queryTopDacs(db, cutoffMs, limit)
        val insights = querySessionInsights(db, cutoffMs, nowMs)

        return PlaybackStatsSnapshot(
            timeRange = range,
            totalPlays = totalPlays,
            totalListenMs = totalListenMs,
            topTracks = tracks,
            topAlbums = topAlbums,
            topArtists = topArtists,
            topDacs = topDacs,
            firstSeenMap = firstSeenMap,
            recentlyPlayedPaths = recentPaths,
            isEmpty = totalPlays == 0 && totalListenMs == 0L,
            completedPlays = insights.completedPlays,
            totalSessions = insights.totalSessions,
            activeStreakDays = insights.activeStreakDays,
            uniqueTracksPlayed = insights.uniqueTracksPlayed,
            uniqueArtistsPlayed = insights.uniqueArtistsPlayed,
            dailyListeningBars = insights.dailyListeningBars,
            timeOfDayBuckets = insights.timeOfDayBuckets,
            formatBreakdown = insights.formatBreakdown
        )
    }

    fun resetAllStats(): Map<String, Long> {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE_SESSIONS, null, null)
            db.delete(TABLE_TRACK_STATS, null, null)
            db.delete(TABLE_DAC_STATS, null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return readFirstSeenMap(db)
    }

    private fun readFirstSeenMap(db: SQLiteDatabase): Map<String, Long> {
        val result = HashMap<String, Long>()
        db.rawQuery("SELECT file_path, first_seen_at_ms FROM $TABLE_FIRST_SEEN", null).use { cursor ->
            while (cursor.moveToNext()) {
                result[cursor.getString(0)] = cursor.getLong(1)
            }
        }
        return result
    }

    private fun readRecentlyPlayedPaths(db: SQLiteDatabase, limit: Int): List<String> {
        val out = ArrayList<String>(limit)
        val seen = HashSet<String>()
        db.rawQuery(
            "SELECT file_path FROM $TABLE_SESSIONS ORDER BY ended_at_ms DESC LIMIT ?",
            arrayOf((limit * 3).toString())
        ).use { cursor ->
            while (cursor.moveToNext() && out.size < limit) {
                val path = cursor.getString(0)
                if (seen.add(path)) out.add(path)
            }
        }
        return out
    }

    private fun queryTotals(db: SQLiteDatabase, cutoffMs: Long): Pair<Int, Long> {
        val query = if (cutoffMs <= 0L) {
            "SELECT COALESCE(SUM(play_count), 0), COALESCE(SUM(total_listen_ms), 0) FROM $TABLE_TRACK_STATS"
        } else {
            "SELECT COALESCE(SUM(counted_play), 0), COALESCE(SUM(listened_ms), 0) FROM $TABLE_SESSIONS WHERE started_at_ms >= $cutoffMs"
        }
        db.rawQuery(query, null).use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getInt(0) to cursor.getLong(1)
            }
        }
        return 0 to 0L
    }

    private fun queryTopTracks(db: SQLiteDatabase, cutoffMs: Long, limit: Int): List<TrackStatEntry> {
        val out = ArrayList<TrackStatEntry>()
        val sql = if (cutoffMs <= 0L) {
            """
            SELECT file_path, title, artist, album, album_key, primary_artist_key,
                   play_count, total_listen_ms, last_played_at_ms
            FROM $TABLE_TRACK_STATS
            WHERE play_count > 0 OR total_listen_ms > 0
            ORDER BY play_count DESC, total_listen_ms DESC, last_played_at_ms DESC
            LIMIT ?
            """.trimIndent()
        } else {
            """
            SELECT file_path, MAX(title), MAX(artist), MAX(album), MAX(album_key), MAX(primary_artist_key),
                   SUM(counted_play) AS plays, SUM(listened_ms) AS listen_ms, MAX(ended_at_ms) AS last_at
            FROM $TABLE_SESSIONS
            WHERE started_at_ms >= $cutoffMs
            GROUP BY file_path
            HAVING plays > 0 OR listen_ms > 0
            ORDER BY plays DESC, listen_ms DESC, last_at DESC
            LIMIT ?
            """.trimIndent()
        }
        db.rawQuery(sql, arrayOf(limit.toString())).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(
                    TrackStatEntry(
                        filePath = cursor.getString(0),
                        title = cursor.getString(1),
                        artist = cursor.getString(2),
                        album = cursor.getString(3),
                        albumKey = cursor.getString(4),
                        primaryArtistKey = cursor.getString(5),
                        playCount = cursor.getInt(6),
                        totalListenMs = cursor.getLong(7),
                        lastPlayedAtMs = cursor.getLong(8)
                    )
                )
            }
        }
        return out
    }

    private fun queryTopAlbums(db: SQLiteDatabase, cutoffMs: Long, limit: Int): List<AlbumStatEntry> {
        val out = ArrayList<AlbumStatEntry>()
        val sql = if (cutoffMs <= 0L) {
            """
            SELECT album_key, MAX(album), MAX(artist), SUM(play_count) AS plays,
                   SUM(total_listen_ms) AS listen_ms, MAX(file_path), MAX(last_played_at_ms) AS last_at
            FROM $TABLE_TRACK_STATS
            WHERE album_key != '' AND (play_count > 0 OR total_listen_ms > 0)
            GROUP BY album_key
            ORDER BY plays DESC, listen_ms DESC, last_at DESC
            LIMIT ?
            """.trimIndent()
        } else {
            """
            SELECT album_key, MAX(album), MAX(artist), SUM(counted_play) AS plays,
                   SUM(listened_ms) AS listen_ms, MAX(file_path), MAX(ended_at_ms) AS last_at
            FROM $TABLE_SESSIONS
            WHERE started_at_ms >= $cutoffMs AND album_key != ''
            GROUP BY album_key
            HAVING plays > 0 OR listen_ms > 0
            ORDER BY plays DESC, listen_ms DESC, last_at DESC
            LIMIT ?
            """.trimIndent()
        }
        db.rawQuery(sql, arrayOf(limit.toString())).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(
                    AlbumStatEntry(
                        albumKey = cursor.getString(0),
                        albumName = cursor.getString(1).ifBlank { "Unknown Album" },
                        artistName = cursor.getString(2).ifBlank { "Unknown Artist" },
                        playCount = cursor.getInt(3),
                        totalListenMs = cursor.getLong(4),
                        coverTrackPath = cursor.getString(5),
                        lastPlayedAtMs = cursor.getLong(6)
                    )
                )
            }
        }
        return out
    }

    private fun queryTopArtists(db: SQLiteDatabase, cutoffMs: Long, limit: Int): List<ArtistStatEntry> {
        val out = ArrayList<ArtistStatEntry>()
        val sql = if (cutoffMs <= 0L) {
            """
            SELECT primary_artist_key, MAX(artist), SUM(play_count) AS plays,
                   SUM(total_listen_ms) AS listen_ms, MAX(file_path), MAX(last_played_at_ms) AS last_at
            FROM $TABLE_TRACK_STATS
            WHERE primary_artist_key != '' AND (play_count > 0 OR total_listen_ms > 0)
            GROUP BY primary_artist_key
            ORDER BY plays DESC, listen_ms DESC, last_at DESC
            LIMIT ?
            """.trimIndent()
        } else {
            """
            SELECT primary_artist_key, MAX(artist), SUM(counted_play) AS plays,
                   SUM(listened_ms) AS listen_ms, MAX(file_path), MAX(ended_at_ms) AS last_at
            FROM $TABLE_SESSIONS
            WHERE started_at_ms >= $cutoffMs AND primary_artist_key != ''
            GROUP BY primary_artist_key
            HAVING plays > 0 OR listen_ms > 0
            ORDER BY plays DESC, listen_ms DESC, last_at DESC
            LIMIT ?
            """.trimIndent()
        }
        db.rawQuery(sql, arrayOf(limit.toString())).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(
                    ArtistStatEntry(
                        primaryArtistKey = cursor.getString(0),
                        artistName = cursor.getString(1).ifBlank { "Unknown Artist" },
                        playCount = cursor.getInt(2),
                        totalListenMs = cursor.getLong(3),
                        coverTrackPath = cursor.getString(4),
                        lastPlayedAtMs = cursor.getLong(5)
                    )
                )
            }
        }
        return out
    }

    private fun queryTopDacs(db: SQLiteDatabase, cutoffMs: Long, limit: Int): List<DacStatEntry> {
        val out = ArrayList<DacStatEntry>()
        val sql = if (cutoffMs <= 0L) {
            """
            SELECT dac_key, display_name, vid, pid, session_count, track_plays, total_listen_ms, last_used_at_ms
            FROM $TABLE_DAC_STATS
            WHERE dac_key != ''
            ORDER BY total_listen_ms DESC, track_plays DESC, last_used_at_ms DESC
            LIMIT ?
            """.trimIndent()
        } else {
            """
            SELECT s.dac_key, MAX(s.dac_name), COALESCE(d.vid, 0), COALESCE(d.pid, 0),
                   COUNT(*), SUM(s.counted_play), SUM(s.listened_ms) AS listen_ms, MAX(s.ended_at_ms) AS last_at
            FROM $TABLE_SESSIONS s
            LEFT JOIN $TABLE_DAC_STATS d ON d.dac_key = s.dac_key
            WHERE s.started_at_ms >= $cutoffMs AND s.dac_key != ''
            GROUP BY s.dac_key
            HAVING listen_ms > 0
            ORDER BY listen_ms DESC, last_at DESC
            LIMIT ?
            """.trimIndent()
        }
        db.rawQuery(sql, arrayOf(limit.toString())).use { cursor ->
            while (cursor.moveToNext()) {
                out.add(
                    DacStatEntry(
                        dacKey = cursor.getString(0),
                        displayName = cursor.getString(1).ifBlank { "USB Audio DAC" },
                        vid = cursor.getInt(2),
                        pid = cursor.getInt(3),
                        sessionCount = cursor.getInt(4),
                        trackPlays = cursor.getInt(5),
                        totalListenMs = cursor.getLong(6),
                        lastUsedAtMs = cursor.getLong(7)
                    )
                )
            }
        }
        return out
    }

    private data class SessionInsightsAggregate(
        val completedPlays: Int,
        val totalSessions: Int,
        val activeStreakDays: Int,
        val uniqueTracksPlayed: Int,
        val uniqueArtistsPlayed: Int,
        val dailyListeningBars: List<DailyListeningBar>,
        val timeOfDayBuckets: List<TimeOfDayBucket>,
        val formatBreakdown: List<FormatDistributionEntry>
    )

    private fun querySessionInsights(
        db: SQLiteDatabase,
        cutoffMs: Long,
        nowMs: Long
    ): SessionInsightsAggregate {
        val samples = ArrayList<SessionTelemetrySample>()
        val uniqueTracks = HashSet<String>()
        val uniqueArtists = HashSet<String>()
        val activeDays = HashSet<Long>()
        val zoneOffsetMs = java.util.TimeZone.getDefault().getOffset(nowMs).toLong()
        var completedCount = 0

        val sql = if (cutoffMs <= 0L) {
            """
            SELECT started_at_ms, listened_ms, counted_play, completed,
                   format_label, sample_rate_hz, bit_depth, file_path, primary_artist_key
            FROM $TABLE_SESSIONS
            ORDER BY started_at_ms ASC
            """.trimIndent()
        } else {
            """
            SELECT started_at_ms, listened_ms, counted_play, completed,
                   format_label, sample_rate_hz, bit_depth, file_path, primary_artist_key
            FROM $TABLE_SESSIONS
            WHERE started_at_ms >= $cutoffMs
            ORDER BY started_at_ms ASC
            """.trimIndent()
        }

        db.rawQuery(sql, null).use { cursor ->
            while (cursor.moveToNext()) {
                val startedAtMs = cursor.getLong(0)
                val listenedMs = cursor.getLong(1)
                val countedPlay = cursor.getInt(2)
                val completed = cursor.getInt(3) == 1
                val formatLabel = cursor.getString(4).orEmpty()
                val sampleRateHz = cursor.getInt(5)
                val bitDepth = cursor.getInt(6)
                val filePath = cursor.getString(7).orEmpty()
                val artistKey = cursor.getString(8).orEmpty()

                if (completed) completedCount++
                if (filePath.isNotEmpty() && (countedPlay > 0 || listenedMs > 0L)) uniqueTracks.add(filePath)
                if (artistKey.isNotEmpty() && (countedPlay > 0 || listenedMs > 0L)) uniqueArtists.add(artistKey)
                if (listenedMs >= 5_000L || countedPlay > 0) {
                    activeDays.add(Math.floorDiv(startedAtMs + zoneOffsetMs, MS_PER_DAY))
                }
                samples.add(
                    SessionTelemetrySample(
                        startedAtMs = startedAtMs,
                        listenedMs = listenedMs,
                        countedPlay = countedPlay,
                        completed = completed,
                        formatLabel = formatLabel,
                        sampleRateHz = sampleRateHz,
                        bitDepth = bitDepth
                    )
                )
            }
        }

        val todayEpochDay = Math.floorDiv(nowMs + zoneOffsetMs, MS_PER_DAY)
        return SessionInsightsAggregate(
            completedPlays = completedCount,
            totalSessions = samples.size,
            activeStreakDays = computeActiveStreakDays(activeDays, todayEpochDay),
            uniqueTracksPlayed = uniqueTracks.size,
            uniqueArtistsPlayed = uniqueArtists.size,
            dailyListeningBars = computeDailyListeningBars(samples, nowMs, daysCount = 7, zoneOffsetMs = zoneOffsetMs),
            timeOfDayBuckets = computeTimeOfDayBuckets(samples, zoneOffsetMs = zoneOffsetMs),
            formatBreakdown = computeFormatDistribution(samples)
        )
    }
}
