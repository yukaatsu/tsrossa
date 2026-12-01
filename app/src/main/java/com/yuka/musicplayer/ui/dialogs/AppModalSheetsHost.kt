package com.yuka.musicplayer.ui.dialogs

import android.content.Context
import androidx.compose.runtime.Composable

/**
 * Slim modal sheet coordinator delegating to focused diagnostics, onboarding, and track/queue hosts.
 */
@Composable
fun AppModalSheetsHost(
    context: Context,
    diagnostics: AudioDiagnosticsSheetsState,
    onboarding: AppInfoAndOnboardingSheetsState,
    trackAndQueue: TrackAndQueueSheetsState
) {
    AudioDiagnosticsSheetsHost(context = context, state = diagnostics)
    AppInfoAndOnboardingSheetsHost(context = context, state = onboarding)
    TrackAndQueueSheetsHost(state = trackAndQueue)
}
