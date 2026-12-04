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
import kotlinx.coroutines.NonCancellable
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

    internal val coldSignal = MutableSharedFlow<Unit>(
        replay = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private val lock = Any()
    private val pendingRequests = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean {
            return size > 48
        }
    }
    private val pendingCold = object : LinkedHashMap<String, Long>(48, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean {
            return size > 32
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

    fun drainPendingLifo(maxCount: Int = 12): List<Pair<String, Long>> =
        drainMapLifo(pendingRequests, maxCount)

    fun enqueueCold(items: List<Pair<String, Long>>) {
        if (items.isEmpty()) return
        synchronized(lock) {
            for ((path, lastMod) in items) {
                if (path.isNotEmpty() && !AlbumArtThumbnailCache.isKnownMissingArt(path)) {
                    pendingCold[path] = lastMod
                }
            }
        }
        coldSignal.tryEmit(Unit)
    }

    fun drainColdLifo(maxCount: Int = 24): List<Pair<String, Long>> =
        drainMapLifo(pendingCold, maxCount)

    fun requeueCold(items: List<Pair<String, Long>>) {
        if (items.isEmpty()) return
        synchronized(lock) {
            for ((path, lastMod) in items.asReversed()) {
                if (path.isNotEmpty() && !pendingCold.containsKey(path)) {
                    pendingCold[path] = lastMod
                }
            }
        }
        coldSignal.tryEmit(Unit)
    }

    private fun drainMapLifo(
        map: LinkedHashMap<String, Long>,
        maxCount: Int
    ): List<Pair<String, Long>> {
        synchronized(lock) {
            if (map.isEmpty()) return emptyList()
            val all = ArrayList<Pair<String, Long>>(map.size)
            for (entry in map.entries) {
                all.add(entry.key to entry.value)
            }
            all.reverse()
            val taken = if (all.size > maxCount) all.subList(0, maxCount).toList() else all
            for ((path, _) in taken) {
                map.remove(path)
            }
            return taken
        }
    }
}

val LocalListThumbnailCoordinator = compositionLocalOf<ListThumbnailBatchCoordinator?> { null }

@Composable
fun rememberListThumbnailCoordinator(lazyListState: LazyListState): ListThumbnailBatchCoordinator {
    val coordinator = remember(lazyListState) { ListThumbnailBatchCoordinator() }

    // Tier 1: Lightweight disk-cache fast-path active during both fling & idle without blocking audio or frame pacing
    LaunchedEffect(coordinator, lazyListState) {
        coordinator.pendingSignal.collect {
            delay(if (lazyListState.isScrollInProgress) 50L else 12L)
            while (true) {
                val batch = coordinator.drainPendingLifo(maxCount = 12)
                if (batch.isEmpty()) break
                val misses = ArrayList<Pair<String, Long>>(batch.size)
                val loadedAny = withContext(Dispatchers.IO) {
                    val changed = AtomicBoolean(false)
                    val results = coroutineScope {
                        batch.map { entry ->
                            async {
                                val bmp = AlbumArtThumbnailCache.loadDiskCachedThumbnailOnly(
                                    filePath = entry.first,
                                    knownLastModified = entry.second
                                )
                                entry to (bmp != null)
                            }
                        }.awaitAll()
                    }
                    for ((entry, hit) in results) {
                        if (hit) {
                            changed.set(true)
                        } else {
                            misses.add(entry)
                        }
                    }
                    changed.get()
                }
                if (misses.isNotEmpty()) {
                    coordinator.enqueueCold(misses)
                }
                if (loadedAny) {
                    coordinator.revision.intValue++
                }
            }
        }
    }

    // Tier 2: Progressive cold MediaMetadataRetriever decode on scroll settle (mini-chunks of 4 with cancel-safe flush)
    LaunchedEffect(coordinator, lazyListState) {
        val scrollingFlow = snapshotFlow { lazyListState.isScrollInProgress }.distinctUntilChanged()
        scrollingFlow.combine(coordinator.coldSignal) { isScrolling, _ -> isScrolling }
            .collectLatest { isScrolling ->
                if (isScrolling) return@collectLatest
                delay(16L)
                val batch = coordinator.drainColdLifo(maxCount = 24)
                if (batch.isEmpty()) return@collectLatest
                val chunks = batch.chunked(4)
                var currentChunkIdx = 0
                val chunkChanged = AtomicBoolean(false)
                try {
                    for (chunk in chunks) {
                        chunkChanged.set(false)
                        val loadedAny = withContext(Dispatchers.IO) {
                            coroutineScope {
                                chunk.map { (path, lastModified) ->
                                    async {
                                        val bmp = AlbumArtThumbnailCache.loadThumbnail(
                                            filePath = path,
                                            targetSizePx = 96,
                                            knownLastModified = lastModified
                                        )
                                        if (bmp != null) {
                                            chunkChanged.set(true)
                                        }
                                    }
                                }.awaitAll()
                            }
                            chunkChanged.get()
                        }
                        currentChunkIdx++
                        if (loadedAny) {
                            coordinator.revision.intValue++
                        }
                    }
                } finally {
                    withContext(NonCancellable) {
                        if (currentChunkIdx < chunks.size) {
                            if (chunkChanged.get()) {
                                coordinator.revision.intValue++
                            }
                            val remaining = chunks.subList(currentChunkIdx, chunks.size).flatten()
                            coordinator.requeueCold(remaining)
                        }
                    }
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
