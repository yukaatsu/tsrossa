package com.yuka.musicplayer.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex

@Immutable
internal data class ModalOverlayEntry(
    val id: String,
    val zIndex: Float,
    val content: @Composable () -> Unit
)

/**
 * In-window overlay portal replacing Android WindowManager Popup() calls for bottom sheets and HUDs.
 * Rendering inside the root Compose tree avoids OS window creation & EGL surface allocation stalls (60-140ms)
 * so every modal animates smoothly from Frame 1 at 60 FPS with zero blink.
 */
@Stable
class ModalOverlayHostState {
    internal val entries = mutableStateListOf<ModalOverlayEntry>()

    internal fun upsert(entry: ModalOverlayEntry) {
        val existingIdx = entries.indexOfFirst { it.id == entry.id }
        if (existingIdx >= 0) {
            entries[existingIdx] = entry
        } else {
            entries.add(entry)
        }
    }

    internal fun remove(id: String) {
        entries.removeAll { it.id == id }
    }
}

val LocalModalOverlayHost = compositionLocalOf<ModalOverlayHostState?> { null }

@Composable
internal fun ModalOverlayPortal(
    id: String,
    active: Boolean,
    zIndex: Float = 80f,
    content: @Composable () -> Unit
) {
    val host = LocalModalOverlayHost.current
    val latestContent = rememberUpdatedState(content)
    if (host == null) {
        if (active) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(zIndex)
            ) {
                latestContent.value()
            }
        }
        return
    }

    DisposableEffect(host, id, active, zIndex) {
        if (active) {
            host.upsert(
                ModalOverlayEntry(
                    id = id,
                    zIndex = zIndex,
                    content = { latestContent.value() }
                )
            )
        } else {
            host.remove(id)
        }
        onDispose {
            host.remove(id)
        }
    }
}

@Composable
fun ModalOverlayHostContainer(
    state: ModalOverlayHostState,
    modifier: Modifier = Modifier
) {
    if (state.entries.isEmpty()) return
    Box(modifier = modifier.fillMaxSize()) {
        state.entries.sortedBy { it.zIndex }.forEach { entry ->
            androidx.compose.runtime.key(entry.id) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(entry.zIndex)
                ) {
                    entry.content()
                }
            }
        }
    }
}
