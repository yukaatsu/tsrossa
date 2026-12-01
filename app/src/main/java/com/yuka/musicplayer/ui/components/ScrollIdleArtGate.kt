package com.yuka.musicplayer.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import com.yuka.musicplayer.util.AlbumArtThumbnailCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Provides a single shared scroll-state [StateFlow] per scrollable list/grid so
 * thumbnail loaders inside rows can wait until a fast fling settles without registering
 * per-row `snapshotFlow` global observers.
 */
val LocalListScrollStateFlow = compositionLocalOf<StateFlow<Boolean>> { MutableStateFlow(false) }

/**
 * List-level idle artwork batch coordinator eliminating per-row `LaunchedEffect` creation
 * and coroutine cancellation churn during fast `LazyColumn` flings.
 */
@Stable
class ListThumbnailBatchCoordinator {
    val revision = mutableIntStateOf(0)
    internal val pendingSignal = MutableSharedFlow<Unit>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    ).apply { tryEmit(Unit) }

    private val lock = Any()
    private val pendingRequests = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean {
            return size > 48
        }
    }

    fun registerMissing(filePath: String, lastModified: Long) {
        if (filePath.isEmpty()) return
        synchronized(lock) {
            pendingRequests[filePath] = lastModified
        }
        pendingSignal.tryEmit(Unit)
    }

    fun drainPending(): List<Pair<String, Long>> {
        synchronized(lock) {
            if (pendingRequests.isEmpty()) return emptyList()
            val snapshot = ArrayList<Pair<String, Long>>(pendingRequests.size)
            for (entry in pendingRequests.entries) {
                snapshot.add(entry.key to entry.value)
            }
            pendingRequests.clear()
            return snapshot
        }
    }
}

val LocalListThumbnailCoordinator = compositionLocalOf<ListThumbnailBatchCoordinator?> { null }

@Composable
fun rememberListThumbnailCoordinator(lazyListState: LazyListState): ListThumbnailBatchCoordinator {
    val coordinator = remember(lazyListState) { ListThumbnailBatchCoordinator() }
    LaunchedEffect(coordinator, lazyListState) {
        val scrollingFlow = snapshotFlow { lazyListState.isScrollInProgress }.distinctUntilChanged()
        scrollingFlow.combine(coordinator.pendingSignal) { isScrolling, _ -> isScrolling }
            .collectLatest { isScrolling ->
                if (isScrolling) return@collectLatest
                delay(36L)
                val batch = coordinator.drainPending()
                if (batch.isEmpty()) return@collectLatest
                val toLoad = if (batch.size > 24) batch.takeLast(24) else batch
                val loadedAny = withContext(Dispatchers.IO) {
                    val changed = AtomicBoolean(false)
                    coroutineScope {
                        toLoad.map { (path, lastModified) ->
                            async {
                                val bmp = AlbumArtThumbnailCache.loadThumbnail(
                                    filePath = path,
                                    targetSizePx = 96,
                                    knownLastModified = lastModified
                                )
                                if (bmp != null) {
                                    changed.set(true)
                                }
                            }
                        }.awaitAll()
                    }
                    changed.get()
                }
                if (loadedAny) {
                    coordinator.revision.intValue++
                }
            }
    }
    return coordinator
}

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
