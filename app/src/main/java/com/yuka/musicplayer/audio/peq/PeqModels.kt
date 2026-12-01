package com.yuka.musicplayer.audio.peq

import androidx.compose.runtime.Immutable

enum class PeqFilterType(val id: Int, val label: String, val fullName: String) {
    PEAKING(0, "PK", "Peaking"),
    LOW_SHELF(1, "LS", "Low Shelf"),
    HIGH_SHELF(2, "HS", "High Shelf");

    companion object {
        fun fromId(id: Int): PeqFilterType = values().firstOrNull { it.id == id } ?: PEAKING
    }
}

@Immutable
data class AcousticRole(
    val shortLabel: String,
    val zoneName: String,
    val description: String
)

val ACOUSTIC_ROLES = listOf(
    AcousticRole("SUB", "Sub-Bass", "Deepest sub-bass rumble and low-end extension."),
    AcousticRole("BASS", "Deep Bass / Punch", "Kick drum impact and primary bassline authority."),
    AcousticRole("WARM", "Upper Bass / Warmth", "Instrument body fullness and warmth. Cut slightly if boomy."),
    AcousticRole("BODY", "Low-Mid / Body", "Lower vocal and guitar weight. Cut 1–2 dB if the mix sounds muddy."),
    AcousticRole("MID", "Center Midrange", "Core timbre of piano, guitars, and snare. Balances fullness vs. thinness."),
    AcousticRole("VOCAL", "Vocal Focus", "Lead vocal forwardness and intimacy in the soundstage."),
    AcousticRole("CLEAR", "Upper-Mid / Clarity", "Vocal articulation, acoustic string pluck, and instrument definition."),
    AcousticRole("PRES", "Presence / Attack", "Transient attack sharpness and immediate detail edge."),
    AcousticRole("BRIL", "Brilliance / Treble", "Cymbal shimmer, violin overtones, and hi-hat crispness. Cut to tame sibilance."),
    AcousticRole("AIR", "Air & Soundstage", "Top-octave air, spaciousness, room decay, and fine micro-detail.")
)

@Immutable
data class PeqBand(
    val index: Int,
    val freqHz: Float,
    val gainDb: Float,
    val q: Float = 0.75f,
    val filterType: PeqFilterType = PeqFilterType.PEAKING,
    val enabled: Boolean = true
) {
    val shortLabel: String
        get() = ACOUSTIC_ROLES.getOrNull(index)?.shortLabel ?: "EQ"

    val zoneName: String
        get() = ACOUSTIC_ROLES.getOrNull(index)?.zoneName ?: "Parametric EQ"

    val acousticDescription: String
        get() = ACOUSTIC_ROLES.getOrNull(index)?.description ?: ""
}
