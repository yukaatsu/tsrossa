package com.yuka.musicplayer.model

import androidx.compose.runtime.Immutable

enum class VoiceType {
    PRIMARY,    // Lead / Vocalist 1 (v1: or default)
    SECONDARY,  // Duet / Vocalist 2 (v2:)
    ENSEMBLE,   // Together / All Vocalists (v3:)
    BACKGROUND  // Backing Vocal (bg: or [bg:...])
}

@Immutable
data class LyricWord(
    val startTimeSec: Double,
    val endTimeSec: Double,
    val text: String
)

@Immutable
data class LyricLine(
    val timeSec: Double,
    val text: String,
    val endTimeSec: Double = timeSec + 4.0,
    val words: List<LyricWord> = emptyList(),
    val voiceType: VoiceType = VoiceType.PRIMARY,
    val backgroundText: String? = null,
    val backgroundWords: List<LyricWord> = emptyList()
)

@Immutable
data class ParsedLyrics(
    val isSynced: Boolean,
    val isWordSynced: Boolean = false,
    val lines: List<LyricLine>,
    val plainText: String
)
