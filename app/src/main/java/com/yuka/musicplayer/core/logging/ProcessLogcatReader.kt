package com.yuka.musicplayer.core.logging

import android.os.Process
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale

internal data class ParsedLogcatItem(
    val timestamp: String,
    val level: String,
    val category: String,
    val message: String
)

internal object ProcessLogcatReader {
    private const val MAX_SYNCED_KEYS = 1000
    private val logcatLineRegex = Regex(
        """^(\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3})\s+([VDIWEF])/([^(\s:]+)(?:\(\s*\d+\))?:\s*(.*)$"""
    )

    fun isNoisyFrameworkLog(tag: String, message: String): Boolean {
        if (tag.equals("InsetsController", ignoreCase = true) ||
            tag.equals("ImeTracker", ignoreCase = true) ||
            tag.equals("Choreographer", ignoreCase = true) ||
            tag.equals("WindowOnBackDispatcher", ignoreCase = true) ||
            tag.equals("PlayCore", ignoreCase = true) ||
            tag.equals("ProfileInstaller", ignoreCase = true) ||
            tag.startsWith("VRI[", ignoreCase = true)
        ) return true

        if (message.contains("PHASE_CLIENT_ALREADY_HIDDEN", ignoreCase = true) ||
            message.contains("ViewPostIme pointer", ignoreCase = true) ||
            message.contains("call setFrameRateCategory", ignoreCase = true) ||
            message.contains("onFocusEvent", ignoreCase = true) ||
            message.contains("Accessing hidden method", ignoreCase = true) ||
            message.contains("hiddenapi", ignoreCase = true) ||
            message.contains("setForceUse", ignoreCase = true)
        ) return true

        return false
    }

    private fun execProcessLogcatLines(maxLines: Int): List<String> {
        val pid = Process.myPid()
        val result = mutableListOf<String>()
        var proc: java.lang.Process? = null
        try {
            val cmd = arrayOf("logcat", "-d", "-v", "time", "-t", maxLines.toString(), "--pid=$pid")
            proc = Runtime.getRuntime().exec(cmd)
            BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val trimmed = line?.trim().orEmpty()
                    if (trimmed.isNotEmpty() && !trimmed.startsWith("--------- beginning of")) {
                        result.add(trimmed)
                    }
                }
            }
        } finally {
            try {
                proc?.destroy()
            } catch (_: Exception) {}
        }
        return result
    }

    suspend fun readProcessLogcat(maxLines: Int = 250): List<String> = withContext(Dispatchers.IO) {
        try {
            execProcessLogcatLines(maxLines)
        } catch (e: Exception) {
            listOf("[WARN] Could not read process logcat: ${e.message}")
        }
    }

    suspend fun collectNewEntries(
        maxLines: Int,
        appLogTag: String,
        seenKeys: LinkedHashSet<String>,
        lock: Any
    ): List<ParsedLogcatItem> = withContext(Dispatchers.IO) {
        val rawLines = try {
            execProcessLogcatLines(maxLines)
        } catch (_: Exception) {
            return@withContext emptyList()
        }
        if (rawLines.isEmpty()) return@withContext emptyList()

        val newItems = mutableListOf<ParsedLogcatItem>()
        synchronized(lock) {
            for (line in rawLines) {
                val match = logcatLineRegex.matchEntire(line) ?: continue
                val fullTimestamp = match.groupValues[1]
                val priorityChar = match.groupValues[2]
                val tag = match.groupValues[3]
                val message = match.groupValues[4]

                if (tag.startsWith(appLogTag)) continue
                if (isNoisyFrameworkLog(tag, message)) continue

                val dedupeKey = "$fullTimestamp|$tag|$message"
                if (seenKeys.contains(dedupeKey)) continue

                if (seenKeys.size > MAX_SYNCED_KEYS) {
                    val iterator = seenKeys.iterator()
                    if (iterator.hasNext()) {
                        iterator.next()
                        iterator.remove()
                    }
                }
                seenKeys.add(dedupeKey)

                val level = when (priorityChar) {
                    "E", "F" -> "ERR"
                    "W" -> "WARN"
                    "D", "V" -> "DEBUG"
                    else -> "INFO"
                }

                val category = classifyCategory(tag, message)
                val displayTime = if (fullTimestamp.length >= 12 && fullTimestamp.contains(" ")) {
                    fullTimestamp.substringAfter(" ")
                } else {
                    fullTimestamp
                }
                newItems.add(
                    ParsedLogcatItem(
                        timestamp = displayTime,
                        level = level,
                        category = category,
                        message = "[$tag] $message"
                    )
                )
            }
        }
        newItems
    }

    private fun classifyCategory(tag: String, message: String): String {
        val tagUpper = tag.uppercase(Locale.US)
        val msgUpper = message.uppercase(Locale.US)
        return when {
            tagUpper.contains("STORAGE") || tagUpper.contains("SCANNER") || tagUpper.contains("MUSICSCANNER") ||
                msgUpper.contains("STORAGE") || msgUpper.contains("SCANNER") || msgUpper.contains("NOMEDIA") ||
                msgUpper.contains("MEDIASTORE") || msgUpper.contains("SAF") || msgUpper.contains("ALL_FILES") -> "STORAGE"

            tagUpper.contains("USB") || msgUpper.contains("USB") || msgUpper.contains("LIBUSB") ||
                msgUpper.contains("UAC") || msgUpper.contains("ALTSETTING") || msgUpper.contains("SET_CUR") ||
                msgUpper.contains("CLAIM") || msgUpper.contains("VID=") || msgUpper.contains("PID=") -> "USB"

            tagUpper.contains("KEWAUDIOENGINE") || tagUpper.contains("TSROSSA_DIAG") ||
                tagUpper.contains("AUDIO") || tagUpper.contains("DECODE") || msgUpper.contains("PCM") ||
                msgUpper.contains("MLOCK") || msgUpper.contains("WARMUP") || msgUpper.contains("BIT-PERFECT") ||
                msgUpper.contains("SAMPLERATE") || msgUpper.contains("SAMPLE RATE") -> "AUDIO"

            tagUpper.contains("SERVICE") || tagUpper.contains("PLAYER") || tagUpper.contains("MEDIASESSION") ||
                tagUpper.contains("AUDIOFOCUS") || msgUpper.contains("PLAY") || msgUpper.contains("PAUSE") ||
                msgUpper.contains("TRACK") || msgUpper.contains("SEEK") || msgUpper.contains("ADVANCE") -> "PLAYBACK"

            tagUpper.contains("ACTIVITY") || tagUpper.contains("VIEW") || tagUpper.contains("COMPOSE") ||
                tagUpper.contains("THEME") || tagUpper.contains("UI") -> "UI"

            else -> "SYSTEM"
        }
    }
}
