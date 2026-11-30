package com.yuka.musicplayer.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Provides a single shared scroll-state [StateFlow] per scrollable list/grid so
 * thumbnail loaders inside rows can wait until a fast fling settles without registering
 * per-row `snapshotFlow` global observers.
 */
val LocalListScrollStateFlow = compositionLocalOf<StateFlow<Boolean>> { MutableStateFlow(false) }

@Composable
fun rememberListScrollStateFlow(lazyListState: LazyListState): StateFlow<Boolean> {
    val flow = remember(lazyListState) { MutableStateFlow(false) }
    LaunchedEffect(lazyListState) {
        snapshotFlow { lazyListState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { flow.value = it }
    }
    return flow
}

@Composable
fun rememberGridScrollStateFlow(lazyGridState: LazyGridState): StateFlow<Boolean> {
    val flow = remember(lazyGridState) { MutableStateFlow(false) }
    LaunchedEffect(lazyGridState) {
        snapshotFlow { lazyGridState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { flow.value = it }
    }
    return flow
}

internal fun shouldDeferArtworkLoad(isListScrolling: Boolean): Boolean = isListScrolling
