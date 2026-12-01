package com.yuka.musicplayer.core.logging

import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppLogEntry(
    val id: Long,
    val timestamp: String,
    val level: String,      // "INFO", "WARN", "ERR", "DEBUG"
    val category: String,   // "AUDIO", "USB", "PLAYBACK", "UI", "SYSTEM"
    val message: String
) {
    fun formattedLine(): String = "[$timestamp] [$level/$category] $message"
}

/**
 * In-app ring-buffer logger + native logcat bridge for live diagnostics.
 */
object AppLogger {
    private const val MAX_ENTRIES = 500
    internal const val LOG_TAG = "TsrossaApp"
    private val lock = Any()
    private var nextId = 1L
    private val buffer = ArrayDeque<AppLogEntry>(MAX_ENTRIES)

    private val _entries = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val entries: StateFlow<List<AppLogEntry>> = _entries.asStateFlow()

    private val syncedKeys = LinkedHashSet<String>()

    private val timeFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    }

    private fun nowTime(): String = timeFormat.get()?.format(Date()).orEmpty()

    fun log(level: String, category: String, message: String, throwable: Throwable? = null) {
        val fullMessage = if (throwable != null) {
            "$message | ${throwable.javaClass.simpleName}: ${throwable.message}"
        } else {
            message
        }

        when (level) {
            "ERR" -> Log.e("$LOG_TAG:$category", fullMessage, throwable)
            "WARN" -> Log.w("$LOG_TAG:$category", fullMessage)
            "DEBUG" -> Log.d("$LOG_TAG:$category", fullMessage)
            else -> Log.i("$LOG_TAG:$category", fullMessage)
        }

        synchronized(lock) {
            if (buffer.size >= MAX_ENTRIES) {
                buffer.removeFirst()
            }
            val entry = AppLogEntry(
                id = nextId++,
                timestamp = nowTime(),
                level = level,
                category = category,
                message = fullMessage
            )
            buffer.addLast(entry)
            _entries.value = buffer.toList()
        }
    }

    fun i(category: String, message: String) = log("INFO", category, message)
    fun d(category: String, message: String) = log("DEBUG", category, message)
    fun w(category: String, message: String) = log("WARN", category, message)
    fun e(category: String, message: String, throwable: Throwable? = null) = log("ERR", category, message, throwable)

    fun clear() {
        synchronized(lock) {
            syncedKeys.clear()
            buffer.clear()
            _entries.value = emptyList()
        }
        i("SYSTEM", "Application log buffer cleared by user.")
    }

    internal fun isNoisyFrameworkLog(tag: String, message: String): Boolean =
        ProcessLogcatReader.isNoisyFrameworkLog(tag, message)

    suspend fun syncFromProcessLogcat(maxLines: Int = 300) {
        val parsed = ProcessLogcatReader.collectNewEntries(
            maxLines = maxLines,
            appLogTag = LOG_TAG,
            seenKeys = syncedKeys,
            lock = lock
        )
        if (parsed.isEmpty()) return

        synchronized(lock) {
            for (item in parsed) {
                if (buffer.size >= MAX_ENTRIES) {
                    buffer.removeFirst()
                }
                buffer.addLast(
                    AppLogEntry(
                        id = nextId++,
                        timestamp = item.timestamp,
                        level = item.level,
                        category = item.category,
                        message = item.message
                    )
                )
            }
            _entries.value = buffer.toList()
        }
    }

    suspend fun readProcessLogcat(maxLines: Int = 250): List<String> =
        ProcessLogcatReader.readProcessLogcat(maxLines)

    fun buildExportText(
        hardwareLogs: List<String> = emptyList(),
        logcatLines: List<String> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("=== TSROSSA DIAGNOSTIC & APPLICATION LOG ===")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
        sb.appendLine("Exported at: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
        sb.appendLine()

        val currentEntries = _entries.value
        sb.appendLine("--- APPLICATION EVENTS (${currentEntries.size}) ---")
        currentEntries.forEach { sb.appendLine(it.formattedLine()) }
        sb.appendLine()

        if (hardwareLogs.isNotEmpty()) {
            sb.appendLine("--- USB & HARDWARE TELEMETRY (${hardwareLogs.size}) ---")
            hardwareLogs.forEach { sb.appendLine(it) }
            sb.appendLine()
        }

        if (logcatLines.isNotEmpty()) {
            sb.appendLine("--- NATIVE & SYSTEM LOGCAT (${logcatLines.size}) ---")
            logcatLines.forEach { sb.appendLine(it) }
        }
        return sb.toString()
    }
}
