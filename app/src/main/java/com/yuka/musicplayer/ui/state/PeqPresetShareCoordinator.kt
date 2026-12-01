package com.yuka.musicplayer.ui.state

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.yuka.musicplayer.audio.peq.PeqConfiguration
import com.yuka.musicplayer.audio.peq.PeqPreferencesHelper
import com.yuka.musicplayer.audio.peq.UserPeqPreset

/**
 * Handles PEQ preset serialization, filename sanitization, Android Share Intent, and Clipboard I/O.
 */
object PeqPresetShareCoordinator {

    fun resolvePresetToExport(
        activeUserPreset: UserPeqPreset?,
        config: PeqConfiguration
    ): UserPeqPreset =
        activeUserPreset ?: PeqPreferencesHelper.createPresetFromCurrentConfig("Custom EQ", config)

    fun copyShareCode(context: Context, preset: UserPeqPreset) {
        val code = PeqPreferencesHelper.exportPresetToShareCode(preset)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("tsrossa_peq_preset", code))
        Toast.makeText(context, "Copied '${preset.name}' code to Clipboard!", Toast.LENGTH_SHORT).show()
    }

    fun sharePresetCode(context: Context, preset: UserPeqPreset) {
        val code = PeqPreferencesHelper.exportPresetToShareCode(preset)
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, code)
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, "Share PEQ Preset (${preset.name})")
        context.startActivity(shareIntent)
    }

    fun buildSinglePresetJsonExport(preset: UserPeqPreset): Pair<String, String> {
        val jsonStr = PeqPreferencesHelper.exportPresetsToJsonString(listOf(preset))
        val safeName = preset.name.replace("[^a-zA-Z0-9_-]".toRegex(), "_")
        return jsonStr to "peq_${safeName}.json"
    }

    fun buildAllPresetsJsonExport(presets: List<UserPeqPreset>): Pair<String, String> {
        val jsonStr = PeqPreferencesHelper.exportPresetsToJsonString(presets)
        return jsonStr to "peq_all_presets.json"
    }

    fun readClipboardOrWarn(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        if (text.isBlank()) {
            Toast.makeText(context, "Clipboard is empty! Copy a preset code first.", Toast.LENGTH_SHORT).show()
            return null
        }
        return text
    }
}
