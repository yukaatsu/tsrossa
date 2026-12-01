package com.yuka.musicplayer.audio

import android.util.Log
import com.yuka.musicplayer.core.logging.AppLogger
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale

/**
 * Bounded USB event trace buffer shared with the diagnostics sheet.
 */
object UsbDiagnosticLog {

    private val traceLogs = Collections.synchronizedList(mutableListOf<String>())

    fun log(msg: String) {
        val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        val entry = "[$ts] $msg"
        Log.i("UsbAudioController", entry)
        synchronized(traceLogs) {
            if (traceLogs.size > 50) traceLogs.removeAt(0)
            traceLogs.add(entry)
        }
        when {
            msg.contains("ERROR", ignoreCase = true) || msg.contains("FAIL", ignoreCase = true) -> {
                AppLogger.e("USB", msg)
            }
            msg.contains("WARN", ignoreCase = true) -> {
                AppLogger.w("USB", msg)
            }
            else -> {
                AppLogger.i("USB", msg)
            }
        }
    }

    fun getTrace(): String {
        synchronized(traceLogs) {
            return if (traceLogs.isEmpty()) "No USB events recorded yet." else traceLogs.joinToString("\n")
        }
    }
}
